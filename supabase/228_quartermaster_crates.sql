-- 228: Storehouse Exchange, phase 2: the Quartermaster crate shop (open resources -> safe crates in the Bag).
--   Deals rotate every 6 hours on UTC windows (00/06/12/18), worked out per player from the window, so there is
--   nothing to re-roll and no paid refresh. Stock is small, and every purchase counts toward the same daily
--   exchange limit as Transmute (refused past 250% of the quota), so crates can't hide a whole stockpile.
--   Slots: 1-2 Lv 1  one resource -> a crate of a different one, 25% packing fee, stock 3
--          3   Lv 1  Food + Wood -> Stone crate, 20% fee, stock 2
--          4   Lv 5  Wood + Stone -> Gold crate, 20% fee, stock 2
--          5   Lv 12 Quartermaster Bargain: X -> X crate at 0% or 5%, stock 1
--   Crate size: the largest standard crate (cf_crate_sizes) worth no more than quota/20 (slots 1-2) or quota/10
--   (slots 3-5) in Food-equivalent value, never below the 2nd size.
--   Refused while a hostile march or rally is incoming, and during War Frenzy (frenzy_until).

CREATE TABLE IF NOT EXISTS storehouse_crate_buys (
  player_id uuid NOT NULL REFERENCES players(id) ON DELETE CASCADE,
  window_start timestamptz NOT NULL,
  slot int NOT NULL CHECK (slot BETWEEN 1 AND 5),
  bought int NOT NULL DEFAULT 0,
  PRIMARY KEY (player_id, window_start, slot)
);
ALTER TABLE storehouse_crate_buys ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS "read own crate buys" ON storehouse_crate_buys;
CREATE POLICY "read own crate buys" ON storehouse_crate_buys FOR SELECT TO authenticated USING (player_id = (SELECT auth.uid()));
REVOKE ALL ON storehouse_crate_buys FROM anon;
REVOKE INSERT, UPDATE, DELETE, TRUNCATE ON storehouse_crate_buys FROM authenticated;
GRANT SELECT ON storehouse_crate_buys TO authenticated;

-- Start of the current 6-hour UTC window.
CREATE OR REPLACE FUNCTION cf_crate_window(p_at timestamptz DEFAULT now()) RETURNS timestamptz
LANGUAGE sql STABLE AS $$
  SELECT (date_trunc('day', p_at AT TIME ZONE 'utc') + interval '6 hours' * floor(extract(hour FROM p_at AT TIME ZONE 'utc') / 6)) AT TIME ZONE 'utc'
$$;

-- Largest standard crate of p_res worth at most p_value (Food-equivalent), at least the 2nd size.
CREATE OR REPLACE FUNCTION cf_crate_pick(p_res text, p_value numeric) RETURNS bigint
LANGUAGE plpgsql STABLE AS $$
DECLARE sizes bigint[] := cf_crate_sizes(p_res); i int; best bigint := sizes[2];
BEGIN
  FOR i IN 2..6 LOOP IF sizes[i] * cf_res_weight(p_res) <= p_value THEN best := sizes[i]; END IF; END LOOP;
  RETURN best;
END $$;

-- The player's deals for a window: [{slot, unlock, cost:{res:amt}, reward_res, reward_size, fee_pct, stock, value}].
CREATE OR REPLACE FUNCTION cf_crate_shop(p players, p_window timestamptz) RETURNS jsonb
LANGUAGE plpgsql STABLE SECURITY DEFINER SET search_path = public AS $$
DECLARE res text[] := ARRAY['food', 'timber', 'stone', 'gold']; q bigint; out jsonb := '[]'::jsonb;
        s int; h bigint; src text; dst text; size bigint; val numeric; fee int; others text[];
