-- Part 149: signed-out callers (the anon key) can only use the Discord bot lookups (part 127). Every other
--   SECURITY DEFINER function in public loses EXECUTE for anon and PUBLIC; signed-in players keep it.

DO $$
DECLARE f record;
BEGIN
  FOR f IN SELECT p.oid::regprocedure AS sig FROM pg_proc p
            WHERE p.pronamespace = 'public'::regnamespace AND p.prosecdef
              AND p.proname NOT IN ('bot_player', 'bot_alliance', 'bot_leaderboard')
              AND has_function_privilege('anon', p.oid, 'EXECUTE') LOOP
    EXECUTE format('GRANT EXECUTE ON FUNCTION %s TO authenticated, service_role', f.sig);
    EXECUTE format('REVOKE EXECUTE ON FUNCTION %s FROM PUBLIC, anon', f.sig);
  END LOOP;
END $$;
