-- Part 162: bots step 3 — personalities, moods, complaints, and alliance hopping (human and bot alliances).
--
-- Every bot has loyalty, ambition and temper (1–10) and a mood (0–100, starts 60, drifts back to 60).
-- Each turn its mood moves with what any member would notice:
--   − raided in the last 2 h with no allied troops in its castle (temper), lost its own attack (temper / 2),
--     alliance under 4 members (ambition / 3), alliance leader unseen for 2+ days (3)
--   + allied troops stationed with it (3), its alliance won battles in the last 2 h (2), a strong alliance (ambition / 5)
-- Low mood → a grumble in alliance chat (at most one per 6 h). Very low mood → it leaves (more likely the less loyal it
-- is; scaled by the drama setting) and looks for a new home: joins an open alliance, joins a bot alliance with room, or
-- applies to a closed human alliance — only human alliances that accept AI lords (alliances.accept_bots), and bots never
-- outnumber the humans there (3 allowed at least). Closed alliances: the human R4/R5 decide.
-- It won't go back to an alliance it left in the last 3 days. Unanswered applications lapse after 24 h.
-- Admin: game_config bot_social (0/1), bot_drama (1 calm · 2 normal · 3 dramatic), bot_chat (0/1).

ALTER TABLE players ADD COLUMN IF NOT EXISTS bot_loyalty smallint;
ALTER TABLE players ADD COLUMN IF NOT EXISTS bot_ambition smallint;
ALTER TABLE players ADD COLUMN IF NOT EXISTS bot_temper smallint;
ALTER TABLE players ADD COLUMN IF NOT EXISTS bot_mood smallint;
ALTER TABLE players ADD COLUMN IF NOT EXISTS bot_said_at timestamptz;
ALTER TABLE players ADD COLUMN IF NOT EXISTS bot_left_alliance uuid;
ALTER TABLE players ADD COLUMN IF NOT EXISTS bot_left_at timestamptz;
ALTER TABLE alliances ADD COLUMN IF NOT EXISTS accept_bots boolean NOT NULL DEFAULT true;

UPDATE players SET bot_loyalty = 1 + floor(random() * 10)::int, bot_ambition = 1 + floor(random() * 10)::int,
                   bot_temper = 1 + floor(random() * 10)::int, bot_mood = 60
 WHERE is_bot AND bot_loyalty IS NULL;

INSERT INTO game_config (key, value) VALUES ('bot_social', 1), ('bot_drama', 2), ('bot_chat', 1) ON CONFLICT (key) DO NOTHING;

-- new bots get a personality (and a time zone, part 161)
CREATE OR REPLACE FUNCTION cf_bot_tz_default() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
  IF NEW.is_bot THEN
    IF NEW.bot_tz IS NULL THEN NEW.bot_tz := -11 + floor(random() * 24)::int; END IF;
    IF NEW.bot_loyalty IS NULL THEN NEW.bot_loyalty := 1 + floor(random() * 10)::int; END IF;
    IF NEW.bot_ambition IS NULL THEN NEW.bot_ambition := 1 + floor(random() * 10)::int; END IF;
    IF NEW.bot_temper IS NULL THEN NEW.bot_temper := 1 + floor(random() * 10)::int; END IF;
    IF NEW.bot_mood IS NULL THEN NEW.bot_mood := 60; END IF;
  END IF;
  RETURN NEW;
END $$;

CREATE OR REPLACE FUNCTION admin_set_config(p_key text, p_value numeric) RETURNS text
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE me players := cf_admin_me(); lo numeric; hi numeric;
BEGIN
  CASE p_key
    WHEN 'migration_gem_cost'       THEN lo := 0; hi := 1000000;
    WHEN 'migration_min_castle'     THEN lo := 1; hi := 30;
    WHEN 'migration_cooldown_hours' THEN lo := 0; hi := 2160;
    WHEN 'bot_strength'             THEN lo := 1; hi := 5;
    WHEN 'bot_social'               THEN lo := 0; hi := 1;
    WHEN 'bot_drama'                THEN lo := 1; hi := 3;
    WHEN 'bot_chat'                 THEN lo := 0; hi := 1;
    ELSE RAISE EXCEPTION 'Unknown setting.';
  END CASE;
  IF p_value IS NULL OR p_value < lo OR p_value > hi THEN RAISE EXCEPTION 'Pick a value from % to %.', lo, hi; END IF;
  INSERT INTO game_config (key, value, updated_at) VALUES (p_key, round(p_value), now())
    ON CONFLICT (key) DO UPDATE SET value = excluded.value, updated_at = now();
  PERFORM cf_admin_log(me.id, 'CONFIG', NULL, jsonb_build_object('key', p_key, 'value', round(p_value),
    'label', p_key || ' = ' || round(p_value)));
  RETURN p_key || ' set to ' || round(p_value) || '.';
