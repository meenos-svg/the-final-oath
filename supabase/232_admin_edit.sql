-- 232: admin_edit: set (or take away) one thing on a lord, for the Oath Command app. Admins only.
--   p_field / p_key / p_value (always SET to p_value; 0 takes it away):
--     RES       key food|timber|stone|gold            0 .. 999,999,999
--     GEMS, HONOR, VIP_POINTS, HONOR_COINS, PEARLS, ARENA_COINS, STAMINA (0 .. 1000), SPEEDUP_5, SPEEDUP_15, SPEEDUP_60,
--     MEDALS, TOMES, SILVER_KEYS, GOLD_KEYS, EMBER_KEYS, INSIGHT_SCROLLS
--     LEVEL     key = a building column (keep, barracks, ... farm2 ...)   keep 1 .. 25, others 0 .. 25
--     TROOPS    key = class:tier (infantry:4)       0 .. 10,000,000; the class total follows the tiers
--     BAG       key = a bag crate (food:10000)       count, 0 removes it
--     ITEM      key = an item (SHIELD_3D)            count, 0 removes it
--     SHIELD    value = hours from now, 0 removes the shield
--     FRENZY    value 0 ends War Frenzy
--   Returns {label, before, after}; every edit goes in the admin log with before/after (so the app can undo it).
--   admin_player_detail now also returns levels, troop tiers, bag, items and the item counters.

CREATE OR REPLACE FUNCTION cf_admin_level_cols() RETURNS text[] LANGUAGE sql IMMUTABLE AS $$
  SELECT ARRAY['keep','barracks','stables','archery','siege','alliance_hall','farm','lumber','quarry','mint','waygate','drill',
    'academy','watchtower','hospital','wall','forge','storehouse','embassy','mage_spire','sanctum',
    'hospital2','hospital3','hospital4','drill2','drill3','drill4','farm2','farm3','farm4','lumber2','lumber3','lumber4',
    'quarry2','quarry3','quarry4','mint2','mint3','mint4']
$$;

CREATE OR REPLACE FUNCTION admin_edit(p_player uuid, p_field text, p_value bigint, p_key text DEFAULT NULL, p_note text DEFAULT NULL)
RETURNS jsonb LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE me players := cf_admin_me(); t players; f text := upper(trim(coalesce(p_field, ''))); k text := lower(trim(coalesce(p_key, '')));
        v bigint := p_value; col text; before bigint; lbl text; cls text; tier text; stacks jsonb;
