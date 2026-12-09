-- 226: Army upkeep no longer eats the Food your Storehouse protects.
--   Upkeep still drains loose Food, but it stops at the Storehouse's safe amount (cf_vault_safe(p, 'food'):
--   Storehouse level, vault research and the Fortified Vaults skill) instead of at 0.
--   If you already hold less than that, upkeep takes nothing more; production still adds Food as normal.
--   Troops still never starve or desert (part 64).

DO $patch$
DECLARE d text := pg_get_functiondef('public.cf_accrue_player(uuid)'::regprocedure);
        a text := 'LEAST(food + GREATEST(f, 0), 999999999) - eat, 0)';
BEGIN
  IF position('cf_vault_safe(p, ''food'')' IN d) > 0 THEN RETURN; END IF;
  IF position(a IN d) = 0 THEN RAISE EXCEPTION '226: cf_accrue_player food anchor not found'; END IF;
  EXECUTE replace(d, a,
    'LEAST(food + GREATEST(f, 0), 999999999) - eat, '
    || 'LEAST(LEAST(food + GREATEST(f, 0), 999999999), cf_vault_safe(p, ''food'')), 0)');   -- part 226: storehouse Food is safe from upkeep
END $patch$;
