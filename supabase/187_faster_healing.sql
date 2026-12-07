-- 187: Faster healing, by tier.
--   Was 2 s a troop whatever its tier, -2% per hospital level (max -40%).
--   Now T1 0.3 s, T2 0.5 s, T3 0.8 s, T4+ 1.2 s a troop (each troop type's wounded tier mix, from
--   wounded_stacks), -3% per hospital level (max -60%), then research / talents / titles / alliance tech
--   as before; at least 10 s. Heals already running finish on their old timer.

CREATE OR REPLACE FUNCTION cf_heal_tier_secs(p_tier int) RETURNS numeric
LANGUAGE sql IMMUTABLE AS $$
  SELECT CASE WHEN p_tier <= 1 THEN 0.3 WHEN p_tier = 2 THEN 0.5 WHEN p_tier = 3 THEN 0.8 ELSE 1.2 END::numeric
$$;

-- Seconds to heal p_pick ({type: count}) before speed bonuses, from the tier mix in p_stacks
-- ({type: {tier: count}}) and the hospital level.
CREATE OR REPLACE FUNCTION cf_heal_base_secs(p_stacks jsonb, p_pick jsonb, p_level int) RETURNS numeric
LANGUAGE sql IMMUTABLE AS $$
  SELECT GREATEST(coalesce(sum(x.q * x.per), 0) * (1 - LEAST(GREATEST(p_level, 1) * 3, 60) / 100.0), 10)
    FROM (SELECT k.value::numeric AS q,
                 coalesce((SELECT sum(s.value::numeric * cf_heal_tier_secs(s.key::int)) / NULLIF(sum(s.value::numeric), 0)
                             FROM jsonb_each_text(coalesce(p_stacks -> k.key, '{}'::jsonb)) s), 0.3) AS per
            FROM jsonb_each_text(coalesce(p_pick, '{}'::jsonb)) k) x
$$;

-- The old helper, kept for anything that still calls it: n T1 troops.
CREATE OR REPLACE FUNCTION cf_heal_seconds(p_n bigint, p_level integer) RETURNS integer
LANGUAGE sql IMMUTABLE AS $$
  SELECT GREATEST(ceil(p_n * 0.3 * (100 - LEAST(GREATEST(p_level, 1) * 3, 60)) / 100.0), 10)::int
$$;

DO $patch$
DECLARE d text := pg_get_functiondef('public.start_heal(jsonb)'::regprocedure);
        a text := 'cf_heal_seconds(n, p.hospital_level)';
BEGIN
  IF position('cf_heal_base_secs' IN d) > 0 THEN RETURN; END IF;
  IF position(a IN d) = 0 THEN RAISE EXCEPTION '187: start_heal anchor not found'; END IF;
  EXECUTE replace(d, a, 'cf_heal_base_secs(p.wounded_stacks, pick, p.hospital_level)');
END $patch$;

REVOKE ALL ON FUNCTION cf_heal_tier_secs(int) FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION cf_heal_base_secs(jsonb, jsonb, int) FROM PUBLIC, anon, authenticated;