BEGIN
  SELECT daily_clean_quota_value INTO q FROM storehouse_exchange_config WHERE level = LEAST(GREATEST(coalesce(p.storehouse_level, 1), 1), 25);
  FOR s IN 1..5 LOOP
    h := abs(hashtext(p.id::text || '|' || extract(epoch FROM p_window)::bigint || '|' || s));
    IF s <= 2 THEN
      src := res[1 + h % 4];
      others := ARRAY(SELECT x FROM unnest(res) x WHERE x <> src);
      dst := others[1 + (h / 4) % 3];
      fee := 25; size := cf_crate_pick(dst, q / 20.0); val := size * cf_res_weight(dst);
      out := out || jsonb_build_object('slot', s, 'unlock', 1, 'stock', 3, 'fee_pct', fee, 'reward_res', dst, 'reward_size', size,
        'value', round(val), 'cost', jsonb_build_object(src, ceil(val * (100 + fee) / 100 / cf_res_weight(src) / 100) * 100));
    ELSIF s <= 4 THEN
      IF s = 3 THEN src := 'food'; dst := 'stone'; ELSE src := 'stone'; dst := 'gold'; END IF;
      fee := 20; size := cf_crate_pick(dst, q / 10.0); val := size * cf_res_weight(dst);
      out := out || jsonb_build_object('slot', s, 'unlock', CASE s WHEN 3 THEN 1 ELSE 5 END, 'stock', 2, 'fee_pct', fee,
        'reward_res', dst, 'reward_size', size, 'value', round(val),
        'cost', jsonb_build_object(src, ceil(val * (100 + fee) / 200 / cf_res_weight(src) / 100) * 100,
                                   'timber', ceil(val * (100 + fee) / 200 / 100) * 100));
    ELSE
      dst := res[1 + h % 4]; fee := CASE WHEN (h / 4) % 2 = 0 THEN 0 ELSE 5 END;
      size := cf_crate_pick(dst, q / 10.0); val := size * cf_res_weight(dst);
      out := out || jsonb_build_object('slot', s, 'unlock', 12, 'stock', 1, 'fee_pct', fee, 'reward_res', dst, 'reward_size', size,
        'value', round(val), 'cost', jsonb_build_object(dst, ceil(size * (100 + fee) / 100.0 / 100) * 100));
    END IF;
  END LOOP;
  RETURN out;
END $$;

CREATE OR REPLACE FUNCTION rpc_get_crate_shop() RETURNS jsonb
LANGUAGE plpgsql STABLE SECURITY DEFINER SET search_path = public AS $$
DECLARE me players; w timestamptz := cf_crate_window(); deals jsonb; d jsonb; out jsonb := '[]'::jsonb; b int;
BEGIN
  SELECT * INTO me FROM players WHERE id = auth.uid();
  IF NOT FOUND THEN RAISE EXCEPTION 'No empire found. Restart the app.'; END IF;
  deals := cf_crate_shop(me, w);
  FOR d IN SELECT * FROM jsonb_array_elements(deals) LOOP
    SELECT bought INTO b FROM storehouse_crate_buys WHERE player_id = me.id AND window_start = w AND slot = (d->>'slot')::int;
    out := out || (d || jsonb_build_object('left', GREATEST((d->>'stock')::int - coalesce(b, 0), 0),
                                           'locked', coalesce(me.storehouse_level, 1) < (d->>'unlock')::int));
  END LOOP;
  RETURN jsonb_build_object('window_start', w, 'next_at', w + interval '6 hours', 'slots', out,
    'locked_incoming', cf_under_attack(me.id), 'frenzy_until', CASE WHEN me.frenzy_until > now() THEN me.frenzy_until END);
END $$;

CREATE OR REPLACE FUNCTION rpc_buy_crate_slot(p_slot_index int, p_quantity int DEFAULT 1) RETURNS jsonb
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE me players; w timestamptz := cf_crate_window(); d jsonb; c storehouse_exchange_config; n int := coalesce(p_quantity, 1);
        b int; k text; amt bigint; have bigint; spent numeric := 0; used bigint; today date := (now() AT TIME ZONE 'utc')::date;
