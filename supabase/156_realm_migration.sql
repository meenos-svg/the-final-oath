-- Part 156: Open Realm Migration.
-- Browse every realm (population, king, top lords and alliances), see a pre-flight checklist,
-- and move your castle for 60,000 Gems or a Realm Passage. Replaces part 125's migrate_realm
-- (2,000 Gems, free first move at Castle 6 or lower, auto-leave alliance).
--
--   game_config            server-tunable numbers (cost, min castle, cooldown) + admin_set_config
--   realms                 + status, max_population, migration_power_cap  + admin_set_realm
--   migration_logs         one row per move (what was paid, where from/to, what was forfeited)
--   realm_directory()      the browser list
--   realm_migration_check  the checklist for one target realm
--   migrate_realm          re-checks everything under a row lock, then moves (all or nothing)
--   admin_give ITEM REALM_PASSAGE   hand out a free move

-- ===== config =====
CREATE TABLE IF NOT EXISTS game_config (
  key        text PRIMARY KEY,
  value      numeric NOT NULL,
  updated_at timestamptz NOT NULL DEFAULT now()
);
ALTER TABLE game_config ENABLE ROW LEVEL SECURITY;   -- no policies: read through cf_cfg / the RPCs
INSERT INTO game_config (key, value) VALUES
  ('migration_gem_cost', 60000), ('migration_min_castle', 6), ('migration_cooldown_hours', 168)
ON CONFLICT (key) DO NOTHING;

CREATE OR REPLACE FUNCTION cf_cfg(p_key text, p_default numeric) RETURNS numeric
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public AS $$
  SELECT coalesce((SELECT value FROM game_config WHERE key = p_key), p_default)
$$;
REVOKE ALL ON FUNCTION cf_cfg(text, numeric) FROM PUBLIC, anon, authenticated;

CREATE OR REPLACE FUNCTION admin_set_config(p_key text, p_value numeric) RETURNS text
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE me players := cf_admin_me(); lo numeric; hi numeric;
BEGIN
  CASE p_key
    WHEN 'migration_gem_cost'       THEN lo := 0; hi := 1000000;
    WHEN 'migration_min_castle'     THEN lo := 1; hi := 30;
    WHEN 'migration_cooldown_hours' THEN lo := 0; hi := 2160;
    ELSE RAISE EXCEPTION 'Unknown setting.';
  END CASE;
  IF p_value IS NULL OR p_value < lo OR p_value > hi THEN RAISE EXCEPTION 'Pick a value from % to %.', lo, hi; END IF;
  INSERT INTO game_config (key, value, updated_at) VALUES (p_key, round(p_value), now())
    ON CONFLICT (key) DO UPDATE SET value = excluded.value, updated_at = now();
  PERFORM cf_admin_log(me.id, 'CONFIG', NULL, jsonb_build_object('key', p_key, 'value', round(p_value),
    'label', p_key || ' = ' || round(p_value)));
  RETURN p_key || ' set to ' || round(p_value) || '.';
END $$;

-- ===== realms =====
ALTER TABLE realms ADD COLUMN IF NOT EXISTS status text NOT NULL DEFAULT 'OPEN';
ALTER TABLE realms ADD COLUMN IF NOT EXISTS max_population int;          -- NULL: no cap
ALTER TABLE realms ADD COLUMN IF NOT EXISTS migration_power_cap bigint;  -- NULL: any power may move in
DO $$ BEGIN
  ALTER TABLE realms ADD CONSTRAINT realms_status_ck CHECK (status IN ('OPEN', 'PROTECTED_NEW_REALM', 'FULL', 'MAINTENANCE'));
EXCEPTION WHEN duplicate_object THEN NULL; END $$;
UPDATE realms SET status = 'MAINTENANCE' WHERE id LIKE 'stress-%';   -- load-test realms: nobody moves in

