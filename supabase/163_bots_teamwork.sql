-- Part 163: bots step 4 — teamwork and memory.
--
-- Each bot turn (after its own move and its social turn) it may, by strength level (chance 20 · 35 · 50 · 70 · 85%):
--   helps      tap "help all" for its alliance (like a player would)
--   reinforce  send 30% of its troops to an ally raided in the last 2 h who has no help yet (within 60 squares)
--   recall     bring reinforcements home after 6 h if their host hasn't been hit for 2 h
--   rallies    join an alliance rally that's still gathering (strength 2+), with 40% of its army
--   defend     reinforce an alliance landmark attacked in the last hour (not hermits)
-- Memory (strength 3+): a bot notes rival lords it sees marching within 50 squares (bot_sightings) and forgets them
-- after 6 · 12 · 24 · 36 · 48 h. When it raids, it prefers a lord it just watched march out, as a player watching
-- the map would. It never reads anyone's online status or real troops.

CREATE TABLE IF NOT EXISTS bot_sightings (
  bot_id     uuid NOT NULL REFERENCES players(id) ON DELETE CASCADE,
  subject_id uuid NOT NULL REFERENCES players(id) ON DELETE CASCADE,
  seen_at    timestamptz NOT NULL DEFAULT now(),
  PRIMARY KEY (bot_id, subject_id, seen_at)
);
CREATE INDEX IF NOT EXISTS bot_sightings_recent_idx ON bot_sightings (bot_id, subject_id, seen_at DESC);
ALTER TABLE bot_sightings ENABLE ROW LEVEL SECURITY;   -- server only

CREATE OR REPLACE FUNCTION cf_bot_memory_hours(p_level int) RETURNS int
LANGUAGE sql IMMUTABLE AS $$ SELECT (ARRAY[6, 12, 24, 36, 48])[LEAST(GREATEST(p_level, 1), 5)] $$;
CREATE OR REPLACE FUNCTION cf_bot_assist_chance(p_level int) RETURNS numeric
LANGUAGE sql IMMUTABLE AS $$ SELECT (ARRAY[0.2, 0.35, 0.5, 0.7, 0.85])[LEAST(GREATEST(p_level, 1), 5)]::numeric $$;
REVOKE ALL ON FUNCTION cf_bot_memory_hours(int), cf_bot_assist_chance(int) FROM PUBLIC, anon, authenticated;

/** Runs one of the player actions as the bot (the same server functions players call). */
CREATE OR REPLACE FUNCTION cf_bot_as(p_bot uuid, p_sql text, VARIADIC p_args text[] DEFAULT '{}') RETURNS boolean
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE v_sub text := current_setting('request.jwt.claim.sub', true); v_claims text := current_setting('request.jwt.claims', true); ok boolean := true;
BEGIN
  PERFORM set_config('request.jwt.claim.sub', p_bot::text, true);
  PERFORM set_config('request.jwt.claims', json_build_object('sub', p_bot::text)::text, true);
  BEGIN
    EXECUTE p_sql USING p_args;
  EXCEPTION WHEN OTHERS THEN ok := false;
  END;
  PERFORM set_config('request.jwt.claim.sub', coalesce(v_sub, ''), true);
  PERFORM set_config('request.jwt.claims', coalesce(v_claims, ''), true);
  RETURN ok;
END $$;
REVOKE ALL ON FUNCTION cf_bot_as(uuid, text, text[]) FROM PUBLIC, anon, authenticated;