END $$;

-- an alliance's R4/R5 can turn bot applications off
CREATE OR REPLACE FUNCTION set_alliance_accept_bots(p_on boolean) RETURNS boolean
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE p players := cf_me_for_update();
BEGIN
  IF p.alliance_id IS NULL OR p.alliance_role NOT IN ('LEADER', 'OFFICER') THEN RAISE EXCEPTION 'Only R4/R5 can change that.'; END IF;
  UPDATE alliances SET accept_bots = coalesce(p_on, true) WHERE id = p.alliance_id;
  PERFORM cf_system_message(p.alliance_id, CASE WHEN p_on THEN 'AI lords may now ask to join.' ELSE 'AI lords can no longer ask to join.' END);
  RETURN coalesce(p_on, true);
END $$;
REVOKE ALL ON FUNCTION set_alliance_accept_bots(boolean) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION set_alliance_accept_bots(boolean) TO authenticated;

/** A bot says something in its alliance chat (if chat is on and it hasn't spoken in 6 h). */
CREATE OR REPLACE FUNCTION cf_bot_say(b players, p_lines text[]) RETURNS void
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
BEGIN
  IF b.alliance_id IS NULL OR cf_cfg('bot_chat', 1) < 1 OR b.bot_said_at > now() - interval '6 hours' THEN RETURN; END IF;
  INSERT INTO alliance_messages (alliance_id, sender_id, sender_name, sender_role, body, message_type)
  VALUES (b.alliance_id, b.id, b.username, b.alliance_role, p_lines[1 + floor(random() * array_length(p_lines, 1))::int], 'CHAT');
  UPDATE players SET bot_said_at = now() WHERE id = b.id;
END $$;

/** The bot leaves its alliance (handing over leadership first if others remain). */
CREATE OR REPLACE FUNCTION cf_bot_leave(b players) RETURNS void
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE heir uuid; n int; a alliances;
BEGIN
  IF b.alliance_id IS NULL THEN RETURN; END IF;
  SELECT * INTO a FROM alliances WHERE id = b.alliance_id FOR UPDATE;
  SELECT count(*) INTO n FROM players WHERE alliance_id = a.id AND id <> b.id;
  IF b.alliance_role = 'LEADER' THEN
    IF n = 0 THEN
      UPDATE players SET alliance_id = NULL, alliance_role = 'NONE' WHERE id = b.id;
      DELETE FROM alliances WHERE id = a.id;
    ELSE
      SELECT id INTO heir FROM players WHERE alliance_id = a.id AND id <> b.id
       ORDER BY (alliance_role = 'OFFICER') DESC, power DESC LIMIT 1;
      UPDATE players SET alliance_role = 'LEADER' WHERE id = heir;
      UPDATE alliances SET leader_id = heir WHERE id = a.id;
      UPDATE players SET alliance_id = NULL, alliance_role = 'NONE' WHERE id = b.id;
      PERFORM cf_system_message(a.id, b.username || ' has left the alliance. ' || (SELECT username FROM players WHERE id = heir) || ' now leads.');
    END IF;
  ELSE
    UPDATE players SET alliance_id = NULL, alliance_role = 'NONE' WHERE id = b.id;
    PERFORM cf_system_message(a.id, b.username || ' has left the alliance.');
  END IF;
  UPDATE players SET bot_left_alliance = a.id, bot_left_at = now(), bot_mood = 55 WHERE id = b.id;
END $$;

