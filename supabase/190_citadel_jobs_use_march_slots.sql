-- 190: Alliance Citadel work uses march slots (GitHub #283).
--   Troops sent to work in the citadel are away from home like a march, so each running job now takes one
--   march slot: dispatch_march and citadel_start_job both count marches on the move + running citadel jobs.
--   players.citadel_jobs_running (kept by a trigger) lets the app show them in Dispatches.

ALTER TABLE players ADD COLUMN IF NOT EXISTS citadel_jobs_running int NOT NULL DEFAULT 0;

CREATE OR REPLACE FUNCTION cf_cit_jobs_count_trg() RETURNS trigger
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public, extensions AS $$
DECLARE pid uuid;
BEGIN
  FOREACH pid IN ARRAY ARRAY[CASE WHEN TG_OP <> 'INSERT' THEN OLD.player_id END, CASE WHEN TG_OP <> 'DELETE' THEN NEW.player_id END] LOOP
    CONTINUE WHEN pid IS NULL;
    UPDATE players SET citadel_jobs_running = (SELECT count(*) FROM citadel_jobs WHERE player_id = pid AND status = 'RUNNING')
     WHERE id = pid;
  END LOOP;
  RETURN NULL;
END $$;
DROP TRIGGER IF EXISTS citadel_jobs_count ON citadel_jobs;
CREATE TRIGGER citadel_jobs_count AFTER INSERT OR DELETE OR UPDATE OF status ON citadel_jobs
  FOR EACH ROW EXECUTE FUNCTION cf_cit_jobs_count_trg();
UPDATE players p SET citadel_jobs_running = (SELECT count(*) FROM citadel_jobs j WHERE j.player_id = p.id AND j.status = 'RUNNING')
 WHERE citadel_jobs_running <> (SELECT count(*) FROM citadel_jobs j WHERE j.player_id = p.id AND j.status = 'RUNNING');

-- Marches on the move plus running citadel jobs.
CREATE OR REPLACE FUNCTION cf_slots_busy(p_player uuid) RETURNS int
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public, extensions AS $$
  SELECT (SELECT count(*) FROM marches WHERE player_id = p_player AND status = 'MARCHING')::int
       + (SELECT count(*) FROM citadel_jobs WHERE player_id = p_player AND status = 'RUNNING')::int
$$;

DO $patch$
DECLARE d text := pg_get_functiondef('public.dispatch_march(text,text,text,bigint,bigint,bigint,bigint,boolean)'::regprocedure);
        a text := 'IF (SELECT count(*) FROM marches WHERE player_id = me.id AND status = ''MARCHING'') >= cf_march_slots_of(me) THEN';
BEGIN
  IF position('cf_slots_busy' IN d) > 0 THEN RETURN; END IF;
  IF position(a IN d) = 0 THEN RAISE EXCEPTION '190: dispatch_march anchor not found'; END IF;
  EXECUTE replace(d, a, 'IF cf_slots_busy(me.id) >= cf_march_slots_of(me) THEN   -- part 190: citadel jobs use a slot too');
END $patch$;

DO $patch$
DECLARE d text := pg_get_functiondef('public.citadel_start_job(text,integer,jsonb)'::regprocedure);
        a text := 'PERFORM cf_set_extra_troops(coalesce(p_troops, ''{}''::jsonb));';
BEGIN
  IF position('cf_slots_busy' IN d) > 0 THEN RETURN; END IF;
  IF position(a IN d) = 0 THEN RAISE EXCEPTION '190: citadel_start_job anchor not found'; END IF;
  EXECUTE replace(d, a, 'IF cf_slots_busy(me.id) >= cf_march_slots_of(me) THEN   -- part 190
    RAISE EXCEPTION ''All % march slots are busy (marches and citadel work). Wait for troops to return.'', cf_march_slots_of(me);
  END IF;
  ' || a);
END $patch$;

REVOKE ALL ON FUNCTION cf_cit_jobs_count_trg() FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION cf_slots_busy(uuid) FROM PUBLIC, anon, authenticated;
