-- Part 161: bots step 2 — bots sleep and play in sessions, like people.
--
-- Each bot lives in its own time zone (bot_tz, hours from UTC) and sleeps around 3 am local:
--   strength 1·2·3·4·5 → sleeps 10·9·8·7·6 hours, about 10·20·30·45·60 actions a day.
-- Awake, a bot plays 3 sessions a day: a few turns 4–10 minutes apart, then a long break.
-- A turn that would land in its sleep waits until it wakes (plus up to 30 minutes).
-- So bots have quiet hours a watchful player can learn — and they can't strike at every hour.

ALTER TABLE players ADD COLUMN IF NOT EXISTS bot_tz smallint;            -- hours from UTC, -11..12
ALTER TABLE players ADD COLUMN IF NOT EXISTS bot_session_left smallint;  -- turns left in the current session
UPDATE players SET bot_tz = -11 + floor(random() * 24)::int WHERE is_bot AND bot_tz IS NULL;

CREATE OR REPLACE FUNCTION cf_bot_sleep_hours(p_level int) RETURNS int
LANGUAGE sql IMMUTABLE AS $$ SELECT (ARRAY[10, 9, 8, 7, 6])[LEAST(GREATEST(p_level, 1), 5)] $$;
CREATE OR REPLACE FUNCTION cf_bot_actions_per_day(p_level int) RETURNS int
LANGUAGE sql IMMUTABLE AS $$ SELECT (ARRAY[10, 20, 30, 45, 60])[LEAST(GREATEST(p_level, 1), 5)] $$;

/** Is local hour h (0–23, fractional) inside a sleep of s hours centred on 3 am? */
CREATE OR REPLACE FUNCTION cf_bot_asleep_at(p_tz int, p_level int, p_at timestamptz) RETURNS boolean
LANGUAGE sql STABLE AS $$
  SELECT ((extract(epoch FROM p_at) / 3600.0 + coalesce(p_tz, 0) - (3 - cf_bot_sleep_hours(p_level) / 2.0))::numeric % 24 + 24) % 24
         < cf_bot_sleep_hours(p_level)
$$;

/** When a sleeping bot wakes (the end of its sleep window after p_at). */
CREATE OR REPLACE FUNCTION cf_bot_wake_after(p_tz int, p_level int, p_at timestamptz) RETURNS timestamptz
LANGUAGE sql STABLE AS $$
  SELECT p_at + make_interval(secs => round((cf_bot_sleep_hours(p_level)
           - ((extract(epoch FROM p_at) / 3600.0 + coalesce(p_tz, 0) - (3 - cf_bot_sleep_hours(p_level) / 2.0))::numeric % 24 + 24) % 24) * 3600)::int)
$$;
REVOKE ALL ON FUNCTION cf_bot_sleep_hours(int), cf_bot_actions_per_day(int), cf_bot_asleep_at(int, int, timestamptz),
  cf_bot_wake_after(int, int, timestamptz) FROM PUBLIC, anon, authenticated;

/** Sets the bot's next turn: next in its session, or a break, never inside its sleep. */
CREATE OR REPLACE FUNCTION cf_bot_schedule(p_bot uuid) RETURNS timestamptz
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE b players; lvl int; per int; awake_min numeric; brk numeric; nxt timestamptz; left_ int;
BEGIN
  SELECT * INTO b FROM players WHERE id = p_bot;
  lvl := cf_bot_level(b.home_realm_id);
  per := ceil(cf_bot_actions_per_day(lvl) / 3.0);                 -- turns per session (3 sessions a day)
  left_ := coalesce(b.bot_session_left, 0) - 1;
  IF left_ > 0 THEN
    nxt := now() + make_interval(secs => (240 + floor(random() * 360))::int);   -- 4–10 minutes
  ELSE
    awake_min := (24 - cf_bot_sleep_hours(lvl)) * 60;
    brk := GREATEST((awake_min - 3 * per * 7) / 3.0, 20);           -- the rest of the waking day, in 3 breaks
    nxt := now() + make_interval(secs => round(brk * 60 * (0.7 + random() * 0.6))::int);
    left_ := per;                                                   -- the next session starts with a full set
  END IF;
  IF cf_bot_asleep_at(b.bot_tz, lvl, nxt) THEN
    nxt := cf_bot_wake_after(b.bot_tz, lvl, nxt) + make_interval(secs => floor(random() * 1800)::int);
    left_ := per;
  END IF;
  UPDATE players SET bot_next_at = nxt, bot_session_left = left_ WHERE id = p_bot;
  RETURN nxt;
END $$;
REVOKE ALL ON FUNCTION cf_bot_schedule(uuid) FROM PUBLIC, anon, authenticated;

CREATE OR REPLACE FUNCTION cf_bot_tick() RETURNS integer
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE v record; n int := 0;
BEGIN
  FOR v IN SELECT id FROM players
            WHERE is_bot AND (bot_next_at IS NULL OR bot_next_at <= now())
            ORDER BY bot_next_at NULLS FIRST LIMIT 8 FOR UPDATE SKIP LOCKED LOOP
    PERFORM cf_bot_schedule(v.id);    -- part 161: sessions and sleep
    BEGIN
      PERFORM cf_bot_act(v.id);
    EXCEPTION WHEN OTHERS THEN RAISE NOTICE 'bot % turn failed: %', v.id, SQLERRM;
    END;
    n := n + 1;
  END LOOP;
  RETURN n;
END $$;

-- new bots get a time zone too
CREATE OR REPLACE FUNCTION cf_bot_tz_default() RETURNS trigger
LANGUAGE plpgsql AS $$ BEGIN IF NEW.is_bot AND NEW.bot_tz IS NULL THEN NEW.bot_tz := -11 + floor(random() * 24)::int; END IF; RETURN NEW; END $$;
DROP TRIGGER IF EXISTS trg_bot_tz ON players;
CREATE TRIGGER trg_bot_tz BEFORE INSERT ON players FOR EACH ROW EXECUTE FUNCTION cf_bot_tz_default();

-- admin view: how many bots are awake per realm
CREATE OR REPLACE FUNCTION admin_bot_settings() RETURNS jsonb
LANGUAGE plpgsql VOLATILE SECURITY DEFINER SET search_path = public AS $$
DECLARE me players := cf_admin_me();
BEGIN
  RETURN jsonb_build_object('strength', cf_cfg('bot_strength', 3),
    'realms', (SELECT coalesce(jsonb_agg(jsonb_build_object('id', r.id, 'name', r.name, 'strength', r.bot_strength, 'target', r.bot_target,
                 'bots', (SELECT count(*) FROM players WHERE home_realm_id = r.id AND is_bot),
                 'awake', (SELECT count(*) FROM players WHERE home_realm_id = r.id AND is_bot
                            AND NOT cf_bot_asleep_at(bot_tz, cf_bot_level(r.id), now())),
                 'humans', (SELECT count(*) FROM players WHERE home_realm_id = r.id AND NOT is_bot)) ORDER BY r.opened_at, r.id), '[]'::jsonb)
                 FROM realms r));
END $$;