CREATE OR REPLACE FUNCTION cf_bot_assist(p_bot uuid) RETURNS text
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE b players; lvl int; ch numeric; host uuid; v_rally uuid; v_lm text; done_ text := '';
BEGIN
  SELECT * INTO b FROM players WHERE id = p_bot AND is_bot;
  IF NOT FOUND OR b.home_realm_id LIKE 'stress-%' THEN RETURN 'skip'; END IF;
  lvl := cf_bot_level(b.home_realm_id); ch := cf_bot_assist_chance(lvl);

  -- memory: rival lords seen marching nearby (strength 3+), and forgetting
  DELETE FROM bot_sightings WHERE bot_id = b.id AND seen_at < now() - make_interval(hours => cf_bot_memory_hours(lvl));
  IF lvl >= 3 THEN
    INSERT INTO bot_sightings (bot_id, subject_id)
    SELECT DISTINCT b.id, m.player_id FROM marches m JOIN players o ON o.id = m.player_id
     WHERE m.realm_id = b.home_realm_id AND m.status = 'MARCHING' AND m.player_id <> b.id
       AND (o.alliance_id IS NULL OR o.alliance_id IS DISTINCT FROM b.alliance_id)
       AND abs(m.start_x / 14 - b.pos_x / 14) <= 50 AND abs(m.start_y / 14 - b.pos_y / 14) <= 50
    ON CONFLICT DO NOTHING;
  END IF;

  IF b.alliance_id IS NULL THEN RETURN 'no alliance'; END IF;

  -- recall reinforcements that are no longer needed
  FOR host IN SELECT host_id FROM castle_reinforcements r
               WHERE r.player_id = b.id AND r.arrived_at < now() - interval '6 hours'
                 AND NOT EXISTS (SELECT 1 FROM battle_logs l WHERE l.defender_id = r.host_id AND l.created_at > now() - interval '2 hours') LOOP
    IF cf_bot_as(b.id, 'SELECT recall_reinforcement($1[1]::uuid)', host::text) THEN done_ := done_ || ' recalled'; END IF;
  END LOOP;

  -- helps
  IF random() < ch AND cf_bot_as(b.id, 'SELECT help_all_allies()') THEN done_ := done_ || ' helped'; END IF;

  -- reinforce a raided ally with no help yet
  IF random() < ch THEN
    SELECT p.id INTO host FROM players p
     WHERE p.alliance_id = b.alliance_id AND p.id <> b.id
       AND EXISTS (SELECT 1 FROM battle_logs l WHERE l.defender_id = p.id AND l.created_at > now() - interval '2 hours')
       AND NOT EXISTS (SELECT 1 FROM castle_reinforcements r WHERE r.host_id = p.id)
       AND abs(p.pos_x / 14 - b.pos_x / 14) <= 60 AND abs(p.pos_y / 14 - b.pos_y / 14) <= 60
       AND NOT EXISTS (SELECT 1 FROM marches m WHERE m.player_id = b.id AND m.status = 'MARCHING' AND m.target_id = p.id::text)
     ORDER BY random() LIMIT 1;
    IF host IS NOT NULL AND cf_bot_dispatch(b.id, 'REINFORCE', 'KINGDOM', host::text, 0.3) THEN done_ := done_ || ' reinforced'; END IF;
  END IF;

  -- join a gathering alliance rally (strength 2+)
  IF lvl >= 2 AND b.bot_style <> 'HERMIT' AND random() < ch THEN
    SELECT r.id INTO v_rally FROM rallies r
     WHERE r.alliance_id = b.alliance_id AND r.status = 'GATHERING' AND r.launch_at > now() + interval '1 minute'
       AND r.leader_id <> b.id AND NOT EXISTS (SELECT 1 FROM rally_participants rp WHERE rp.rally_id = r.id AND rp.player_id = b.id)
     ORDER BY r.launch_at LIMIT 1;
    IF v_rally IS NOT NULL AND cf_bot_as(b.id, 'SELECT join_rally($1[1]::uuid, $1[2]::bigint, $1[3]::bigint, $1[4]::bigint, $1[5]::bigint)',
         v_rally::text, floor(b.infantry * 0.4)::text, floor(b.cavalry * 0.4)::text, floor(b.archers * 0.4)::text, floor(b.siege * 0.4)::text) THEN
      done_ := done_ || ' rallied';
    END IF;
  END IF;

  -- defend an alliance landmark under attack
  IF b.bot_style <> 'HERMIT' AND random() < ch THEN
    SELECT l.id INTO v_lm FROM landmarks l
     WHERE l.realm_id = b.home_realm_id AND l.holder_alliance_id = b.alliance_id
       AND EXISTS (SELECT 1 FROM battle_logs bl WHERE bl.defender_kind = 'LANDMARK' AND bl.defender_alliance_id = b.alliance_id
                     AND bl.defender_name = l.name AND bl.created_at > now() - interval '1 hour')
     ORDER BY random() LIMIT 1;
    IF v_lm IS NOT NULL AND cf_bot_dispatch(b.id, 'REINFORCE', 'LANDMARK', v_lm, 0.3) THEN done_ := done_ || ' defended'; END IF;
  END IF;

  RETURN coalesce(nullif(trim(done_), ''), 'nothing');
END $$;
REVOKE ALL ON FUNCTION cf_bot_assist(uuid) FROM PUBLIC, anon, authenticated;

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
      PERFORM cf_bot_social(v.id);
    EXCEPTION WHEN OTHERS THEN RAISE NOTICE 'bot % social failed: %', v.id, SQLERRM;
    END;
    BEGIN
      PERFORM cf_bot_assist(v.id);     -- part 163
    EXCEPTION WHEN OTHERS THEN RAISE NOTICE 'bot % assist failed: %', v.id, SQLERRM;
    END;
    n := n + 1;
  END LOOP;
  RETURN n;
