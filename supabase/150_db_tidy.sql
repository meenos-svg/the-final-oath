-- Part 150: database tidy-up from the Supabase advisor.
--   1. Read rules (RLS) ask "who am I?" once per query instead of once per row: auth.uid() -> (select auth.uid()).
--      Same rows are visible as before; it only gets faster as tables grow.
--   2. plpgsql (and volatile SQL) functions get a fixed search_path (public, extensions), so a caller's settings can't
--      change which tables they touch. Small SQL helpers (immutable / stable) are left alone on purpose: a fixed
--      search_path stops Postgres from inlining them, which would slow down every query that uses them.

DO $$
DECLARE r record; q text;
BEGIN
  FOR r IN SELECT schemaname, tablename, policyname, qual FROM pg_policies
            WHERE schemaname = 'public' AND cmd = 'SELECT' AND with_check IS NULL
              AND qual ~ 'auth\.uid\(\)' AND qual !~* 'select auth\.' LOOP
    q := replace(r.qual, 'auth.uid()', '(select auth.uid())');
    EXECUTE format('ALTER POLICY %I ON %I.%I USING (%s)', r.policyname, r.schemaname, r.tablename, q);
  END LOOP;
END $$;

DO $$
DECLARE f record;
BEGIN
  FOR f IN SELECT p.oid::regprocedure AS sig FROM pg_proc p JOIN pg_language l ON l.oid = p.prolang
            WHERE p.pronamespace = 'public'::regnamespace AND p.prokind = 'f'
              AND (l.lanname = 'plpgsql' OR (l.lanname = 'sql' AND p.provolatile = 'v'))
              AND NOT EXISTS (SELECT 1 FROM unnest(coalesce(p.proconfig, '{}')) c WHERE c LIKE 'search_path=%') LOOP
    EXECUTE format('ALTER FUNCTION %s SET search_path = public, extensions', f.sig);
  END LOOP;
END $$;
