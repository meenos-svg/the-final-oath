-- Part 159: the 5-minute resource top-up never waits on a castle that's busy (found by the 600-bot war).
-- cf_accrue_active walked every active lord in one batch and waited on each castle row; a battle locking
-- two castles at the same moment could deadlock with it. Now a castle busy in a battle (or any other
-- action) is skipped and topped up on the next run (or by that action itself, which accrues first anyway).
-- Lords are taken in id order, the same order battles lock castles in.

CREATE OR REPLACE FUNCTION cf_accrue_active() RETURNS integer
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE r record; n int := 0;
BEGIN
  FOR r IN SELECT id FROM players
            WHERE NOT is_bot AND (last_seen_at > now() - interval '4 hours' OR last_harvest_at < now() - interval '1 hour')
            ORDER BY id LOOP
    PERFORM 1 FROM players WHERE id = r.id FOR UPDATE SKIP LOCKED;   -- busy: next time
    CONTINUE WHEN NOT FOUND;
    PERFORM cf_accrue_player(r.id); n := n + 1;
  END LOOP;
  RETURN n;
END $$;