/** An alliance-free bot finds a home: an open alliance, a bot alliance with room, or applies to a human one. */
CREATE OR REPLACE FUNCTION cf_bot_find_home(b players) RETURNS text
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE a record; v_sub text; v_claims text; res text := 'searching';
BEGIN
  DELETE FROM alliance_applications WHERE player_id = b.id AND status = 'PENDING' AND created_at < now() - interval '24 hours';
  IF EXISTS (SELECT 1 FROM alliance_applications WHERE player_id = b.id AND status = 'PENDING') THEN RETURN 'waiting'; END IF;
  SELECT al.*, l.is_bot AS bot_led INTO a
    FROM alliances al JOIN players l ON l.id = al.leader_id
   WHERE al.realm_id = b.home_realm_id
     AND al.id IS DISTINCT FROM (CASE WHEN b.bot_left_at > now() - interval '3 days' THEN b.bot_left_alliance END)
     AND (SELECT count(*) FROM players m WHERE m.alliance_id = al.id) < LEAST(cf_member_cap(al.id), CASE WHEN l.is_bot THEN 8 ELSE 1000 END)
     AND coalesce(b.power, 0) >= al.min_power
     -- human alliances only if they accept AI lords, and bots never outnumber the humans there (at least 3 allowed)
     AND (l.is_bot OR (al.accept_bots
          AND (SELECT count(*) FROM players m WHERE m.alliance_id = al.id AND m.is_bot)
              < GREATEST(3, (SELECT count(*) FROM players m WHERE m.alliance_id = al.id AND NOT m.is_bot))))
   -- ambitious bots want strong alliances; everyone likes a little company; half the time a human alliance first
   ORDER BY al.total_power * coalesce(b.bot_ambition, 5) / 10.0 + al.member_count * 50000 * random()
            + CASE WHEN NOT l.is_bot AND random() < 0.5 THEN 1e9 ELSE 0 END DESC
   LIMIT 1;
  IF a.id IS NULL THEN RETURN res; END IF;
  IF a.open_join OR a.bot_led THEN
    UPDATE players SET alliance_id = a.id, alliance_role = 'MEMBER', bot_mood = 65 WHERE id = b.id;
    PERFORM cf_system_message(a.id, b.username || ' swore fealty to [' || a.tag || ']!');
    RETURN 'joined ' || a.tag;
  END IF;
  -- a closed human alliance: ask, like a player would (R4/R5 answer in the Members tab)
  v_sub := current_setting('request.jwt.claim.sub', true); v_claims := current_setting('request.jwt.claims', true);
  PERFORM set_config('request.jwt.claim.sub', b.id::text, true);
  PERFORM set_config('request.jwt.claims', json_build_object('sub', b.id::text)::text, true);
  BEGIN
    PERFORM apply_to_alliance(a.id, (ARRAY['Looking for an active alliance.', 'I can gather and reinforce. Room for one more?',
      'Heard good things about your banner.', 'Seeking a home that fights back.'])[1 + floor(random() * 4)::int]);
    res := 'applied ' || a.tag;
  EXCEPTION WHEN OTHERS THEN res := 'apply failed';
  END;
  PERFORM set_config('request.jwt.claim.sub', coalesce(v_sub, ''), true);
  PERFORM set_config('request.jwt.claims', coalesce(v_claims, ''), true);
  RETURN res;
END $$;

/** One social turn: mood, grumbles, leaving, finding a new home. */
CREATE OR REPLACE FUNCTION cf_bot_social(p_bot uuid) RETURNS text
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE b players; mood int; why text; d int := cf_cfg('bot_drama', 2)::int; leader players; mates int;
BEGIN
  IF cf_cfg('bot_social', 1) < 1 THEN RETURN 'off'; END IF;
  SELECT * INTO b FROM players WHERE id = p_bot AND is_bot;
  IF NOT FOUND OR b.home_realm_id LIKE 'stress-%' THEN RETURN 'skip'; END IF;
  IF b.alliance_id IS NULL THEN RETURN cf_bot_find_home(b); END IF;

  mood := coalesce(b.bot_mood, 60);
  mood := mood + sign(60 - mood) * LEAST(abs(60 - mood), 2);                 -- drifts back toward content
  SELECT * INTO leader FROM players WHERE id = (SELECT leader_id FROM alliances WHERE id = b.alliance_id);
  SELECT count(*) INTO mates FROM players WHERE alliance_id = b.alliance_id;

  IF EXISTS (SELECT 1 FROM battle_logs WHERE defender_id = b.id AND created_at > now() - interval '2 hours')
     AND NOT EXISTS (SELECT 1 FROM castle_reinforcements WHERE host_id = b.id) THEN
    mood := mood - coalesce(b.bot_temper, 5); why := 'raided';
  END IF;
  IF EXISTS (SELECT 1 FROM battle_logs WHERE attacker_id = b.id AND NOT victory AND created_at > now() - interval '2 hours') THEN
    mood := mood - coalesce(b.bot_temper, 5) / 2; why := coalesce(why, 'lost');
  END IF;
  IF mates < 4 THEN mood := mood - coalesce(b.bot_ambition, 5) / 3; why := coalesce(why, 'small'); END IF;
  IF leader.id <> b.id AND NOT leader.is_bot AND leader.last_seen_at < now() - interval '2 days' THEN
    mood := mood - 3; why := coalesce(why, 'leader');
  END IF;
  IF EXISTS (SELECT 1 FROM castle_reinforcements WHERE host_id = b.id) THEN mood := mood + 3; END IF;
  IF EXISTS (SELECT 1 FROM battle_logs WHERE attacker_alliance_id = b.alliance_id AND victory AND created_at > now() - interval '2 hours') THEN
    mood := mood + 2;
  END IF;
  IF (SELECT total_power FROM alliances WHERE id = b.alliance_id) > 5 * coalesce(b.power, 1) THEN mood := mood + coalesce(b.bot_ambition, 5) / 5; END IF;
  mood := LEAST(GREATEST(mood, 0), 100);
  UPDATE players SET bot_mood = mood WHERE id = b.id;

  -- grumble
  IF mood < 35 AND why IS NOT NULL AND random() < coalesce(b.bot_temper, 5) / 20.0 THEN
    PERFORM cf_bot_say(b, CASE why
      WHEN 'raided' THEN ARRAY['Got hit again and nobody showed up.', 'Where was everyone when I got raided?', 'I need reinforcements, not silence.']
      WHEN 'lost'   THEN ARRAY['That fight went badly. Who is calling targets?', 'Lost another army. We need a plan.']
      WHEN 'small'  THEN ARRAY['This alliance is too quiet. Anyone here?', 'We need more members or we are done.']
      ELSE ARRAY['Has anyone seen our leader lately?', 'The leader has been gone for days...'] END);
  ELSIF mood > 80 AND random() < 0.05 THEN
    PERFORM cf_bot_say(b, ARRAY['Good hits today, everyone.', 'Thanks for the support.', 'Proud to fly this banner.']);
  END IF;

  -- leave
  IF mood < 20 AND random() < (11 - coalesce(b.bot_loyalty, 5)) / 15.0 * (d / 2.0) THEN
    PERFORM cf_bot_say(b, ARRAY['I am out. Good luck.', 'Found a better banner. Farewell.', 'Done here. Moving on.']);
    PERFORM cf_bot_leave(b);
    RETURN 'left';
  END IF;
  RETURN 'mood ' || mood;