CREATE OR REPLACE FUNCTION admin_set_realm(p_realm text, p_status text, p_max_population int, p_power_cap bigint) RETURNS text
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE me players := cf_admin_me(); r realms; st text := upper(coalesce(p_status, 'OPEN'));
BEGIN
  SELECT * INTO r FROM realms WHERE id = p_realm FOR UPDATE;
  IF NOT FOUND THEN RAISE EXCEPTION 'No such realm.'; END IF;
  IF st NOT IN ('OPEN', 'PROTECTED_NEW_REALM', 'FULL', 'MAINTENANCE') THEN RAISE EXCEPTION 'Unknown status.'; END IF;
  IF p_max_population IS NOT NULL AND p_max_population < 1 THEN RAISE EXCEPTION 'Population cap must be at least 1 (or empty for none).'; END IF;
  IF p_power_cap IS NOT NULL AND p_power_cap < 1 THEN RAISE EXCEPTION 'Power cap must be at least 1 (or empty for none).'; END IF;
  UPDATE realms SET status = st, max_population = p_max_population, migration_power_cap = p_power_cap WHERE id = r.id;
  PERFORM cf_admin_log(me.id, 'REALM', NULL, jsonb_build_object('realm', r.id, 'status', st, 'max_population', p_max_population,
    'power_cap', p_power_cap, 'label', r.name || ': ' || st
      || CASE WHEN p_max_population IS NOT NULL THEN ', cap ' || p_max_population || ' lords' ELSE '' END
      || CASE WHEN p_power_cap IS NOT NULL THEN ', power ≤ ' || p_power_cap ELSE '' END));
  RETURN r.name || ' updated.';
END $$;

