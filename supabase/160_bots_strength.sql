-- Part 160: bots step 1 — a 1–5 strength dial, fair information, and a bot count per realm (admin panel).
--
--   strength   game_config bot_strength (default 3) + realms.bot_strength override.
--              Sets how often a bot acts (actions/day 10 · 20 · 30 · 45 · 60) and how far off its guesses are
--              (±50% · 35% · 20% · 10% · 5%).
--   fair info  bots pick raid targets from the public power anyone can see (with that error), not the
--              target's real troops; landmark garrisons are guessed the same way.
--   seeding    realms.bot_target: cf_bot_seed_realm adds bots (fresh names, levels near the realm's lords,
--              small bot alliances of up to 8) or retires the weakest idle bots, to reach the target.
--   hermits    a new bot style (2 in 10 new bots): farms and gathers, never raids, never fights for landmarks.
--   tick       cf_bot_tick gives up to 8 bots a turn per 30 s (was 3), each next due by its level.

INSERT INTO game_config (key, value) VALUES ('bot_strength', 3) ON CONFLICT (key) DO NOTHING;
ALTER TABLE realms ADD COLUMN IF NOT EXISTS bot_strength int;   -- NULL: the game default
ALTER TABLE realms ADD COLUMN IF NOT EXISTS bot_target int;     -- NULL: leave the realm's bots alone
DO $$ BEGIN
  ALTER TABLE realms ADD CONSTRAINT realms_bot_strength_ck CHECK (bot_strength BETWEEN 1 AND 5);
EXCEPTION WHEN duplicate_object THEN NULL; END $$;
DO $$ BEGIN
  ALTER TABLE realms ADD CONSTRAINT realms_bot_target_ck CHECK (bot_target BETWEEN 0 AND 1000);
EXCEPTION WHEN duplicate_object THEN NULL; END $$;

CREATE OR REPLACE FUNCTION cf_bot_level(p_realm text) RETURNS int
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public AS $$
  SELECT LEAST(GREATEST(coalesce((SELECT bot_strength FROM realms WHERE id = p_realm), cf_cfg('bot_strength', 3)::int), 1), 5)
$$;
CREATE OR REPLACE FUNCTION cf_bot_gap_minutes(p_level int) RETURNS numeric
LANGUAGE sql IMMUTABLE AS $$ SELECT (ARRAY[144, 72, 48, 32, 24])[LEAST(GREATEST(p_level, 1), 5)]::numeric $$;   -- 10 · 20 · 30 · 45 · 60 a day
CREATE OR REPLACE FUNCTION cf_bot_noise(p_level int) RETURNS numeric
LANGUAGE sql IMMUTABLE AS $$ SELECT (ARRAY[0.5, 0.35, 0.2, 0.1, 0.05])[LEAST(GREATEST(p_level, 1), 5)]::numeric $$;
REVOKE ALL ON FUNCTION cf_bot_level(text), cf_bot_gap_minutes(int), cf_bot_noise(int) FROM PUBLIC, anon, authenticated;

-- ===== admin settings: the default strength joins the migration numbers =====
CREATE OR REPLACE FUNCTION admin_set_config(p_key text, p_value numeric) RETURNS text
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE me players := cf_admin_me(); lo numeric; hi numeric;
BEGIN
  CASE p_key
    WHEN 'migration_gem_cost'       THEN lo := 0; hi := 1000000;
    WHEN 'migration_min_castle'     THEN lo := 1; hi := 30;
    WHEN 'migration_cooldown_hours' THEN lo := 0; hi := 2160;
    WHEN 'bot_strength'             THEN lo := 1; hi := 5;
    ELSE RAISE EXCEPTION 'Unknown setting.';
  END CASE;
  IF p_value IS NULL OR p_value < lo OR p_value > hi THEN RAISE EXCEPTION 'Pick a value from % to %.', lo, hi; END IF;
  INSERT INTO game_config (key, value, updated_at) VALUES (p_key, round(p_value), now())
    ON CONFLICT (key) DO UPDATE SET value = excluded.value, updated_at = now();
  PERFORM cf_admin_log(me.id, 'CONFIG', NULL, jsonb_build_object('key', p_key, 'value', round(p_value),
    'label', p_key || ' = ' || round(p_value)));
  RETURN p_key || ' set to ' || round(p_value) || '.';
