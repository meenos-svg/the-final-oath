-- Part 158: armies turn back when their target castle moves.
-- A castle that teleports, or is driven to the Outer Borderlands when its wall burns down, used to keep
-- every army marching at it walking to the empty old spot, and the fight then happened wherever the castle
-- had gone. Now those armies turn back at once (like a recall: troops home), and a real lord gets a letter.
-- Allied reinforcements still follow the castle; rallies are not touched here.

CREATE INDEX IF NOT EXISTS marches_marching_target_idx ON marches (target_id) WHERE status = 'MARCHING';

CREATE OR REPLACE FUNCTION cf_target_moved() RETURNS trigger
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE m marches; a players;
BEGIN
  FOR m IN SELECT * FROM marches
            WHERE target_type = 'KINGDOM' AND target_id = NEW.id::text AND status = 'MARCHING'
              AND march_type NOT IN ('RALLY', 'REINFORCE')
            FOR UPDATE SKIP LOCKED LOOP
    -- never wait on a busy attacker (no deadlocks): such a march simply resolves as before
    SELECT * INTO a FROM players WHERE id = m.player_id FOR UPDATE SKIP LOCKED;
    CONTINUE WHEN NOT FOUND;
    UPDATE marches SET status = 'RECALLED', returns_at = now() WHERE id = m.id;
    PERFORM cf_march_home(m, m.troops_json);
    IF NOT a.is_bot THEN
      PERFORM cf_system_mail(a.id, 'Target moved',
        format('Your army turned back: %s''s castle is no longer at X:%s Y:%s. Your troops are home.',
               NEW.username, m.target_x / 14, m.target_y / 14));
    END IF;
  END LOOP;
  RETURN NULL;
END $$;
REVOKE ALL ON FUNCTION cf_target_moved() FROM PUBLIC, anon, authenticated;

DROP TRIGGER IF EXISTS trg_target_moved ON players;
CREATE TRIGGER trg_target_moved AFTER UPDATE OF pos_x, pos_y ON players
  FOR EACH ROW WHEN (OLD.pos_x IS DISTINCT FROM NEW.pos_x OR OLD.pos_y IS DISTINCT FROM NEW.pos_y)
  EXECUTE FUNCTION cf_target_moved();
