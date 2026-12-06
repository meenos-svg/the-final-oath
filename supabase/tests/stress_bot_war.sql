-- Stress test: a big bot war in a hidden admin-only realm (stress-1).
-- Temporary tooling, applied by hand (not a numbered part). Remove with the cleanup block at the bottom.
--
-- * realm stress-1 copies realm-1's land; only admins can see it in the realm list
-- * stress bots never take turns in cf_bot_tick (bot_next_at = infinity), so live realms' bots are untouched
-- * bot_leaderboard leaves stress-1 out
-- * cf_stress_seed(n)     adds n bots in alliances of 30, each alliance in its own block of the map
-- * cf_stress_war(n)      n bots raid an enemy alliance's castle (marches resolve in the real server tick);
--                         also refills troops, clears shields and runs the resource tick for n bots
-- * cron job stress-war   runs cf_stress_war every 30 s while the test is on

INSERT INTO realms (id, name, biome_theme, map_width, map_height, opened_at, protection_ends_at, accepting_new_players, land_mask, land_mask_hi)
SELECT 'stress-1', 'Stress Test', biome_theme, map_width, map_height, now(), now(), false, land_mask, land_mask_hi
  FROM realms WHERE id = 'realm-1'
ON CONFLICT (id) DO NOTHING;
UPDATE realms SET status = 'MAINTENANCE' WHERE id = 'stress-1' AND EXISTS
  (SELECT 1 FROM information_schema.columns WHERE table_name = 'realms' AND column_name = 'status');

-- (cf_is_admin is not executable by players, so the policy uses its own small helper)
CREATE OR REPLACE FUNCTION cf_realm_visible(p_realm text) RETURNS boolean
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public AS $$
  SELECT p_realm NOT LIKE 'stress-%' OR EXISTS (SELECT 1 FROM admins WHERE player_id = auth.uid())
$$;
REVOKE ALL ON FUNCTION cf_realm_visible(text) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION cf_realm_visible(text) TO anon, authenticated;
DROP POLICY IF EXISTS "read realms" ON realms;
CREATE POLICY "read realms" ON realms FOR SELECT USING (cf_realm_visible(id));

CREATE OR REPLACE FUNCTION bot_leaderboard() RETURNS jsonb
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public AS $$
  SELECT jsonb_build_object(
    'lords', (SELECT coalesce(jsonb_agg(x), '[]'::jsonb) FROM (
       SELECT jsonb_build_object('name', p.username, 'power', p.power, 'castle', p.keep_level, 'realm', r.name, 'tag', a.tag) AS x
         FROM players p JOIN realms r ON r.id = p.home_realm_id LEFT JOIN alliances a ON a.id = p.alliance_id
        WHERE NOT p.is_bot AND r.id NOT LIKE 'stress-%' ORDER BY p.power DESC LIMIT 10) s),
    'alliances', (SELECT coalesce(jsonb_agg(x), '[]'::jsonb) FROM (
       SELECT jsonb_build_object('name', a.name, 'tag', a.tag, 'power', a.total_power, 'members', a.member_count, 'realm', r.name) AS x
         FROM alliances a JOIN realms r ON r.id = a.realm_id WHERE r.id NOT LIKE 'stress-%' ORDER BY a.total_power DESC LIMIT 10) s),
    'lords_total', (SELECT count(*) FROM players WHERE NOT is_bot))
$$;

CREATE OR REPLACE FUNCTION cf_stress_seed(p_count int) RETURNS int
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE
  have int := (SELECT count(*) FROM players WHERE home_realm_id = 'stress-1');
  i int; k int; a_idx int; v_id uuid; v_lvl int; v_t jsonb; v_all uuid; x int; y int; v_bx int; v_by int; tries int; n int := 0;
  styles text[] := ARRAY['RAIDER', 'TURTLE', 'BUILDER'];
BEGIN
  FOR i IN have + 1 .. have + p_count LOOP
    a_idx := (i - 1) / 30;                         -- 30 per alliance (alliances.member_count <= 30)
    -- alliance blocks on a 5 x 4 grid of 60 x 75 tiles
    v_bx := 10 + (a_idx % 5) * 56; v_by := 10 + ((a_idx / 5) % 4) * 70;
    SELECT id INTO v_all FROM alliances WHERE realm_id = 'stress-1' AND tag = 'S' || lpad(a_idx::text, 2, '0');
    x := NULL; tries := 0;
    WHILE x IS NULL AND tries < 60 LOOP
      tries := tries + 1;
      k := v_bx + floor(random() * 50)::int; y := v_by + floor(random() * 62)::int;
      IF k BETWEEN 6 AND 293 AND y BETWEEN 6 AND 293 AND cf_foot_land('stress-1', k, y, 2)
         AND NOT EXISTS (SELECT 1 FROM players WHERE home_realm_id = 'stress-1' AND abs(pos_x / 14 - k) < 3 AND abs(pos_y / 14 - y) < 3) THEN
        x := k;
      END IF;
    END LOOP;
    IF x IS NULL THEN   -- block is full or water: anywhere free
      SELECT px / 14, py / 14 INTO x, y FROM cf_random_castle_spot('stress-1');
    END IF;
    v_id := gen_random_uuid(); v_lvl := 6 + floor(random() * 10)::int; v_t := cf_bot_troop_target(v_lvl);
    INSERT INTO players (id, username, home_realm_id, pos_x, pos_y, food, timber, stone, gold, keep_level, barracks_level, stables_level,
                         archery_level, siege_level, alliance_hall_level, farm_level, lumber_level, quarry_level, mint_level, waygate_level,
                         infantry, cavalry, archers, siege, honor, is_bot, bot_style, bot_keep_cap, bot_next_at)
    VALUES (v_id, 'Stress Bot ' || lpad(i::text, 4, '0'), 'stress-1', x * 14 + 7, y * 14 + 7, 200000, 200000, 150000, 100000,
            v_lvl, v_lvl, v_lvl, v_lvl, v_lvl, v_lvl, v_lvl, v_lvl, v_lvl, v_lvl, GREATEST(v_lvl - 2, 1),
            cf_tq(v_t, 'infantry'), cf_tq(v_t, 'cavalry'), cf_tq(v_t, 'archers'), cf_tq(v_t, 'siege'), v_lvl * 300,
            true, styles[1 + i % 3], v_lvl, 'infinity');
    UPDATE players SET shield_until = NULL, starter_shield_until = NULL WHERE id = v_id;
    IF v_all IS NULL THEN
      INSERT INTO alliances (realm_id, name, tag, motto, crest_color, leader_id, open_join)
      VALUES ('stress-1', 'Stress Legion ' || a_idx, 'S' || lpad(a_idx::text, 2, '0'), 'Load test.', 'CRIMSON', v_id, false)
      RETURNING id INTO v_all;
      UPDATE players SET alliance_id = v_all, alliance_role = 'LEADER' WHERE id = v_id;
    ELSE
      UPDATE players SET alliance_id = v_all, alliance_role = 'MEMBER' WHERE id = v_id;
    END IF;
    n := n + 1;
  END LOOP;
  RETURN n;