END $$;
REVOKE ALL ON FUNCTION cf_bot_say(players, text[]), cf_bot_leave(players), cf_bot_find_home(players), cf_bot_social(uuid)
  FROM PUBLIC, anon, authenticated;

CREATE OR REPLACE FUNCTION cf_bot_tick() RETURNS integer
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE v record; n int := 0;
BEGIN
  FOR v IN SELECT id FROM players
            WHERE is_bot AND (bot_next_at IS NULL OR bot_next_at <= now())
            ORDER BY bot_next_at NULLS FIRST LIMIT 8 FOR UPDATE SKIP LOCKED LOOP
    PERFORM cf_bot_schedule(v.id);
    BEGIN
      PERFORM cf_bot_act(v.id);
    EXCEPTION WHEN OTHERS THEN RAISE NOTICE 'bot % turn failed: %', v.id, SQLERRM;
    END;
    BEGIN
      PERFORM cf_bot_social(v.id);     -- part 162
    EXCEPTION WHEN OTHERS THEN RAISE NOTICE 'bot % social failed: %', v.id, SQLERRM;
    END;
    n := n + 1;
  END LOOP;
  RETURN n;
END $$;

CREATE OR REPLACE FUNCTION admin_bot_settings() RETURNS jsonb
LANGUAGE plpgsql VOLATILE SECURITY DEFINER SET search_path = public AS $$
DECLARE me players := cf_admin_me();
BEGIN
  RETURN jsonb_build_object('strength', cf_cfg('bot_strength', 3),
    'social', cf_cfg('bot_social', 1), 'drama', cf_cfg('bot_drama', 2), 'chat', cf_cfg('bot_chat', 1),
    'realms', (SELECT coalesce(jsonb_agg(jsonb_build_object('id', r.id, 'name', r.name, 'strength', r.bot_strength, 'target', r.bot_target,
                 'bots', (SELECT count(*) FROM players WHERE home_realm_id = r.id AND is_bot),
                 'awake', (SELECT count(*) FROM players WHERE home_realm_id = r.id AND is_bot
                            AND NOT cf_bot_asleep_at(bot_tz, cf_bot_level(r.id), now())),
                 'in_human', (SELECT count(*) FROM players p JOIN alliances a ON a.id = p.alliance_id JOIN players l ON l.id = a.leader_id
                               WHERE p.home_realm_id = r.id AND p.is_bot AND NOT l.is_bot),
                 'humans', (SELECT count(*) FROM players WHERE home_realm_id = r.id AND NOT is_bot)) ORDER BY r.opened_at, r.id), '[]'::jsonb)
                 FROM realms r));
END $$;
