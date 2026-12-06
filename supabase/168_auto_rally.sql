-- Part 168: auto-join rallies. A lord can choose to answer every rally their alliance sounds,
-- with a share of the troops they have at home. Set in Settings (and on the alliance War page).
--   auto_rally          on / off (off by default)
--   auto_rally_pct      10–100: share of each troop type at home that goes (default 25)
--   auto_rally_shield   false = skip castle rallies while my shield is up (joining one drops the shield)
-- The usual rules still apply (march size, rally room and slots, boss stamina); a rally they can't join is skipped.
-- Joins happen when the rally is sounded (at the end of the leader's launch), biggest lords first.

ALTER TABLE players ADD COLUMN IF NOT EXISTS auto_rally boolean NOT NULL DEFAULT false;
ALTER TABLE players ADD COLUMN IF NOT EXISTS auto_rally_pct int NOT NULL DEFAULT 25;
ALTER TABLE players ADD COLUMN IF NOT EXISTS auto_rally_shield boolean NOT NULL DEFAULT false;
DO $$ BEGIN
  ALTER TABLE players ADD CONSTRAINT players_auto_rally_pct_ck CHECK (auto_rally_pct BETWEEN 10 AND 100);
EXCEPTION WHEN duplicate_object THEN NULL; END $$;

CREATE OR REPLACE FUNCTION set_auto_rally(p_on boolean, p_pct int, p_shield boolean) RETURNS jsonb
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE me players := cf_me_for_update();
BEGIN
  UPDATE players SET auto_rally = coalesce(p_on, false),
                     auto_rally_pct = LEAST(GREATEST(coalesce(p_pct, 25), 10), 100),
                     auto_rally_shield = coalesce(p_shield, false)
   WHERE id = me.id;
  RETURN (SELECT jsonb_build_object('on', auto_rally, 'pct', auto_rally_pct, 'shield', auto_rally_shield) FROM players WHERE id = me.id);
END $$;

CREATE OR REPLACE FUNCTION my_auto_rally() RETURNS jsonb
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public AS $$
  SELECT jsonb_build_object('on', auto_rally, 'pct', auto_rally_pct, 'shield', auto_rally_shield) FROM players WHERE id = auth.uid()
$$;

-- Sends each auto-rally lord of the alliance into a newly sounded rally.
CREATE OR REPLACE FUNCTION cf_auto_rally_join(p_rally uuid) RETURNS int
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE r rallies; lead players; p players; room bigint; cap bigint; f numeric; inf bigint; cav bigint; arc bigint; sie bigint; n int := 0;
BEGIN
  SELECT * INTO r FROM rallies WHERE id = p_rally;
  IF NOT FOUND OR r.alliance_id IS NULL OR r.status <> 'GATHERING' OR r.launch_at <= now() + interval '10 seconds' THEN RETURN 0; END IF;
  SELECT * INTO lead FROM players WHERE id = r.leader_id;
  FOR p IN SELECT * FROM players
            WHERE alliance_id = r.alliance_id AND auto_rally AND NOT is_bot AND id <> r.leader_id
              AND home_realm_id = r.realm_id
              AND NOT (r.target_type = 'KINGDOM' AND r.target_id = id::text)
              AND (auto_rally_shield OR r.target_type <> 'KINGDOM' OR shield_until IS NULL OR shield_until <= now())
            ORDER BY power DESC LOOP
    IF (SELECT count(*) FROM rally_participants WHERE rally_id = r.id AND player_id <> r.leader_id) >= coalesce(r.max_joiners, 99) THEN EXIT; END IF;
    room := coalesce(r.troop_cap, cf_rally_cap(lead))
          - (SELECT coalesce(sum(cf_unit_count(troops_json)), 0) FROM rally_participants WHERE rally_id = r.id);
    IF room <= 0 THEN EXIT; END IF;
    inf := floor(p.infantry * p.auto_rally_pct / 100.0); cav := floor(p.cavalry * p.auto_rally_pct / 100.0);
    arc := floor(p.archers * p.auto_rally_pct / 100.0); sie := floor(p.siege * p.auto_rally_pct / 100.0);
    cap := LEAST(room, cf_march_cap(p));
    IF inf + cav + arc + sie > cap THEN
      f := cap::numeric / (inf + cav + arc + sie);
      inf := floor(inf * f); cav := floor(cav * f); arc := floor(arc * f); sie := floor(sie * f);
    END IF;
    CONTINUE WHEN inf + cav + arc + sie < 1;
    IF cf_bot_as(p.id, 'SELECT join_rally($1[1]::uuid, $1[2]::bigint, $1[3]::bigint, $1[4]::bigint, $1[5]::bigint)',
                 r.id::text, inf::text, cav::text, arc::text, sie::text) THEN
      n := n + 1;
      PERFORM cf_system_mail(p.id, '⚔ You answered a rally',
        format('Your banners joined %s''s rally on %s with %s troops (auto-join, %s%% of your army at home). Change this in Settings.',
               lead.username, coalesce(r.target_name, 'the enemy'), to_char(inf + cav + arc + sie, 'FM999,999,999'), p.auto_rally_pct));
    END IF;
  END LOOP;
  RETURN n;
END $$;

-- Runs when the leader's launch commits, so the leader's own troops are already counted.
CREATE OR REPLACE FUNCTION cf_auto_rally_trg() RETURNS trigger
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
BEGIN
  BEGIN
    PERFORM cf_auto_rally_join(NEW.id);
  EXCEPTION WHEN OTHERS THEN RAISE NOTICE 'auto-rally for % failed: %', NEW.id, SQLERRM;
  END;
  RETURN NULL;
END $$;
DROP TRIGGER IF EXISTS cf_auto_rally ON rallies;
CREATE CONSTRAINT TRIGGER cf_auto_rally AFTER INSERT ON rallies
  DEFERRABLE INITIALLY DEFERRED FOR EACH ROW EXECUTE FUNCTION cf_auto_rally_trg();

REVOKE ALL ON FUNCTION cf_auto_rally_join(uuid), cf_auto_rally_trg() FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION set_auto_rally(boolean, int, boolean), my_auto_rally() FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION set_auto_rally(boolean, int, boolean), my_auto_rally() TO authenticated;
