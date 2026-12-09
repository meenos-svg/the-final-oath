-- 227: Storehouse Exchange, phase 1: Transmute (open resource -> open resource).
--   Weights follow the game's own gathering rates (cf_tile_rate): Food 1, Wood 1, Stone 20/9 (~2.2), Gold 25/3 (~8.3).
--   Fee by Storehouse level: 30% at Lv 1 down 0.625% a level to 15% at Lv 25.
--   Daily clean quota (Food-equivalent value, UTC day): 250K at Lv 1 rising smoothly to 15M at Lv 25.
--     0-100% of the quota: the level's fee. 100-250%: 40% on that part. Past 250%: refused until 00:00 UTC.
--   Refused while any hostile march or rally is heading for your castle (scouts don't count).
--   Output always lands as open resources in the top bar.

CREATE TABLE IF NOT EXISTS storehouse_exchange_config (
  level int PRIMARY KEY CHECK (level BETWEEN 1 AND 25),
  base_tax_bps int NOT NULL,
  daily_clean_quota_value bigint NOT NULL
);
INSERT INTO storehouse_exchange_config (level, base_tax_bps, daily_clean_quota_value)
SELECT l, round(3000 - 62.5 * (l - 1))::int, (round(250000 * power(60.0, (l - 1) / 24.0) / 1000) * 1000)::bigint
FROM generate_series(1, 25) l
ON CONFLICT (level) DO UPDATE SET base_tax_bps = EXCLUDED.base_tax_bps, daily_clean_quota_value = EXCLUDED.daily_clean_quota_value;
ALTER TABLE storehouse_exchange_config ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS "read exchange config" ON storehouse_exchange_config;
CREATE POLICY "read exchange config" ON storehouse_exchange_config FOR SELECT TO authenticated USING (true);
REVOKE ALL ON storehouse_exchange_config FROM anon;
REVOKE INSERT, UPDATE, DELETE, TRUNCATE ON storehouse_exchange_config FROM authenticated;
GRANT SELECT ON storehouse_exchange_config TO authenticated;

CREATE TABLE IF NOT EXISTS storehouse_daily_usage (
  player_id uuid NOT NULL REFERENCES players(id) ON DELETE CASCADE,
  utc_date date NOT NULL,
  used_weight_value bigint NOT NULL DEFAULT 0,
  PRIMARY KEY (player_id, utc_date)
);
ALTER TABLE storehouse_daily_usage ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS "read own exchange usage" ON storehouse_daily_usage;
CREATE POLICY "read own exchange usage" ON storehouse_daily_usage FOR SELECT TO authenticated USING (player_id = (SELECT auth.uid()));
REVOKE ALL ON storehouse_daily_usage FROM anon;
REVOKE INSERT, UPDATE, DELETE, TRUNCATE ON storehouse_daily_usage FROM authenticated;
GRANT SELECT ON storehouse_daily_usage TO authenticated;

-- Food-equivalent value of one unit.
CREATE OR REPLACE FUNCTION cf_res_weight(p_res text) RETURNS numeric
LANGUAGE sql IMMUTABLE AS $$
  SELECT CASE upper(p_res) WHEN 'FOOD' THEN 1 WHEN 'TIMBER' THEN 1 WHEN 'WOOD' THEN 1
                           WHEN 'STONE' THEN 20 / 9.0 WHEN 'GOLD' THEN 25 / 3.0 END
$$;

-- Any hostile march or rally heading for this castle (reinforcements and scouts don't count).
CREATE OR REPLACE FUNCTION cf_under_attack(p_id uuid) RETURNS boolean
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public AS $$
  SELECT EXISTS (SELECT 1 FROM marches m WHERE m.target_type = 'KINGDOM' AND m.target_id = p_id::text
                   AND m.status = 'MARCHING' AND m.rally_id IS NULL AND m.march_type IS DISTINCT FROM 'REINFORCE')
      OR EXISTS (SELECT 1 FROM rallies r WHERE r.target_type = 'KINGDOM' AND r.target_id = p_id::text
                   AND r.status IN ('GATHERING', 'MARCHING'))
$$;

-- Net Food-equivalent value after the progressive fee. NULL = over the 250% hard cap.
CREATE OR REPLACE FUNCTION cf_exchange_net(p_used bigint, p_value numeric, p_quota bigint, p_base_bps int) RETURNS numeric
LANGUAGE sql IMMUTABLE AS $$
  SELECT CASE WHEN p_used + p_value > p_quota * 2.5 THEN NULL ELSE
    GREATEST(LEAST(p_used + p_value, p_quota) - p_used, 0) * (1 - p_base_bps / 10000.0)
    + GREATEST(p_used + p_value - GREATEST(p_used, p_quota), 0) * 0.6 END
$$;

CREATE OR REPLACE FUNCTION rpc_get_storehouse_exchange_state() RETURNS jsonb
LANGUAGE plpgsql STABLE SECURITY DEFINER SET search_path = public AS $$
DECLARE me players; c storehouse_exchange_config; used bigint;
BEGIN
  SELECT * INTO me FROM players WHERE id = auth.uid();
  IF NOT FOUND THEN RAISE EXCEPTION 'No empire found. Restart the app.'; END IF;
  SELECT * INTO c FROM storehouse_exchange_config WHERE level = LEAST(GREATEST(coalesce(me.storehouse_level, 1), 1), 25);
  SELECT used_weight_value INTO used FROM storehouse_daily_usage WHERE player_id = me.id AND utc_date = (now() AT TIME ZONE 'utc')::date;
  RETURN jsonb_build_object(
    'storehouse_level', c.level, 'base_tax_bps', c.base_tax_bps,
    'quota_used', coalesce(used, 0), 'quota_max', c.daily_clean_quota_value, 'hard_cap', (c.daily_clean_quota_value * 2.5)::bigint,
    'resets_at', (date_trunc('day', now() AT TIME ZONE 'utc') + interval '1 day') AT TIME ZONE 'utc',
    'locked_incoming', cf_under_attack(me.id),
    'safe', jsonb_build_object('food', cf_vault_safe(me, 'food'), 'timber', cf_vault_safe(me, 'timber'),
                               'stone', cf_vault_safe(me, 'stone'), 'gold', cf_vault_safe(me, 'gold')));
END $$;

CREATE OR REPLACE FUNCTION rpc_transmute_resources(p_source_res text, p_target_res text, p_input_amount bigint) RETURNS jsonb
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE me players; c storehouse_exchange_config; src text := lower(p_source_res); dst text := lower(p_target_res);
        used bigint; have bigint; val numeric; net numeric; outp bigint; today date := (now() AT TIME ZONE 'utc')::date;
BEGIN
  IF src = 'wood' THEN src := 'timber'; END IF;
  IF dst = 'wood' THEN dst := 'timber'; END IF;
  IF src NOT IN ('food', 'timber', 'stone', 'gold') OR dst NOT IN ('food', 'timber', 'stone', 'gold') THEN RAISE EXCEPTION 'Unknown resource.'; END IF;
  IF src = dst THEN RAISE EXCEPTION 'Pick two different resources.'; END IF;
  IF coalesce(p_input_amount, 0) <= 0 THEN RAISE EXCEPTION 'Enter an amount to exchange.'; END IF;
  me := cf_me_for_update();
  IF cf_under_attack(me.id) THEN RAISE EXCEPTION 'INCOMING_ATTACK_LOCKOUT: Storehouse sealed: an enemy march is heading for your castle.'; END IF;
  have := CASE src WHEN 'food' THEN me.food WHEN 'timber' THEN me.timber WHEN 'stone' THEN me.stone ELSE me.gold END;
  IF have < p_input_amount THEN RAISE EXCEPTION 'INSUFFICIENT_OPEN_RESOURCES: Not enough open %.', initcap(src); END IF;
  SELECT * INTO c FROM storehouse_exchange_config WHERE level = LEAST(GREATEST(coalesce(me.storehouse_level, 1), 1), 25);
  INSERT INTO storehouse_daily_usage (player_id, utc_date) VALUES (me.id, today) ON CONFLICT DO NOTHING;
  SELECT used_weight_value INTO used FROM storehouse_daily_usage WHERE player_id = me.id AND utc_date = today FOR UPDATE;
  val := p_input_amount * cf_res_weight(src);
  net := cf_exchange_net(used, val, c.daily_clean_quota_value, c.base_tax_bps);
  IF net IS NULL THEN RAISE EXCEPTION 'DAILY_QUOTA_EXCEEDED: That passes today''s exchange limit. It resets at 00:00 UTC.'; END IF;
  outp := floor(net / cf_res_weight(dst));
  IF outp < 1 THEN RAISE EXCEPTION 'Too small to exchange.'; END IF;
  UPDATE storehouse_daily_usage SET used_weight_value = used_weight_value + ceil(val)::bigint WHERE player_id = me.id AND utc_date = today;
  EXECUTE format('UPDATE players SET %I = %I - $1, %I = LEAST(%I + $2, 999999999) WHERE id = $3', src, src, dst, dst)
    USING p_input_amount, outp, me.id;
  RETURN jsonb_build_object('spent', p_input_amount, 'source', src, 'target', dst, 'received', outp,
    'fee_pct', round((1 - net / val) * 100, 2), 'quota_used', used + ceil(val)::bigint);
END $$;

REVOKE ALL ON FUNCTION cf_res_weight(text) FROM PUBLIC, anon;
REVOKE ALL ON FUNCTION cf_under_attack(uuid) FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION cf_exchange_net(bigint, numeric, bigint, int) FROM PUBLIC, anon;
REVOKE ALL ON FUNCTION rpc_get_storehouse_exchange_state() FROM PUBLIC, anon;
REVOKE ALL ON FUNCTION rpc_transmute_resources(text, text, bigint) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION rpc_get_storehouse_exchange_state() TO authenticated;
GRANT EXECUTE ON FUNCTION rpc_transmute_resources(text, text, bigint) TO authenticated;
GRANT EXECUTE ON FUNCTION cf_res_weight(text) TO authenticated;
GRANT EXECUTE ON FUNCTION cf_exchange_net(bigint, numeric, bigint, int) TO authenticated;