END $$;

-- ===== the turn =====
CREATE OR REPLACE FUNCTION cf_bot_tick() RETURNS integer
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE v record; n int := 0;
BEGIN
  FOR v IN SELECT id, home_realm_id FROM players
            WHERE is_bot AND (bot_next_at IS NULL OR bot_next_at <= now())
            ORDER BY bot_next_at NULLS FIRST LIMIT 8 FOR UPDATE SKIP LOCKED LOOP
    -- next turn by the realm's strength level, ±30% so bots don't move in lockstep
    UPDATE players SET bot_next_at = now() + make_interval(secs => round(cf_bot_gap_minutes(cf_bot_level(v.home_realm_id)) * 60 * (0.7 + random() * 0.6))::int)
     WHERE id = v.id;
    BEGIN
      PERFORM cf_bot_act(v.id);
    EXCEPTION WHEN OTHERS THEN RAISE NOTICE 'bot % turn failed: %', v.id, SQLERRM;
    END;
    n := n + 1;
  END LOOP;
  RETURN n;
END $$;

-- ===== what a bot does on its turn (part 19's, with fair information) =====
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

-- ===== seeding a realm to its bot count =====
CREATE OR REPLACE FUNCTION cf_bot_name(p_realm text) RETURNS text
LANGUAGE plpgsql VOLATILE SET search_path = public AS $$
DECLARE
  titles text[] := ARRAY['Lord','Lady','Baron','Baroness','Duke','Duchess','Sir','Dame','Warden','Thane','Marshal','Count','Countess'];
  firsts text[] := ARRAY['Aldric','Brenna','Cassian','Daria','Edric','Fiora','Garrick','Helena','Ivor','Juna','Kael','Liora','Magnus',
    'Nessa','Orin','Petra','Quill','Rowena','Soren','Talia','Ulric','Vera','Wystan','Yara','Zeph','Bram','Corin','Elara','Hale','Mira'];
  lasts text[] := ARRAY['Ashford','Blackwood','Crowe','Dunmere','Emberly','Frostvale','Greymoor','Hollowell','Ironside','Kestrel',
    'Lockhart','Marrow','Northcliff','Oakheart','Pyke','Ravensworth','Stormhold','Thornfield','Underhill','Valemont','Whitlock','Wyvern'];
  n text; i int;
BEGIN
  FOR i IN 1..20 LOOP
    n := titles[1 + floor(random() * array_length(titles, 1))::int] || ' ' || firsts[1 + floor(random() * array_length(firsts, 1))::int]
         || ' ' || lasts[1 + floor(random() * array_length(lasts, 1))::int];
    EXIT WHEN NOT EXISTS (SELECT 1 FROM players WHERE username = n);
  END LOOP;
  RETURN n;
END $$;

CREATE OR REPLACE FUNCTION cf_bot_alliance_for(p_realm text, p_bot uuid) RETURNS uuid
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE a uuid; nm text; tg text; i int;
  names text[] := ARRAY['Wolves of the North','Ember Pact','Grey Banner','Silver Oath','Black Lantern','Iron Wolves','Storm Crows',
    'Ashen Vow','Golden Spur','Night Wardens','Red Hand','Old Crown','Free Blades','Thorn Guard','Sea Ravens','High Watch'];
BEGIN
  -- a bot alliance in this realm with room (bot alliances stay small: 8)
  SELECT al.id INTO a FROM alliances al JOIN players l ON l.id = al.leader_id
   WHERE al.realm_id = p_realm AND l.is_bot AND al.member_count < 8 ORDER BY al.member_count DESC, random() LIMIT 1;
  IF a IS NOT NULL THEN
    UPDATE players SET alliance_id = a, alliance_role = 'MEMBER' WHERE id = p_bot;
    RETURN a;
  END IF;
  FOR i IN 1..30 LOOP
    nm := names[1 + floor(random() * array_length(names, 1))::int] || CASE WHEN i > 10 THEN ' ' || i ELSE '' END;
    tg := upper(substr(regexp_replace(nm, '[^A-Za-z]', '', 'g'), 1, 3)) || floor(random() * 10)::int;
    CONTINUE WHEN EXISTS (SELECT 1 FROM alliances WHERE realm_id = p_realm AND (name = nm OR tag = tg));
    INSERT INTO alliances (realm_id, name, tag, motto, crest_color, leader_id, open_join)
    VALUES (p_realm, nm, tg, 'Steel and silver.', (ARRAY['CRIMSON','GOLD','OBSIDIAN','EMERALD','ROYAL'])[1 + floor(random() * 5)::int], p_bot, false)
    RETURNING id INTO a;
    UPDATE players SET alliance_id = a, alliance_role = 'LEADER' WHERE id = p_bot;
    RETURN a;
  END LOOP;
  RETURN NULL;   -- no free name: stays alliance-free
END $$;

CREATE OR REPLACE FUNCTION cf_bot_seed_realm(p_realm text) RETURNS jsonb
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE
  tgt int; have int; added int := 0; removed int := 0; i int; v_id uuid; v_spot record; v_t jsonb; v_lvl int; base int;
  r record; heir uuid;
  -- part 160: 3 in 10 raiders, 3 turtles, 2 builders, 2 hermits (farm only, never war)
  styles text[] := ARRAY['RAIDER','RAIDER','RAIDER','TURTLE','TURTLE','TURTLE','BUILDER','BUILDER','HERMIT','HERMIT'];
BEGIN
  SELECT bot_target INTO tgt FROM realms WHERE id = p_realm;
  IF tgt IS NULL THEN RETURN jsonb_build_object('added', 0, 'removed', 0); END IF;
  have := (SELECT count(*) FROM players WHERE home_realm_id = p_realm AND is_bot);
  -- bots level around the realm's real lords (castle 3 at least)
  base := GREATEST(3, coalesce((SELECT percentile_disc(0.5) WITHIN GROUP (ORDER BY keep_level) FROM players
                                  WHERE home_realm_id = p_realm AND NOT is_bot), 5));
  FOR i IN 1 .. GREATEST(tgt - have, 0) LOOP
    v_id := gen_random_uuid(); v_lvl := LEAST(GREATEST(base - 2 + floor(random() * 5)::int, 3), 18);
    SELECT * INTO v_spot FROM cf_random_castle_spot(p_realm);
    v_t := cf_bot_troop_target(v_lvl);
    INSERT INTO players (id, username, home_realm_id, pos_x, pos_y, food, timber, stone, gold, keep_level, barracks_level, stables_level,
                         archery_level, siege_level, alliance_hall_level, farm_level, lumber_level, quarry_level, mint_level, waygate_level,
                         infantry, cavalry, archers, siege, honor, is_bot, bot_style, bot_keep_cap, bot_next_at)
    VALUES (v_id, cf_bot_name(p_realm), p_realm, v_spot.px, v_spot.py, v_lvl * 3000, v_lvl * 3000, v_lvl * 2500, v_lvl * 1500,
            v_lvl, v_lvl, v_lvl, v_lvl, v_lvl, v_lvl, v_lvl, v_lvl, v_lvl, v_lvl, GREATEST(v_lvl - 2, 1),
            cf_tq(v_t, 'infantry'), cf_tq(v_t, 'cavalry'), cf_tq(v_t, 'archers'), cf_tq(v_t, 'siege'), v_lvl * 300,
            true, styles[1 + floor(random() * 10)::int], LEAST(v_lvl + 4, 18), now() + make_interval(secs => floor(random() * 1800)::int));
    PERFORM cf_bot_alliance_for(p_realm, v_id);
    added := added + 1;
  END LOOP;
  -- too many: retire the weakest bots that are at home
  FOR r IN SELECT id, alliance_id, alliance_role FROM players
            WHERE home_realm_id = p_realm AND is_bot AND cf_all_home(id)
              AND NOT EXISTS (SELECT 1 FROM camps WHERE player_id = players.id)
            ORDER BY power ASC LIMIT GREATEST(have - tgt, 0) LOOP
    BEGIN
      IF r.alliance_role = 'LEADER' AND r.alliance_id IS NOT NULL THEN
        SELECT id INTO heir FROM players WHERE alliance_id = r.alliance_id AND id <> r.id
         ORDER BY is_bot, (alliance_role = 'OFFICER') DESC, power DESC LIMIT 1;
        IF heir IS NULL THEN
          UPDATE players SET alliance_id = NULL, alliance_role = 'NONE' WHERE id = r.id;
          DELETE FROM alliances WHERE id = r.alliance_id;
        ELSE
          UPDATE players SET alliance_role = 'LEADER' WHERE id = heir;
          UPDATE alliances SET leader_id = heir WHERE id = r.alliance_id;
        END IF;
      END IF;
      DELETE FROM players WHERE id = r.id;
      removed := removed + 1;
    EXCEPTION WHEN OTHERS THEN RAISE NOTICE 'could not retire bot %: %', r.id, SQLERRM;
    END;
  END LOOP;
  RETURN jsonb_build_object('added', added, 'removed', removed);
END $$;
REVOKE ALL ON FUNCTION cf_bot_name(text), cf_bot_alliance_for(text, uuid), cf_bot_seed_realm(text) FROM PUBLIC, anon, authenticated;

-- ===== admin =====
CREATE OR REPLACE FUNCTION admin_set_realm_bots(p_realm text, p_strength int, p_target int) RETURNS text
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE me players := cf_admin_me(); r realms; res jsonb;
BEGIN
  SELECT * INTO r FROM realms WHERE id = p_realm FOR UPDATE;
  IF NOT FOUND THEN RAISE EXCEPTION 'No such realm.'; END IF;
  IF p_strength IS NOT NULL AND p_strength NOT BETWEEN 1 AND 5 THEN RAISE EXCEPTION 'Strength is 1 to 5 (or empty for the default).'; END IF;
  IF p_target IS NOT NULL AND p_target NOT BETWEEN 0 AND 1000 THEN RAISE EXCEPTION 'Bot count is 0 to 1000 (or empty to leave them alone).'; END IF;
  UPDATE realms SET bot_strength = p_strength, bot_target = p_target WHERE id = r.id;
  res := cf_bot_seed_realm(r.id);
  PERFORM cf_admin_log(me.id, 'BOTS', NULL, jsonb_build_object('realm', r.id, 'strength', p_strength, 'target', p_target, 'result', res,
    'label', r.name || ': strength ' || coalesce(p_strength::text, 'default') || ', bots ' || coalesce(p_target::text, 'unchanged')
      || ' (+' || (res->>'added') || ' / −' || (res->>'removed') || ')'));
  RETURN r.name || ': ' || (res->>'added') || ' bots added, ' || (res->>'removed') || ' retired.';
END $$;

CREATE OR REPLACE FUNCTION admin_bot_settings() RETURNS jsonb
LANGUAGE plpgsql VOLATILE SECURITY DEFINER SET search_path = public AS $$
DECLARE me players := cf_admin_me();
BEGIN
  RETURN jsonb_build_object('strength', cf_cfg('bot_strength', 3),
    'realms', (SELECT coalesce(jsonb_agg(jsonb_build_object('id', r.id, 'name', r.name, 'strength', r.bot_strength, 'target', r.bot_target,
                 'bots', (SELECT count(*) FROM players WHERE home_realm_id = r.id AND is_bot),
                 'humans', (SELECT count(*) FROM players WHERE home_realm_id = r.id AND NOT is_bot)) ORDER BY r.opened_at, r.id), '[]'::jsonb)
                 FROM realms r));
END $$;

REVOKE ALL ON FUNCTION admin_set_realm_bots(text, int, int), admin_bot_settings() FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION admin_set_realm_bots(text, int, int), admin_bot_settings() TO authenticated;