BEGIN
  IF v IS NULL OR v < 0 THEN RAISE EXCEPTION 'Enter 0 or more.'; END IF;
  PERFORM cf_accrue_player(p_player);
  SELECT * INTO t FROM players WHERE id = p_player FOR UPDATE;
  IF NOT FOUND THEN RAISE EXCEPTION 'No such lord.'; END IF;

  IF f = 'RES' THEN
    IF k NOT IN ('food', 'timber', 'stone', 'gold') THEN RAISE EXCEPTION 'Unknown resource.'; END IF;
    IF v > 999999999 THEN RAISE EXCEPTION 'At most 999,999,999.'; END IF;
    col := k; lbl := CASE k WHEN 'timber' THEN 'Wood' ELSE initcap(k) END;
  ELSIF f IN ('GEMS', 'HONOR', 'VIP_POINTS', 'HONOR_COINS', 'PEARLS', 'ARENA_COINS', 'STAMINA', 'SPEEDUP_5', 'SPEEDUP_15', 'SPEEDUP_60',
              'MEDALS', 'TOMES', 'SILVER_KEYS', 'GOLD_KEYS', 'EMBER_KEYS', 'INSIGHT_SCROLLS') THEN
    col := CASE f WHEN 'SPEEDUP_60' THEN 'speedups' WHEN 'MEDALS' THEN 'hero_medals' WHEN 'TOMES' THEN 'hero_tomes' ELSE lower(f) END;
    IF f = 'STAMINA' AND v > 1000 THEN RAISE EXCEPTION 'Stamina: at most 1,000.'; END IF;
    IF f IN ('GEMS', 'PEARLS', 'ARENA_COINS', 'HONOR_COINS') AND v > 100000000 THEN RAISE EXCEPTION 'At most 100,000,000.'; END IF;
    IF v > 10000000000 THEN RAISE EXCEPTION 'Too large.'; END IF;
    IF f IN ('STAMINA', 'SPEEDUP_5', 'SPEEDUP_15', 'SPEEDUP_60', 'MEDALS', 'TOMES', 'SILVER_KEYS', 'GOLD_KEYS', 'EMBER_KEYS', 'INSIGHT_SCROLLS') AND v > 2000000000 THEN
      RAISE EXCEPTION 'Too large.'; END IF;
    lbl := initcap(replace(lower(f), '_', ' '));
  ELSIF f = 'LEVEL' THEN
    IF NOT (k = ANY (cf_admin_level_cols())) THEN RAISE EXCEPTION 'Unknown building.'; END IF;
    IF v > 25 OR (k = 'keep' AND v < 1) THEN RAISE EXCEPTION 'Levels go from % to 25.', CASE WHEN k = 'keep' THEN 1 ELSE 0 END; END IF;
    col := k || '_level'; lbl := initcap(replace(k, '_', ' ')) || ' level';
  ELSIF f = 'TROOPS' THEN
    cls := split_part(k, ':', 1); tier := split_part(k, ':', 2);
    IF cls NOT IN ('infantry', 'cavalry', 'archers', 'siege', 'mages') OR tier NOT IN ('1', '2', '3', '4') THEN RAISE EXCEPTION 'Troops key is class:tier, e.g. infantry:4.'; END IF;
    IF v > 10000000 THEN RAISE EXCEPTION 'At most 10,000,000.'; END IF;
    stacks := coalesce(t.troop_stacks, '{}'::jsonb);
    before := coalesce((stacks -> cls ->> tier)::bigint, 0);
    stacks := jsonb_set(stacks, ARRAY[cls], coalesce(stacks -> cls, '{}'::jsonb) || jsonb_build_object(tier, v));
    IF v = 0 THEN stacks := jsonb_set(stacks, ARRAY[cls], (stacks -> cls) - tier); END IF;
    EXECUTE format('UPDATE players SET troop_stacks = $1, %I = (SELECT coalesce(sum(value::bigint), 0) FROM jsonb_each_text($1 -> %L)) WHERE id = $2', cls, cls)
      USING stacks, t.id;
    lbl := initcap(cls) || ' T' || tier;
  ELSIF f IN ('BAG', 'ITEM') THEN
    IF k = '' OR length(k) > 60 THEN RAISE EXCEPTION 'Pick what to change.'; END IF;
    IF v > 1000000 THEN RAISE EXCEPTION 'At most 1,000,000.'; END IF;
    IF f = 'ITEM' THEN k := upper(k); END IF;
    before := coalesce(((CASE f WHEN 'BAG' THEN t.bag ELSE t.items END) ->> k)::bigint, 0);
    IF f = 'BAG' THEN
      UPDATE players SET bag = CASE WHEN v = 0 THEN coalesce(bag, '{}') - k ELSE coalesce(bag, '{}') || jsonb_build_object(k, v) END WHERE id = t.id;
    ELSE
      UPDATE players SET items = CASE WHEN v = 0 THEN coalesce(items, '{}') - k ELSE coalesce(items, '{}') || jsonb_build_object(k, v) END WHERE id = t.id;
    END IF;
    lbl := CASE f WHEN 'BAG' THEN 'Bag ' ELSE 'Item ' END || k;
  ELSIF f = 'SHIELD' THEN
    IF v > 24 * 30 THEN RAISE EXCEPTION 'At most 30 days.'; END IF;
    before := GREATEST(ceil(extract(epoch FROM t.shield_until - now()) / 3600), 0)::bigint;
    UPDATE players SET shield_until = CASE WHEN v = 0 THEN NULL ELSE now() + make_interval(hours => v::int) END WHERE id = t.id;
    lbl := 'Shield hours';
  ELSIF f = 'FRENZY' THEN
    IF v <> 0 THEN RAISE EXCEPTION 'War Frenzy can only be ended (0).'; END IF;
    before := GREATEST(ceil(extract(epoch FROM t.frenzy_until - now()) / 60), 0)::bigint;
    UPDATE players SET frenzy_until = NULL WHERE id = t.id;
    lbl := 'War Frenzy minutes';
  ELSE
    RAISE EXCEPTION 'Unknown field %.', f;
  END IF;

  IF col IS NOT NULL THEN
    EXECUTE format('SELECT %I::bigint FROM players WHERE id = $1', col) INTO before USING t.id;
    EXECUTE format('UPDATE players SET %I = $1 WHERE id = $2', col) USING v, t.id;
  END IF;

  PERFORM cf_admin_log(me.id, 'EDIT', t.id, jsonb_build_object('label', lbl || ': ' || before || ' → ' || v, 'field', f, 'key', p_key,
    'before', before, 'after', v, 'note', left(trim(coalesce(p_note, '')), 200)));
  RETURN jsonb_build_object('label', lbl, 'before', before, 'after', v);
END $$;
REVOKE ALL ON FUNCTION admin_edit(uuid, text, bigint, text, text) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION admin_edit(uuid, text, bigint, text, text) TO authenticated;
REVOKE ALL ON FUNCTION cf_admin_level_cols() FROM PUBLIC, anon, authenticated;

-- Detail: also levels, troop tiers, bag, items and counters, for the editor.
DO $patch$
DECLARE d text := pg_get_functiondef('public.admin_player_detail(uuid)'::regprocedure);
        a text := '''last_seen'', t.last_seen_at, ''joined'', t.created_at);';
BEGIN
  IF position('''levels''' IN d) > 0 THEN RETURN; END IF;
  IF position(a IN d) = 0 THEN RAISE EXCEPTION '232: admin_player_detail anchor not found'; END IF;
  EXECUTE replace(d, a, '''last_seen'', t.last_seen_at, ''joined'', t.created_at)
    || jsonb_build_object(
      ''levels'', (SELECT jsonb_object_agg(c, (to_jsonb(t) ->> (c || ''_level''))::int) FROM unnest(cf_admin_level_cols()) c),
      ''stacks'', coalesce(t.troop_stacks, ''{}''), ''bag'', coalesce(t.bag, ''{}''), ''items'', coalesce(t.items, ''{}''),
      ''counters'', jsonb_build_object(''honor_coins'', t.honor_coins, ''pearls'', t.pearls, ''arena_coins'', t.arena_coins,
        ''speedup_5'', t.speedup_5, ''speedup_15'', t.speedup_15, ''speedup_60'', t.speedups, ''medals'', t.hero_medals, ''tomes'', t.hero_tomes,
        ''silver_keys'', t.silver_keys, ''gold_keys'', t.gold_keys, ''ember_keys'', t.ember_keys, ''insight_scrolls'', t.insight_scrolls));');
END $patch$;