BEGIN
  IF p_slot_index NOT BETWEEN 1 AND 5 THEN RAISE EXCEPTION 'Unknown deal.'; END IF;
  IF n < 1 THEN RAISE EXCEPTION 'Buy at least one.'; END IF;
  me := cf_me_for_update();
  IF cf_under_attack(me.id) THEN RAISE EXCEPTION 'INCOMING_ATTACK_LOCKOUT: Storehouse sealed: an enemy march is heading for your castle.'; END IF;
  IF me.frenzy_until > now() THEN RAISE EXCEPTION 'WAR_FRENZY_ACTIVE: The Quartermaster won''t pack crates during War Frenzy.'; END IF;
  d := cf_crate_shop(me, w) -> (p_slot_index - 1);
  IF coalesce(me.storehouse_level, 1) < (d->>'unlock')::int THEN RAISE EXCEPTION 'Unlocks at Storehouse Lv %.', d->>'unlock'; END IF;
  INSERT INTO storehouse_crate_buys (player_id, window_start, slot) VALUES (me.id, w, p_slot_index) ON CONFLICT DO NOTHING;
  SELECT bought INTO b FROM storehouse_crate_buys WHERE player_id = me.id AND window_start = w AND slot = p_slot_index FOR UPDATE;
  IF b + n > (d->>'stock')::int THEN RAISE EXCEPTION 'SOLD_OUT: Only % left in this caravan.', GREATEST((d->>'stock')::int - b, 0); END IF;
  FOR k, amt IN SELECT key, value::bigint FROM jsonb_each_text(d->'cost') LOOP
    have := CASE k WHEN 'food' THEN me.food WHEN 'timber' THEN me.timber WHEN 'stone' THEN me.stone ELSE me.gold END;
    IF have < amt * n THEN RAISE EXCEPTION 'INSUFFICIENT_OPEN_RESOURCES: Not enough open %.', CASE k WHEN 'timber' THEN 'Wood' ELSE initcap(k) END; END IF;
    spent := spent + amt * n * cf_res_weight(k);
  END LOOP;
  -- counts toward the daily exchange limit (same as Transmute)
  SELECT * INTO c FROM storehouse_exchange_config WHERE level = LEAST(GREATEST(coalesce(me.storehouse_level, 1), 1), 25);
  INSERT INTO storehouse_daily_usage (player_id, utc_date) VALUES (me.id, today) ON CONFLICT DO NOTHING;
  SELECT used_weight_value INTO used FROM storehouse_daily_usage WHERE player_id = me.id AND utc_date = today FOR UPDATE;
  IF used + spent > c.daily_clean_quota_value * 2.5 THEN RAISE EXCEPTION 'DAILY_QUOTA_EXCEEDED: That passes today''s exchange limit. It resets at 00:00 UTC.'; END IF;
  FOR k, amt IN SELECT key, value::bigint FROM jsonb_each_text(d->'cost') LOOP
    EXECUTE format('UPDATE players SET %1$I = %1$I - $1 WHERE id = $2', k) USING amt * n, me.id;
  END LOOP;
  UPDATE storehouse_daily_usage SET used_weight_value = used_weight_value + ceil(spent)::bigint WHERE player_id = me.id AND utc_date = today;
  UPDATE storehouse_crate_buys SET bought = bought + n WHERE player_id = me.id AND window_start = w AND slot = p_slot_index;
  PERFORM cf_give_crates(me.id, d->>'reward_res', (d->>'reward_size')::bigint, n);
  RETURN jsonb_build_object('slot', p_slot_index, 'crates', n, 'reward_res', d->>'reward_res', 'reward_size', (d->>'reward_size')::bigint,
    'left', (d->>'stock')::int - b - n);
END $$;

REVOKE ALL ON FUNCTION cf_crate_window(timestamptz) FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION cf_crate_pick(text, numeric) FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION cf_crate_shop(players, timestamptz) FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION rpc_get_crate_shop() FROM PUBLIC, anon;
REVOKE ALL ON FUNCTION rpc_buy_crate_slot(int, int) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION rpc_get_crate_shop() TO authenticated;
GRANT EXECUTE ON FUNCTION rpc_buy_crate_slot(int, int) TO authenticated;
