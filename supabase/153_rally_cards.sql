-- Part 153: alliance war rallies, step 1: live rally cards in alliance chat, joiner slots, the leader's troop filter,
--   and the leader's "send home" control.
--   * rallies.troop_cap / max_joiners are fixed when the rally is sounded (cf_rally_cap, cf_rally_slots of the leader);
--     pooled_units is kept up to date as lords join or are sent home, so every card shows the same fill bar.
--   * Sounding a rally posts a RALLY card in alliance chat (alliance_messages.payload {kind:'RALLY', ref}); the app
--     draws it from the live rally, so it counts down, fills up and ends with the battle report.
--   * Joining checks the joiner slots and the leader's filter (allowed troop classes, lowest tier); a join that breaks
--     them is refused and nothing is taken.
--   * set_rally_filter / kick_rally_joiner: the leader's controls while the rally gathers.

ALTER TABLE rallies ADD COLUMN IF NOT EXISTS troop_cap bigint;
ALTER TABLE rallies ADD COLUMN IF NOT EXISTS max_joiners int;
ALTER TABLE rallies ADD COLUMN IF NOT EXISTS pooled_units bigint NOT NULL DEFAULT 0;
ALTER TABLE rallies ADD COLUMN IF NOT EXISTS allowed_classes text[];
ALTER TABLE rallies ADD COLUMN IF NOT EXISTS min_tier int;

-- Joiner slots (not counting the leader): 5, +1 for every 5 Alliance Hall levels, at most 10.
CREATE OR REPLACE FUNCTION cf_rally_slots(p players) RETURNS int
LANGUAGE sql STABLE SET search_path = public AS $$
  SELECT LEAST(5 + coalesce(p.alliance_hall_level, 1) / 5, 10)::int
$$;

CREATE OR REPLACE FUNCTION cf_rally_defaults() RETURNS trigger
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE lead players;
BEGIN
  SELECT * INTO lead FROM players WHERE id = NEW.leader_id;
  IF FOUND THEN
    NEW.troop_cap := coalesce(NEW.troop_cap, cf_rally_cap(lead));
    NEW.max_joiners := coalesce(NEW.max_joiners, cf_rally_slots(lead));
  END IF;
  RETURN NEW;
END $$;
DROP TRIGGER IF EXISTS cf_rally_defaults ON rallies;
CREATE TRIGGER cf_rally_defaults BEFORE INSERT ON rallies FOR EACH ROW EXECUTE FUNCTION cf_rally_defaults();

-- The RALLY card in alliance chat.
CREATE OR REPLACE FUNCTION cf_rally_card() RETURNS trigger
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE lead players;
BEGIN
  IF NEW.alliance_id IS NULL THEN RETURN NEW; END IF;
  SELECT * INTO lead FROM players WHERE id = NEW.leader_id;
  INSERT INTO alliance_messages (alliance_id, sender_id, sender_name, sender_role, body, message_type, payload)
  VALUES (NEW.alliance_id, NEW.leader_id, coalesce(lead.username, 'A lord'), coalesce(lead.alliance_role, 'MEMBER'),
          left('⚔ Rally on ' || coalesce(NEW.target_name, 'a target') || ': join before it marches!', 300), 'RALLY',
          jsonb_build_object('kind', 'RALLY', 'ref', NEW.id));
  RETURN NEW;
END $$;
DROP TRIGGER IF EXISTS cf_rally_card ON rallies;
CREATE TRIGGER cf_rally_card AFTER INSERT ON rallies FOR EACH ROW EXECUTE FUNCTION cf_rally_card();

-- Slots and the leader's filter, checked on every join (the leader's own march is exempt).
CREATE OR REPLACE FUNCTION cf_rally_join_rules() RETURNS trigger
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE r rallies; bad text; low int;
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
  RETURN NEW;
END $$;
DROP TRIGGER IF EXISTS cf_rally_join_rules ON rally_participants;
CREATE TRIGGER cf_rally_join_rules BEFORE INSERT ON rally_participants FOR EACH ROW EXECUTE FUNCTION cf_rally_join_rules();