-- ===== the log =====
CREATE TABLE IF NOT EXISTS migration_logs (
  id         bigserial PRIMARY KEY,
  player_id  uuid NOT NULL REFERENCES players(id) ON DELETE CASCADE,
  from_realm text NOT NULL,
  to_realm   text NOT NULL,
  paid_with  text NOT NULL,          -- GEMS / PASSAGE
  gem_cost   int NOT NULL DEFAULT 0,
  old_x int, old_y int, new_x int, new_y int,
  forfeited  jsonb NOT NULL DEFAULT '{}'::jsonb,
  created_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS migration_logs_player_idx ON migration_logs (player_id, created_at DESC);
ALTER TABLE migration_logs ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS migration_logs_own ON migration_logs;
CREATE POLICY migration_logs_own ON migration_logs FOR SELECT TO authenticated USING (player_id = (select auth.uid()));
REVOKE INSERT, UPDATE, DELETE ON migration_logs FROM anon, authenticated;

-- ===== helpers =====
CREATE OR REPLACE FUNCTION cf_realm_population(p_realm text) RETURNS int
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public AS $$
  SELECT count(*)::int FROM players WHERE home_realm_id = p_realm AND NOT is_bot
$$;
REVOKE ALL ON FUNCTION cf_realm_population(text) FROM PUBLIC, anon, authenticated;

/** What moving would cost in open resources: everything above the Storehouse protection. */
CREATE OR REPLACE FUNCTION cf_migration_forfeit(p players) RETURNS jsonb
LANGUAGE sql STABLE SET search_path = public AS $$
  SELECT jsonb_build_object(
    'food',   GREATEST(coalesce(p.food, 0)   - cf_vault_safe(p, 'food'), 0),
    'timber', GREATEST(coalesce(p.timber, 0) - cf_vault_safe(p, 'timber'), 0),
    'stone',  GREATEST(coalesce(p.stone, 0)  - cf_vault_safe(p, 'stone'), 0),
    'gold',   GREATEST(coalesce(p.gold, 0)   - cf_vault_safe(p, 'gold'), 0))
$$;
REVOKE ALL ON FUNCTION cf_migration_forfeit(players) FROM PUBLIC, anon, authenticated;

/**
 * The pre-flight checklist. Each check: key, ok, title, detail. Admins skip the castle, power,
 * population and cooldown limits (not the price, the alliance or the marches).
 */
CREATE OR REPLACE FUNCTION cf_migration_checks(me players, p_realm text) RETURNS jsonb
LANGUAGE plpgsql STABLE SECURITY DEFINER SET search_path = public AS $$
DECLARE
  t realms; adm boolean := cf_is_admin(me.id);
  cost int := cf_cfg('migration_gem_cost', 60000)::int;
  min_castle int := cf_cfg('migration_min_castle', 6)::int;
  cd interval := make_interval(hours => cf_cfg('migration_cooldown_hours', 168)::int);
  passages int := coalesce((me.items->>'REALM_PASSAGE')::int, 0);
  pop int; v_next timestamptz; ff jsonb := cf_migration_forfeit(me); ff_total bigint;
  checks jsonb := '[]'::jsonb; ok boolean; why text; busy text;
BEGIN
  SELECT * INTO t FROM realms WHERE id = p_realm;
  IF NOT FOUND THEN RAISE EXCEPTION 'That realm doesn''t exist.'; END IF;
  pop := cf_realm_population(t.id);

  -- 1. price
  checks := checks || jsonb_build_object('key', 'cost', 'ok', me.gems >= cost OR passages > 0,
    'title', CASE WHEN passages > 0 THEN 'Realm Passage ready (or ' || to_char(cost, 'FM999,999') || ' Gems)'
                  ELSE to_char(cost, 'FM999,999') || ' Gems' END,
    'detail', CASE WHEN passages > 0 THEN 'You hold ' || passages || ' Realm Passage' || CASE WHEN passages > 1 THEN 's' ELSE '' END || '.'
                   WHEN me.gems >= cost THEN 'You have ' || to_char(me.gems, 'FM999,999,999') || ' Gems.'
                   ELSE 'You need ' || to_char(cost - me.gems, 'FM999,999,999') || ' more Gems.' END);

  -- 2. the target realm
  ok := true; why := t.name || ' is open to new lords.';
  IF t.id = me.home_realm_id THEN ok := false; why := 'You already live in ' || t.name || '.';
  ELSIF t.status = 'MAINTENANCE' THEN ok := false; why := t.name || ' is closed for maintenance.';
  ELSIF NOT adm AND (t.status = 'FULL' OR (t.max_population IS NOT NULL AND pop >= t.max_population)) THEN
    ok := false; why := t.name || ' is full.';
  ELSIF NOT adm AND t.migration_power_cap IS NOT NULL AND me.power > t.migration_power_cap THEN
    ok := false; why := t.name || ' only takes lords up to ' || to_char(t.migration_power_cap, 'FM999,999,999') || ' power (you have '
      || to_char(me.power, 'FM999,999,999') || ').';
  ELSIF t.migration_power_cap IS NOT NULL THEN why := 'Power cap ' || to_char(t.migration_power_cap, 'FM999,999,999') || ': you qualify.';
  END IF;
  checks := checks || jsonb_build_object('key', 'realm', 'ok', ok, 'title', 'Target realm open', 'detail', why);

  -- 3. castle level
  checks := checks || jsonb_build_object('key', 'castle', 'ok', adm OR me.keep_level >= min_castle,
    'title', 'Castle level ' || min_castle || '+',
    'detail', 'Your castle is level ' || me.keep_level || '.');

  -- 4. alliance
  checks := checks || jsonb_build_object('key', 'alliance', 'ok', me.alliance_id IS NULL,
    'title', 'Not in an alliance',
    'detail', CASE WHEN me.alliance_id IS NULL THEN 'You are free to go.'
                   ELSE 'Leave your alliance first (alliances stay in their realm).' END);

  -- 5. marches, reinforcements, threats
  busy := CASE
    WHEN NOT cf_all_home(me.id) THEN 'Bring every march, rally, garrison and reinforcement home.'
    WHEN EXISTS (SELECT 1 FROM camps WHERE player_id = me.id) THEN 'Bring your camp home.'
    WHEN EXISTS (SELECT 1 FROM castle_reinforcements WHERE host_id = me.id) THEN 'Send home the troops reinforcing your castle.'
    WHEN EXISTS (SELECT 1 FROM marches WHERE target_type = 'KINGDOM' AND target_id = me.id::text AND status = 'MARCHING' AND player_id <> me.id)
      OR EXISTS (SELECT 1 FROM rallies WHERE target_type = 'KINGDOM' AND target_id = me.id::text AND status IN ('GATHERING', 'MARCHING'))
      THEN 'An enemy march is heading for your castle.'
    WHEN me.frenzy_until > now() THEN 'War Frenzy is still burning (' || ceil(extract(epoch FROM me.frenzy_until - now()) / 60)::int || ' min).'
    WHEN EXISTS (SELECT 1 FROM throne_reigns WHERE king_id = me.id AND (until IS NULL OR until > now())) THEN 'A reigning sovereign can''t leave the realm.'
    END;
  checks := checks || jsonb_build_object('key', 'marches', 'ok', busy IS NULL,
    'title', 'All troops home, no threats',
    'detail', coalesce(busy, 'Every march is home and nobody is coming for you.'));

  -- 6. hospital: kept as it is
  checks := checks || jsonb_build_object('key', 'hospital', 'ok', true,
    'title', 'Hospital travels with you', 'detail', 'Wounded troops stay in your hospital, nothing is lost.');

  -- 7. cooldown
  v_next := me.realm_moved_at + cd;
  checks := checks || jsonb_build_object('key', 'cooldown', 'ok', adm OR v_next IS NULL OR v_next <= now(),
    'title', 'Move cooldown clear',
    'detail', CASE WHEN v_next IS NULL OR v_next <= now() OR adm THEN 'Ready.'
                   WHEN v_next - now() > interval '1 day' THEN 'You can move again in ' || extract(day FROM v_next - now())::int || ' days.'
                   ELSE 'You can move again in ' || ceil(extract(epoch FROM v_next - now()) / 3600)::int || ' hours.' END,
    'next_at', v_next);

  -- 8. resources (a warning, not a blocker: confirmed with a checkbox)
  ff_total := (ff->>'food')::bigint + (ff->>'timber')::bigint + (ff->>'stone')::bigint + (ff->>'gold')::bigint;
  checks := checks || jsonb_build_object('key', 'resources', 'ok', true, 'warn', ff_total > 0,
    'title', CASE WHEN ff_total > 0 THEN 'Excess resources will be lost' ELSE 'Resources safe' END,
    'detail', CASE WHEN ff_total > 0 THEN 'Open resources above your Storehouse protection are forfeited on moving. Bag items and Gems travel intact.'
                   ELSE 'Everything is within your Storehouse protection. Bag items and Gems travel intact.' END);

  RETURN jsonb_build_object(
    'realm', t.id, 'realm_name', t.name, 'cost', cost, 'gems', me.gems, 'passages', passages,
    'admin', adm, 'forfeit', ff, 'forfeit_total', ff_total,
    'ready', NOT EXISTS (SELECT 1 FROM jsonb_array_elements(checks) c WHERE NOT (c->>'ok')::boolean),
    'checks', checks);
END $$;
REVOKE ALL ON FUNCTION cf_migration_checks(players, text) FROM PUBLIC, anon, authenticated;

-- ===== the browser =====
CREATE OR REPLACE FUNCTION realm_directory() RETURNS jsonb
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public AS $$
  SELECT coalesce(jsonb_agg(x ORDER BY (x->>'number')::int), '[]'::jsonb) FROM (
    SELECT jsonb_build_object(
      'id', r.id, 'name', r.name, 'theme', r.biome_theme,
      'number', row_number() OVER (ORDER BY r.opened_at, r.id),
      'age_days', GREATEST(0, extract(day FROM now() - r.opened_at))::int,
      'status', CASE WHEN r.status = 'OPEN' AND r.max_population IS NOT NULL AND cf_realm_population(r.id) >= r.max_population THEN 'FULL' ELSE r.status END,
      'population', cf_realm_population(r.id), 'max_population', r.max_population, 'power_cap', r.migration_power_cap,
      'home', r.id = (SELECT home_realm_id FROM players WHERE id = auth.uid()),
      'king', (SELECT username FROM players WHERE id = cf_realm_king(r.id)),
      'king_tag', (SELECT a.tag FROM players p JOIN alliances a ON a.id = p.alliance_id WHERE p.id = cf_realm_king(r.id)),
      'top_lords', (SELECT coalesce(jsonb_agg(jsonb_build_object('name', p.username, 'tag', a.tag, 'power', p.power, 'castle', p.keep_level) ORDER BY p.power DESC), '[]'::jsonb)
                      FROM (SELECT * FROM players WHERE home_realm_id = r.id AND NOT is_bot ORDER BY power DESC LIMIT 5) p
                      LEFT JOIN alliances a ON a.id = p.alliance_id),
      'top_alliances', (SELECT coalesce(jsonb_agg(jsonb_build_object('name', s.name, 'tag', s.tag, 'power', s.pw, 'members', s.n) ORDER BY s.pw DESC), '[]'::jsonb)
                      FROM (SELECT a.name, a.tag, sum(p.power) pw, count(*) n FROM alliances a JOIN players p ON p.alliance_id = a.id
                             WHERE a.realm_id = r.id GROUP BY a.id ORDER BY sum(p.power) DESC LIMIT 3) s)
    ) x FROM realms r
    WHERE r.id NOT LIKE 'stress-%' OR EXISTS (SELECT 1 FROM admins WHERE player_id = auth.uid())   -- test realms: admins only
  ) q
$$;

CREATE OR REPLACE FUNCTION realm_migration_check(p_realm text) RETURNS jsonb
LANGUAGE plpgsql STABLE SECURITY DEFINER SET search_path = public AS $$
DECLARE me players;
BEGIN
  IF auth.uid() IS NULL THEN RAISE EXCEPTION 'Not signed in'; END IF;
  SELECT * INTO me FROM players WHERE id = auth.uid();
  IF NOT FOUND THEN RAISE EXCEPTION 'No empire found. Restart the app.'; END IF;
  RETURN cf_migration_checks(me, p_realm);
END $$;

-- ===== the move =====
DROP FUNCTION IF EXISTS migrate_realm(text, text);
CREATE OR REPLACE FUNCTION migrate_realm(p_realm text, p_pay text DEFAULT 'GEMS', p_accept_forfeit boolean DEFAULT false) RETURNS players
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE
  me players := cf_me_for_update();   -- accrues, then row-locks: a double tap waits here and fails the cooldown
  target realms; s record; chk jsonb; c jsonb; pay text := upper(coalesce(p_pay, 'GEMS'));
  cost int; ff jsonb; paid text; spent int := 0;
BEGIN
  SELECT * INTO target FROM realms WHERE id = p_realm FOR SHARE;
  IF NOT FOUND THEN RAISE EXCEPTION 'That realm doesn''t exist.'; END IF;

  chk := cf_migration_checks(me, p_realm);
  FOR c IN SELECT * FROM jsonb_array_elements(chk->'checks') LOOP
    IF NOT (c->>'ok')::boolean AND c->>'key' <> 'cost' THEN RAISE EXCEPTION '%', c->>'detail'; END IF;
  END LOOP;
  IF (chk->>'forfeit_total')::bigint > 0 AND NOT coalesce(p_accept_forfeit, false) THEN
    RAISE EXCEPTION 'Confirm that resources above your Storehouse protection will be lost.';
  END IF;

  s := cf_castle_spot_outer(p_realm, me.id);
  IF s.x IS NULL THEN RAISE EXCEPTION 'No open ground found in %. Try again.', target.name; END IF;

  -- the price
  cost := (chk->>'cost')::int;
  IF pay = 'ITEM' THEN
    IF coalesce((me.items->>'REALM_PASSAGE')::int, 0) < 1 THEN RAISE EXCEPTION 'You have no Realm Passage.'; END IF;
    UPDATE players SET items = items || jsonb_build_object('REALM_PASSAGE', (items->>'REALM_PASSAGE')::int - 1) WHERE id = me.id;
    paid := 'PASSAGE';
  ELSE
    IF me.gems < cost THEN RAISE EXCEPTION 'You need % more Gems.', to_char(cost - me.gems, 'FM999,999,999'); END IF;
    IF cost > 0 THEN PERFORM cf_spend_gems(me.id, cost); END IF;
    paid := 'GEMS'; spent := cost;
  END IF;

  -- open resources above the Storehouse protection stay behind
  ff := chk->'forfeit';
  UPDATE players SET food = food - (ff->>'food')::bigint, timber = timber - (ff->>'timber')::bigint,
                     stone = stone - (ff->>'stone')::bigint, gold = gold - (ff->>'gold')::bigint
   WHERE id = me.id;

  -- leave the old realm behind
  UPDATE alliance_invites SET status = 'EXPIRED' WHERE target_id = me.id AND status = 'PENDING';
  DELETE FROM alliance_applications WHERE player_id = me.id AND status = 'PENDING';
  DELETE FROM teleport_invites WHERE target_id = me.id;
  DELETE FROM royal_titles WHERE player_id = me.id AND realm_id = me.home_realm_id;
  UPDATE arena_teams SET realm_id = p_realm WHERE player_id = me.id;

  UPDATE players SET home_realm_id = p_realm, pos_x = s.x, pos_y = s.y, active_visit_realm_id = NULL, realm_moved_at = now()
   WHERE id = me.id;
  PERFORM cf_apply_shield(me.id, 8);

  INSERT INTO migration_logs (player_id, from_realm, to_realm, paid_with, gem_cost, old_x, old_y, new_x, new_y, forfeited)
  VALUES (me.id, me.home_realm_id, p_realm, paid, spent, me.pos_x, me.pos_y, s.x, s.y, ff);

  PERFORM cf_system_mail(me.id, format('Welcome to %s', target.name),
    format('Your castle now stands at X:%s Y:%s in %s. An 8-hour shield guards your arrival.%s Find a new alliance from the Alliance tab.',
      s.x, s.y, target.name,
      CASE WHEN (chk->>'forfeit_total')::bigint > 0 THEN ' Resources above your Storehouse protection were left behind.' ELSE '' END));
  SELECT * INTO me FROM players WHERE id = me.id;
  RETURN me;
END $$;

-- ===== admin_give: Realm Passage as a free move =====
CREATE OR REPLACE FUNCTION admin_give(p_player uuid, p_what text, p_qty bigint, p_key text DEFAULT NULL::text, p_note text DEFAULT NULL::text)
RETURNS text LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE me players := cf_admin_me(); t players; v_label text; v_note text := left(trim(coalesce(p_note, '')), 200);
BEGIN
  SELECT * INTO t FROM players WHERE id = p_player FOR UPDATE;
  IF NOT FOUND THEN RAISE EXCEPTION 'No such lord.'; END IF;
  IF p_what IN ('GEMS','FOOD','TIMBER','STONE','GOLD','ITEM') AND (p_qty IS NULL OR p_qty < 1) THEN RAISE EXCEPTION 'Give at least 1.'; END IF;
  CASE p_what
    WHEN 'GEMS' THEN
      IF p_qty > 100000 THEN RAISE EXCEPTION 'At most 100,000 gems at a time.'; END IF;
      UPDATE players SET gems = gems + p_qty WHERE id = t.id;
      v_label := to_char(p_qty, 'FM999,999,999') || ' Gems';
    WHEN 'FOOD', 'TIMBER', 'STONE', 'GOLD' THEN
      IF p_qty > 100000000 THEN RAISE EXCEPTION 'At most 100M at a time.'; END IF;
      EXECUTE format('UPDATE players SET %I = %I + $1 WHERE id = $2', lower(p_what), lower(p_what)) USING p_qty, t.id;
      v_label := to_char(p_qty, 'FM999,999,999') || ' ' || CASE p_what WHEN 'TIMBER' THEN 'Wood' ELSE initcap(p_what) END;
    WHEN 'ITEM' THEN
      IF p_key IS NULL OR p_key !~ '^[A-Z_0-9]{2,24}$' THEN RAISE EXCEPTION 'Pick an item.'; END IF;
      IF p_qty > 10000 THEN RAISE EXCEPTION 'At most 10,000 items at a time.'; END IF;
      IF p_key = 'REALM_PASSAGE' THEN   -- part 156: a free realm move
        IF p_qty > 10 THEN RAISE EXCEPTION 'At most 10 Realm Passages at a time.'; END IF;
        UPDATE players SET items = coalesce(items, '{}'::jsonb)
          || jsonb_build_object('REALM_PASSAGE', coalesce((items->>'REALM_PASSAGE')::int, 0) + p_qty) WHERE id = t.id;
        v_label := p_qty || ' × Realm Passage (free realm move)';
      ELSE
        PERFORM cf_loot_grant(t.id, p_key, p_qty::int, NULL, '{"res":{},"speedups":{},"materials":{},"hero":{"shards":{}}}'::jsonb);
        v_label := to_char(p_qty, 'FM999,999') || ' × ' || cf_loot_label(p_key);
      END IF;
    WHEN 'DECOR' THEN
      IF p_key = 'BULLISHNESS' THEN   -- part 145: the whole set
        PERFORM cf_decor_grant(t.id, k, CASE WHEN coalesce(p_qty, 0) > 0 THEN p_qty::int END)
          FROM unnest(ARRAY['BULL_KEEP','BULL_WINGS','BULL_FRAME','BULL_BUBBLE']) k;
        v_label := 'the Bullishness set (castle, wings, frame and chat bubble)'
          || CASE WHEN coalesce(p_qty, 0) > 0 THEN ' (' || p_qty || ' days)' ELSE ' (permanent)' END;
      ELSE
        IF NOT EXISTS (SELECT 1 FROM decor_items WHERE key = p_key AND NOT is_default AND NOT admin_only) THEN
          RAISE EXCEPTION 'Pick a decoration (admin-only pieces cannot be given).';
        END IF;
        PERFORM cf_decor_grant(t.id, p_key, CASE WHEN coalesce(p_qty, 0) > 0 THEN p_qty::int END);
        v_label := (SELECT title FROM decor_items WHERE key = p_key)
          || CASE WHEN coalesce(p_qty, 0) > 0 THEN ' (' || p_qty || ' days)' ELSE ' (permanent)' END;
      END IF;
    ELSE RAISE EXCEPTION 'Unknown gift.';
  END CASE;
  PERFORM cf_system_mail(t.id, 'A gift from the realm''s stewards',
    'You received ' || v_label || '.' || CASE WHEN v_note <> '' THEN E'\n\n' || v_note ELSE '' END);
  PERFORM cf_admin_log(me.id, 'GIVE', t.id, jsonb_build_object('what', p_what, 'key', p_key, 'qty', p_qty, 'label', v_label, 'note', v_note));
  RETURN v_label || ' sent to ' || t.username || '.';
END $$;

-- admin view of the settings
CREATE OR REPLACE FUNCTION admin_migration_settings() RETURNS jsonb
LANGUAGE plpgsql VOLATILE SECURITY DEFINER SET search_path = public AS $$
DECLARE me players := cf_admin_me();
BEGIN
  RETURN jsonb_build_object(
    'cost', cf_cfg('migration_gem_cost', 60000), 'min_castle', cf_cfg('migration_min_castle', 6),
    'cooldown_hours', cf_cfg('migration_cooldown_hours', 168),
    'realms', (SELECT coalesce(jsonb_agg(jsonb_build_object('id', id, 'name', name, 'status', status,
                 'max_population', max_population, 'power_cap', migration_power_cap, 'population', cf_realm_population(id)) ORDER BY opened_at, id), '[]'::jsonb)
                 FROM realms),
    'recent', (SELECT coalesce(jsonb_agg(jsonb_build_object('name', p.username, 'from', l.from_realm, 'to', l.to_realm, 'paid', l.paid_with,
                 'gems', l.gem_cost, 'at', l.created_at) ORDER BY l.created_at DESC), '[]'::jsonb)
                 FROM (SELECT * FROM migration_logs ORDER BY created_at DESC LIMIT 20) l JOIN players p ON p.id = l.player_id));
END $$;

REVOKE ALL ON FUNCTION admin_set_config(text, numeric), admin_set_realm(text, text, int, bigint), realm_directory(),
  realm_migration_check(text), migrate_realm(text, text, boolean), admin_give(uuid, text, bigint, text, text),
  admin_migration_settings() FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION admin_set_config(text, numeric), admin_set_realm(text, text, int, bigint), realm_directory(),
  realm_migration_check(text), migrate_realm(text, text, boolean), admin_give(uuid, text, bigint, text, text),
  admin_migration_settings() TO authenticated;
