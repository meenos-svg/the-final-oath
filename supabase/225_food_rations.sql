-- 225: Food Rations: -25% and -50% army Food upkeep, for 1, 3 or 7 days.
--   Six Gem Shop items (the 1-day ones also for Honor Coins), stockable in the bag like every boost:
--     RATION_25_1D 600  (30,000 Honor)   RATION_25_3D 1,500   RATION_25_7D 3,000
--     RATION_50_1D 1,200 (60,000 Honor)  RATION_50_3D 3,000   RATION_50_7D 6,000
--   Each strength has its own timer (using another adds its time); only the strongest running ration counts
--   (50 > 25 > the old 10% Ration Seal). Rations now sit ON TOP of the 50% cap on permanent upkeep cuts
--   (Farms, Stewards, VIP, turf, alliance tech); the total cut is capped at 90%.

ALTER TABLE players ADD COLUMN IF NOT EXISTS ration25_until timestamptz;
ALTER TABLE players ADD COLUMN IF NOT EXISTS ration50_until timestamptz;

CREATE OR REPLACE FUNCTION cf_ration_pct(p players) RETURNS int
LANGUAGE sql STABLE AS $$
  SELECT CASE WHEN p.ration50_until > now() THEN 50 WHEN p.ration25_until > now() THEN 25
              WHEN p.ration_until > now() THEN 10 ELSE 0 END
$$;

CREATE OR REPLACE FUNCTION cf_upkeep_cut(p players) RETURNS numeric
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public AS $$
  SELECT LEAST(90, LEAST(50, 2 * cf_plots_at(p, 'FARM', 25)   -- 2% per Lv 25 Farm (part 75)
         + LEAST(GREATEST(coalesce((p.talents ->> 'STEWARDS')::int, 0), 0), 30) * 0.5
         + (ARRAY[0, 0, 0, 0, 0, 2, 3, 4, 5, 6, 8, 10])[LEAST(GREATEST(cf_vip_level(p.vip_points), 1), 12)] * (cf_vip_level(p.vip_points) >= 1)::int
         + CASE WHEN cf_in_own_turf(p) THEN 7 ELSE 0 END + cf_atech(p.id, 'upkeep_reduction_pct'))
         + cf_ration_pct(p))::numeric   -- part 225: rations on top of the 50% cap, 90% at most
$$;

-- Stats & Bonuses: the "boost" source is the running ration's strength.
DO $patch$
DECLARE d text := pg_get_functiondef('public.my_bonus_stats()'::regprocedure);
        a text := '''boost'', CASE WHEN p.ration_until > now() THEN 10 ELSE 0 END,';
BEGIN
  IF position('cf_ration_pct' IN d) > 0 THEN RETURN; END IF;
  IF position(a IN d) = 0 THEN RAISE EXCEPTION '225: my_bonus_stats ration anchor not found'; END IF;
  EXECUTE replace(d, a, '''boost'', cf_ration_pct(p),');
END $patch$;

-- Prices.
DO $patch$
DECLARE d text := pg_get_functiondef('public.cf_gem_price(text)'::regprocedure);
        a text := 'WHEN ''TRAIN_BOOST_7D'' THEN 3000';
BEGIN
  IF position('RATION_25_1D' IN d) > 0 THEN RETURN; END IF;
  IF position(a IN d) = 0 THEN RAISE EXCEPTION '225: cf_gem_price anchor not found'; END IF;
  EXECUTE replace(d, a, a || ' WHEN ''RATION_25_1D'' THEN 600 WHEN ''RATION_25_3D'' THEN 1500 WHEN ''RATION_25_7D'' THEN 3000'
                            || ' WHEN ''RATION_50_1D'' THEN 1200 WHEN ''RATION_50_3D'' THEN 3000 WHEN ''RATION_50_7D'' THEN 6000');
END $patch$;

DO $patch$
DECLARE d text := pg_get_functiondef('public.cf_honor_price(text)'::regprocedure);
        a text := 'WHEN ''TRAIN_BOOST_1D'' THEN 30000';
BEGIN
  IF position('RATION_25_1D' IN d) > 0 THEN RETURN; END IF;
  IF position(a IN d) = 0 THEN RAISE EXCEPTION '225: cf_honor_price anchor not found'; END IF;
  EXECUTE replace(d, a, a || ' WHEN ''RATION_25_1D'' THEN 30000 WHEN ''RATION_50_1D'' THEN 60000');
END $patch$;

-- Using one (bought, or from the bag): add its time to that strength's timer.
DO $patch$
DECLARE d text := pg_get_functiondef('public.gem_shop_buy(text,jsonb,text)'::regprocedure);
        a text := 'WHEN it = ''RATION_SEAL'' THEN';
BEGIN
  IF position('ration25_until' IN d) > 0 THEN RETURN; END IF;
  IF position(a IN d) = 0 THEN RAISE EXCEPTION '225: gem_shop_buy RATION_SEAL branch not found'; END IF;
  EXECUTE replace(d, a,
    'WHEN it ~ ''^RATION_(25|50)_(1|3|7)D$'' THEN   -- part 225: Food Rations' || chr(10)
    || '      IF split_part(it, ''_'', 2) = ''50'' THEN' || chr(10)
    || '        UPDATE players SET ration50_until = GREATEST(coalesce(ration50_until, now()), now()) + make_interval(days => left(split_part(it, ''_'', 3), 1)::int) WHERE id = me.id;' || chr(10)
    || '      ELSE' || chr(10)
    || '        UPDATE players SET ration25_until = GREATEST(coalesce(ration25_until, now()), now()) + make_interval(days => left(split_part(it, ''_'', 3), 1)::int) WHERE id = me.id;' || chr(10)
    || '      END IF;' || chr(10)
    || '    ' || a);
END $patch$;

REVOKE ALL ON FUNCTION cf_ration_pct(players) FROM PUBLIC, anon, authenticated;
