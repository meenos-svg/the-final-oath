-- Part 154: war rallies, the spec's way.
--   * Joiners march to the leader's castle: each join gets an arrival time (cf_travel_seconds from the joiner's castle
--     to the leader's, with Warhorn Assembly). rally_join_eta tells the app before it sends.
--   * Stragglers: when the rally marches out, anyone still on the road to the leader is turned around (troops and
--     stamina back) and told so in alliance chat; the rally's power is recounted from those who made it.
--   * The whole rally fights with the leader's attack bonuses (joiners keep their own troop tiers).
--   * Muster timers: 5, 10, 30 or 60 minutes. The old "WAR RALLY!" text line is gone (the live card replaces it).

ALTER TABLE rally_participants ADD COLUMN IF NOT EXISTS arrives_at timestamptz;

-- Seconds for a lord's march from their castle to the rally leader's.
CREATE OR REPLACE FUNCTION cf_rally_travel(me players, lead players) RETURNS int
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public AS $$
  SELECT GREATEST(ceil(cf_travel_seconds(me.pos_x, me.pos_y, lead.pos_x, lead.pos_y, me.alliance_id)
                       / (1 + cf_atech(me.id, 'reinforce_march_speed_pct') / 100.0))::int, 3)
$$;
REVOKE ALL ON FUNCTION cf_rally_travel(players, players) FROM PUBLIC, anon, authenticated;

-- Joins: slots, the leader's filter (part 153), and now the arrival time at the leader's castle.
CREATE OR REPLACE FUNCTION cf_rally_join_rules() RETURNS trigger
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE r rallies; bad text; low int; me players; lead players;
BEGIN
  SELECT * INTO r FROM rallies WHERE id = NEW.rally_id;
  IF NOT FOUND OR NEW.player_id = r.leader_id THEN RETURN NEW; END IF;
  IF r.max_joiners IS NOT NULL
     AND (SELECT count(*) FROM rally_participants WHERE rally_id = r.id AND player_id <> r.leader_id) >= r.max_joiners THEN
    RAISE EXCEPTION 'This rally is full (% joiners).', r.max_joiners;
  END IF;
  IF r.allowed_classes IS NOT NULL THEN
    SELECT string_agg(c.key, ', ') INTO bad
      FROM jsonb_each(coalesce(NEW.troops_json -> '_t', '{}'::jsonb)) c
     WHERE c.key <> ALL (r.allowed_classes)
       AND EXISTS (SELECT 1 FROM jsonb_each_text(c.value) t WHERE t.value::bigint > 0);
    IF bad IS NOT NULL THEN
      RAISE EXCEPTION 'The leader only takes %. Leave out: %.', array_to_string(r.allowed_classes, ', '), bad;
    END IF;
  END IF;
  IF r.min_tier IS NOT NULL AND r.min_tier > 1 THEN
    SELECT min(t.key::int) INTO low
      FROM jsonb_each(coalesce(NEW.troops_json -> '_t', '{}'::jsonb)) c, jsonb_each_text(c.value) t
     WHERE t.value::bigint > 0;
    IF low IS NOT NULL AND low < r.min_tier THEN
      RAISE EXCEPTION 'The leader only takes tier % troops or better.', r.min_tier;
    END IF;
  END IF;
  SELECT * INTO me FROM players WHERE id = NEW.player_id;
  SELECT * INTO lead FROM players WHERE id = r.leader_id;
  IF me.id IS NOT NULL AND lead.id IS NOT NULL THEN
    NEW.arrives_at := now() + make_interval(secs => cf_rally_travel(me, lead));
  END IF;
  RETURN NEW;
END $$;

-- Before joining: how long the march to the leader takes, and how long the muster has left.
CREATE OR REPLACE FUNCTION rally_join_eta(p_rally uuid) RETURNS jsonb
LANGUAGE plpgsql STABLE SECURITY DEFINER SET search_path = public AS $$
DECLARE r rallies; me players; lead players;
BEGIN
  SELECT * INTO me FROM players WHERE id = auth.uid();
  SELECT * INTO r FROM rallies WHERE id = p_rally;
  IF NOT FOUND OR r.alliance_id IS DISTINCT FROM me.alliance_id THEN RAISE EXCEPTION 'That rally is not in your alliance.'; END IF;
  SELECT * INTO lead FROM players WHERE id = r.leader_id;
  RETURN jsonb_build_object('eta_secs', cf_rally_travel(me, lead),
    'left_secs', GREATEST(extract(epoch FROM r.launch_at - now()), 0)::int,
    'room', GREATEST(coalesce(r.troop_cap, 0) - r.pooled_units, 0),
    'march_cap', cf_march_cap(me),
    'shield', me.shield_until IS NOT NULL AND me.shield_until > now());