END $$;

DROP FUNCTION IF EXISTS cf_stress_war(int);
CREATE OR REPLACE FUNCTION cf_stress_war(p_n int, p_x int DEFAULT NULL, p_y int DEFAULT NULL) RETURNS jsonb
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE b players; v_target text; sent int := 0; failed int := 0; t0 timestamptz := clock_timestamp(); r record;
BEGIN
  -- never wait on a castle that's in a battle (no deadlocks with the resolver); one row at a time
  FOR r IN SELECT id FROM players WHERE home_realm_id = 'stress-1' ORDER BY random() LIMIT p_n LOOP
    PERFORM 1 FROM players WHERE id = r.id FOR UPDATE SKIP LOCKED;
    CONTINUE WHEN NOT FOUND;
    PERFORM cf_accrue_player(r.id);
  END LOOP;
  -- walls repaired, fires out, no shields, troops topped up (castles never driven off mid-test)
  UPDATE players SET wall_hp_cur = NULL, fire_until = NULL, shield_until = NULL, starter_shield_until = NULL,
         infantry = GREATEST(infantry, cf_tq(cf_bot_troop_target(keep_level), 'infantry')),
         cavalry  = GREATEST(cavalry,  cf_tq(cf_bot_troop_target(keep_level), 'cavalry')),
         archers  = GREATEST(archers,  cf_tq(cf_bot_troop_target(keep_level), 'archers')),
         siege    = GREATEST(siege,    cf_tq(cf_bot_troop_target(keep_level), 'siege'))
   WHERE id IN (SELECT id FROM players WHERE home_realm_id = 'stress-1'
                  AND (wall_hp_cur IS NOT NULL OR fire_until IS NOT NULL OR shield_until > now() OR starter_shield_until > now()
                       OR infantry + cavalry + archers + siege < cf_unit_count(cf_bot_troop_target(keep_level)) * 0.5)
                ORDER BY id FOR UPDATE SKIP LOCKED);
  -- optional focus: attackers within 40 squares of (p_x, p_y), so a watcher there sees the fighting
  FOR b IN SELECT * FROM players p WHERE home_realm_id = 'stress-1'
             AND (p_x IS NULL OR (abs(p.pos_x / 14 - p_x) <= 40 AND abs(p.pos_y / 14 - p_y) <= 40))
             AND (SELECT count(*) FROM marches m WHERE m.player_id = p.id AND m.status IN ('MARCHING', 'ARRIVED', 'RETURNING')) < 2
           ORDER BY random() LIMIT p_n LOOP
    SELECT e.id::text INTO v_target FROM players e
     WHERE e.home_realm_id = 'stress-1' AND e.alliance_id IS DISTINCT FROM b.alliance_id
     ORDER BY abs(e.pos_x - b.pos_x) + abs(e.pos_y - b.pos_y) + random() * 1400 LIMIT 1;
    IF v_target IS NULL THEN CONTINUE; END IF;
    IF cf_bot_dispatch(b.id, 'RAID', 'KINGDOM', v_target, 0.5) THEN sent := sent + 1; ELSE failed := failed + 1; END IF;
  END LOOP;
  RETURN jsonb_build_object('sent', sent, 'failed', failed, 'ms', round(extract(epoch FROM clock_timestamp() - t0) * 1000));
END $$;

REVOKE ALL ON FUNCTION cf_stress_seed(int), cf_stress_war(int, int, int) FROM PUBLIC, anon, authenticated;

-- ===== cleanup (run when done) =====
-- SELECT cron.unschedule('stress-war');
-- DELETE FROM battle_logs WHERE realm_id = 'stress-1';
-- DELETE FROM marches WHERE realm_id = 'stress-1';
-- UPDATE alliances SET leader_id = NULL WHERE realm_id = 'stress-1';   (if leader_id is NOT NULL-constrained, delete players first)
-- DELETE FROM players WHERE home_realm_id = 'stress-1';
-- DELETE FROM alliances WHERE realm_id = 'stress-1';
-- DELETE FROM realms WHERE id = 'stress-1';
-- DROP FUNCTION cf_stress_seed(int), cf_stress_war(int, int, int);
-- policy and bot_leaderboard filters can stay (harmless once stress-1 is gone)