END $$;

-- ===== raid choice: prefer a lord just seen marching out =====
CREATE OR REPLACE FUNCTION cf_bot_act(p_bot uuid) RETURNS text
LANGUAGE plpgsql SECURITY DEFINER SET search_path TO 'public' AS $function$
DECLARE
  b players; v_inc bigint; v_t jsonb; v_add numeric; v_units bigint; v_cost bigint;
  v_power numeric; v_roll numeric; v_target text; v_ttype text; v_type text := 'RAID'; v_share numeric := 0.7;
  v_busy int; v_noise numeric;
BEGIN
  SELECT * INTO b FROM players WHERE id = p_bot AND is_bot FOR UPDATE;
  IF NOT FOUND THEN RETURN 'gone'; END IF;
  -- part 160: how far off the bot's guesses are, by its strength level (1 = wild, 5 = sharp)
  v_noise := cf_bot_noise(cf_bot_level(b.home_realm_id));

  -- Economy: a few minutes of income, scaled by the resource buildings.
  v_inc := 150 + (b.farm_level + b.lumber_level + b.quarry_level + b.mint_level) * 30;
  UPDATE players SET food = food + round(v_inc * 1.3), timber = timber + v_inc,
                     stone = stone + round(v_inc * 0.8), gold = gold + round(v_inc * 0.5)
   WHERE id = b.id;

  -- Growth: now and then the Keep (and every building with it) goes up a level, up to the bot's cap.
  IF b.keep_level < coalesce(b.bot_keep_cap, 10) AND random() < 0.03
     AND b.stone >= b.keep_level * 800 AND b.gold >= b.keep_level * 400 THEN
    UPDATE players SET keep_level = keep_level + 1, barracks_level = keep_level + 1, stables_level = keep_level + 1,
           archery_level = keep_level + 1, siege_level = keep_level + 1, alliance_hall_level = keep_level + 1,
           farm_level = keep_level + 1, lumber_level = keep_level + 1, quarry_level = keep_level + 1,
           mint_level = keep_level + 1, stone = stone - keep_level * 800, gold = gold - keep_level * 400
     WHERE id = b.id;
  END IF;

  -- Training: rebuild towards the troop target for its Keep level, paying food for it.
  SELECT * INTO b FROM players WHERE id = p_bot;
  v_t := cf_bot_troop_target(b.keep_level);
  IF b.infantry + b.cavalry + b.archers + b.siege < cf_unit_count(v_t) * 0.95 THEN
    v_add := 0.08;
    v_units := round(cf_unit_count(v_t) * v_add);
    v_cost := v_units * 3;
    IF b.food >= v_cost THEN
      UPDATE players SET
        infantry = LEAST(infantry + round(cf_tq(v_t,'infantry') * v_add), cf_tq(v_t,'infantry')),
        cavalry  = LEAST(cavalry  + round(cf_tq(v_t,'cavalry')  * v_add), cf_tq(v_t,'cavalry')),
        archers  = LEAST(archers  + round(cf_tq(v_t,'archers')  * v_add), cf_tq(v_t,'archers')),
        siege    = LEAST(siege    + round(cf_tq(v_t,'siege')    * v_add), cf_tq(v_t,'siege')),
        food = food - v_cost
       WHERE id = b.id;
    END IF;
  END IF;

  -- Military: only with a free march slot and a decent army at home.
  SELECT * INTO b FROM players WHERE id = p_bot;
  SELECT count(*) INTO v_busy FROM marches WHERE player_id = b.id AND status = 'MARCHING';
  IF v_busy >= 2 OR random() < 0.3 THEN RETURN 'resting'; END IF;
  IF b.infantry + b.cavalry + b.archers + b.siege < cf_unit_count(cf_bot_troop_target(b.keep_level)) * 0.5 THEN
    RETURN 'rebuilding';
  END IF;
  v_power := cf_troop_power(cf_troops(b.infantry, b.cavalry, b.archers, b.siege));
  v_roll := random();

  -- Raid a player: RAIDERs most, TURTLEs rarely, BUILDERs never.
  IF (b.bot_style = 'RAIDER' AND v_roll < 0.40) OR (b.bot_style = 'TURTLE' AND v_roll < 0.10) THEN
    SELECT p.id::text INTO v_target FROM players p
     WHERE p.home_realm_id = b.home_realm_id AND p.id <> b.id
       AND (p.alliance_id IS NULL OR p.alliance_id IS DISTINCT FROM b.alliance_id)
       AND NOT cf_at_peace(b.alliance_id, p.alliance_id)
       AND (p.shield_until IS NULL OR p.shield_until < now())
       AND p.keep_level BETWEEN b.keep_level - 3 AND b.keep_level + 2
       -- part 160: fair information. Only the public power a player can see on a profile, guessed with
       -- level-based error (no peeking at the target's real troops)
       AND p.power * (1 + v_noise * (random() * 2 - 1)) < b.power * 0.8
       -- real players: only lords who struck a bot recently, or keep 4+ not hit by any bot in 8 hours
       AND (p.is_bot
            OR EXISTS (SELECT 1 FROM battle_logs l JOIN players d ON d.id = l.defender_id
                        WHERE l.attacker_id = p.id AND d.is_bot AND l.created_at > now() - interval '24 hours')
            OR (p.keep_level >= 4 AND NOT EXISTS (
                 SELECT 1 FROM battle_logs l JOIN players a ON a.id = l.attacker_id
                  WHERE l.defender_id = p.id AND a.is_bot AND l.created_at > now() - interval '8 hours')))
     ORDER BY (SELECT count(*) FROM battle_logs l WHERE l.attacker_id = p.id AND l.defender_id = b.id
                  AND l.created_at > now() - interval '24 hours') DESC,   -- grudges first
              -- part 163: a lord this bot just watched march out (its army is away), like a player watching the map
              EXISTS (SELECT 1 FROM bot_sightings s WHERE s.bot_id = b.id AND s.subject_id = p.id
                        AND s.seen_at > now() - interval '30 minutes') DESC,
              random()
     LIMIT 1;
    IF v_target IS NOT NULL THEN v_ttype := 'KINGDOM'; v_share := 0.7; END IF;
  END IF;

  -- Hold or seize a landmark (alliance bots only).
  -- part 160: HERMITs never fight; they only farm and gather
  IF v_target IS NULL AND b.bot_style <> 'HERMIT' AND b.alliance_id IS NOT NULL AND random() < 0.45 THEN
    IF b.bot_style = 'TURTLE' OR random() < 0.3 THEN
      SELECT l.id INTO v_target FROM landmarks l
       WHERE l.realm_id = b.home_realm_id AND l.holder_alliance_id = b.alliance_id
         AND coalesce((SELECT sum(troop_power) FROM landmark_garrisons g WHERE g.landmark_id = l.id), 0)
             < LEAST(v_power, 2500 + b.keep_level * 600)     -- keep bot garrisons beatable
       ORDER BY random() LIMIT 1;
      IF v_target IS NOT NULL THEN v_ttype := 'LANDMARK'; v_type := 'REINFORCE'; v_share := 0.3; END IF;
    END IF;
    -- each bot alliance holds at most 2 landmarks per realm, leaving the rest for players
    IF v_target IS NULL AND (SELECT count(*) FROM landmarks WHERE holder_alliance_id = b.alliance_id
                              AND realm_id = b.home_realm_id) < 2 THEN
      SELECT l.id INTO v_target FROM landmarks l
       WHERE l.realm_id = b.home_realm_id
         AND (l.holder_alliance_id IS NULL OR (l.holder_alliance_id <> b.alliance_id
              AND NOT cf_at_peace(b.alliance_id, l.holder_alliance_id)))
         AND cf_landmark_defense(l.id) * (1 + v_noise * (random() * 2 - 1)) < v_power * 0.75 * 0.7   -- part 160: a guess
       ORDER BY random() LIMIT 1;
      IF v_target IS NOT NULL THEN v_ttype := 'LANDMARK'; v_type := 'RAID'; v_share := 0.75; END IF;
    END IF;
  END IF;

  -- Clear a Shadow Bastion it can beat.
  IF v_target IS NULL AND b.bot_style <> 'HERMIT' AND random() < 0.5 THEN
    SELECT id INTO v_target FROM world_nodes
     WHERE node_type = 'BASTION' AND garrison_power < v_power * 0.7 * 0.8
     ORDER BY random() LIMIT 1;
    IF v_target IS NOT NULL THEN v_ttype := 'BASTION'; v_type := 'RAID'; v_share := 0.7; END IF;
  END IF;

  -- Otherwise gather.
  IF v_target IS NULL THEN
    SELECT id INTO v_target FROM world_nodes WHERE node_type = 'RESOURCE' ORDER BY random() LIMIT 1;
    v_ttype := 'RESOURCE'; v_type := 'GATHER'; v_share := 0.25;
  END IF;

  IF cf_bot_dispatch(b.id, v_type, v_ttype, v_target, v_share) THEN
    RETURN v_type || ' ' || v_ttype || ' ' || v_target;
  END IF;
  RETURN 'failed ' || v_type || ' ' || v_ttype;
END $function$;