END $$;
REVOKE ALL ON FUNCTION rally_join_eta(uuid) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION rally_join_eta(uuid) TO authenticated;

-- Stragglers go home when the rally marches out.
CREATE OR REPLACE FUNCTION cf_rally_stragglers() RETURNS trigger
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE p rally_participants; names text[] := '{}';
BEGIN
  FOR p IN SELECT * FROM rally_participants
            WHERE rally_id = NEW.id AND player_id <> NEW.leader_id AND arrives_at IS NOT NULL AND arrives_at > now() FOR UPDATE LOOP
    PERFORM cf_return_troops(p.player_id, p.troops_json);
    PERFORM cf_refund_stamina(p.player_id, p.stamina_paid);
    DELETE FROM rally_participants WHERE rally_id = NEW.id AND player_id = p.player_id;
    names := names || coalesce((SELECT username FROM players WHERE id = p.player_id), '?');
  END LOOP;
  IF cardinality(names) > 0 THEN
    UPDATE rallies SET total_power = coalesce((SELECT sum(power) FROM rally_participants WHERE rally_id = NEW.id), 0) WHERE id = NEW.id;
    PERFORM cf_system_message(NEW.alliance_id, left(format('%s didn''t reach %s''s castle in time and turned back home.',
      array_to_string(names, ', '), coalesce((SELECT username FROM players WHERE id = NEW.leader_id), 'the leader')), 300));
  END IF;
  RETURN NULL;
END $$;
DROP TRIGGER IF EXISTS cf_rally_stragglers ON rallies;
CREATE TRIGGER cf_rally_stragglers AFTER UPDATE OF status ON rallies
  FOR EACH ROW WHEN (OLD.status = 'GATHERING' AND NEW.status = 'MARCHING') EXECUTE FUNCTION cf_rally_stragglers();

-- The rally fights with the leader's attack bonuses.
DO $$
DECLARE src text; old text := 'v_new := round(v_old * cf_attack_bonus(auth.uid(), v_tt)';
BEGIN
  src := pg_get_functiondef('join_rally(uuid,jsonb)'::regprocedure);
  IF position('part 154' IN src) = 0 THEN
    IF position(old IN src) = 0 THEN RAISE EXCEPTION 'part 154: attack bonus line not found in join_rally'; END IF;
    src := replace(src, old, '-- part 154: the leader''s bonuses
  v_new := round(v_old * cf_attack_bonus(coalesce(lead.id, auth.uid()), v_tt)');
    EXECUTE src;
  END IF;
END $$;

-- Muster timers and no duplicate rally text.
DO $$
DECLARE src text; n text;
BEGIN
  src := pg_get_functiondef('launch_rally(text,text,bigint,bigint,bigint,bigint,integer)'::regprocedure);
  IF position('part 154' IN src) = 0 THEN
    n := regexp_replace(src, 'v_wait := CASE WHEN p_target_type = ''BOSS''.*?END;',
      'v_wait := CASE WHEN coalesce(p_wait_seconds, 300) <= 450 THEN 300 WHEN p_wait_seconds <= 1200 THEN 600 WHEN p_wait_seconds <= 2700 THEN 1800 ELSE 3600 END;   -- part 154: 5, 10, 30 or 60 minutes', 's');
    IF n = src THEN RAISE EXCEPTION 'part 154: muster timer not found in launch_rally'; END IF;
    src := n;
    n := regexp_replace(src, 'PERFORM cf_system_message\(me\.alliance_id,\s*left\(format\(''WAR RALLY!.*?''RALLY''\);', '-- part 154: the live rally card replaces the text line', 's');
    IF n = src THEN RAISE EXCEPTION 'part 154: rally text line not found in launch_rally'; END IF;
    EXECUTE n;
  END IF;
END $$;