-- The fill bar.
CREATE OR REPLACE FUNCTION cf_rally_pool() RETURNS trigger
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE rid uuid := coalesce(NEW.rally_id, OLD.rally_id);
BEGIN
  UPDATE rallies SET pooled_units = coalesce((SELECT sum(cf_unit_count(troops_json)) FROM rally_participants WHERE rally_id = rid), 0)
   WHERE id = rid;
  RETURN NULL;
END $$;
DROP TRIGGER IF EXISTS cf_rally_pool ON rally_participants;
CREATE TRIGGER cf_rally_pool AFTER INSERT OR UPDATE OF troops_json OR DELETE ON rally_participants FOR EACH ROW EXECUTE FUNCTION cf_rally_pool();

-- The leader limits which troops may join (null classes = any; min tier 1..4).
CREATE OR REPLACE FUNCTION set_rally_filter(p_rally uuid, p_classes text[] DEFAULT NULL, p_min_tier int DEFAULT NULL) RETURNS void
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE r rallies;
BEGIN
  SELECT * INTO r FROM rallies WHERE id = p_rally FOR UPDATE;
  IF NOT FOUND OR r.leader_id <> auth.uid() THEN RAISE EXCEPTION 'Only the rally leader can set that.'; END IF;
  IF r.status <> 'GATHERING' THEN RAISE EXCEPTION 'That rally has already marched.'; END IF;
  IF p_classes IS NOT NULL AND (cardinality(p_classes) = 0
      OR EXISTS (SELECT 1 FROM unnest(p_classes) c WHERE c NOT IN ('infantry', 'cavalry', 'archers', 'mages', 'siege', 'pikemen'))) THEN
    RAISE EXCEPTION 'Pick at least one troop class.';
  END IF;
  UPDATE rallies SET allowed_classes = p_classes, min_tier = CASE WHEN p_min_tier BETWEEN 2 AND 4 THEN p_min_tier END WHERE id = r.id;
END $$;
REVOKE ALL ON FUNCTION set_rally_filter(uuid, text[], int) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION set_rally_filter(uuid, text[], int) TO authenticated;

-- The leader sends a joiner home before the rally marches: troops and stamina go back.
CREATE OR REPLACE FUNCTION kick_rally_joiner(p_rally uuid, p_player uuid) RETURNS text
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE r rallies; p rally_participants; who text;
BEGIN
  SELECT * INTO r FROM rallies WHERE id = p_rally FOR UPDATE;
  IF NOT FOUND OR r.leader_id <> auth.uid() THEN RAISE EXCEPTION 'Only the rally leader can send lords home.'; END IF;
  IF r.status <> 'GATHERING' THEN RAISE EXCEPTION 'That rally has already marched.'; END IF;
  IF p_player = r.leader_id THEN RAISE EXCEPTION 'Cancel the rally to bring your own troops home.'; END IF;
  SELECT * INTO p FROM rally_participants WHERE rally_id = r.id AND player_id = p_player FOR UPDATE;
  IF NOT FOUND THEN RAISE EXCEPTION 'That lord is not in this rally.'; END IF;
  PERFORM cf_return_troops(p.player_id, p.troops_json);
  PERFORM cf_refund_stamina(p.player_id, p.stamina_paid);
  DELETE FROM rally_participants WHERE rally_id = r.id AND player_id = p_player;
  UPDATE rallies SET total_power = GREATEST(total_power - p.power, 0) WHERE id = r.id;
  SELECT username INTO who FROM players WHERE id = p_player;
  PERFORM cf_system_message(r.alliance_id, left(format('%s''s troops were sent home from the rally against %s.', who, r.target_name), 300));
  RETURN coalesce(who, 'That lord') || ' was sent home.';
END $$;
REVOKE ALL ON FUNCTION kick_rally_joiner(uuid, uuid) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION kick_rally_joiner(uuid, uuid) TO authenticated;

-- Rallies already gathering get their numbers too.
UPDATE rallies r SET troop_cap = coalesce(r.troop_cap, cf_rally_cap(l)), max_joiners = coalesce(r.max_joiners, cf_rally_slots(l)),
       pooled_units = coalesce((SELECT sum(cf_unit_count(troops_json)) FROM rally_participants WHERE rally_id = r.id), 0)
  FROM players l WHERE l.id = r.leader_id AND r.status IN ('GATHERING', 'MARCHING');
