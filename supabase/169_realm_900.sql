-- ===== 169: the realm is nine times bigger (900 x 900 map squares) =====
-- Every realm grows from 4,200 x 4,200 units to 12,600 x 12,600: 900 x 900 map squares (was 300 x 300) and a
-- 5,400 x 5,400 tile grid (was 1,800), centre tile (2700, 2700). Same method as part 96 (which went 100 -> 300):
--  * every stored position moves to the same place on the bigger map (square s -> square 3s + 1), once;
--  * the Sovereign Citadel, its 4 turrets, the Black Soil and the wyrm keep their size and move to the new centre
--    (+300 squares), so the throne complex stays whole;
--  * zones scale with the map (zone 4 0-360 tiles, 3 360-990, 2 990-1800, 1 beyond);
--  * the land masks are read at a third of the scale (realm 1's 300 x 300 mask, realms 2-3, the old 100 x 100 one);
--  * the 6-square sea edge becomes 18 squares (the old edge, read at the new scale);
--  * marches move twice as fast per tile, so crossing the realm takes 1.5x as long as today;
--  * monsters and resource tiles x4, rally bosses x2 (not x9: the database stays light);
--  * Closed realms (except the stress realm) stop spawning;
--  * map_spawns_box: the app loads monsters and tiles around the view, not the whole realm.
-- Sizes stay the same (a castle is still 2 x 2 squares), so there is nine times the room.

CREATE TABLE IF NOT EXISTS cf_flags (key text PRIMARY KEY, set_at timestamptz NOT NULL DEFAULT now());

-- the old limits stopped at 5,000 units
ALTER TABLE realms DROP CONSTRAINT IF EXISTS realms_map_width_check, DROP CONSTRAINT IF EXISTS realms_map_height_check;
ALTER TABLE realms ADD CONSTRAINT realms_map_width_check CHECK (map_width BETWEEN 100 AND 20000),
                   ADD CONSTRAINT realms_map_height_check CHECK (map_height BETWEEN 100 AND 20000);
ALTER TABLE players DROP CONSTRAINT IF EXISTS players_pos_x_check, DROP CONSTRAINT IF EXISTS players_pos_y_check;
ALTER TABLE players ADD CONSTRAINT players_pos_x_check CHECK (pos_x BETWEEN 0 AND 12599),
                    ADD CONSTRAINT players_pos_y_check CHECK (pos_y BETWEEN 0 AND 12599);

-- ---------- 169a: functions (patched in place from their live definitions; every pattern must be found) ----------
DO $patch$
DECLARE
  r record; f record; d text; o text; hits int; miss text := '';
BEGIN
  CREATE TEMP TABLE _p (fn text, old text, new text, n int DEFAULT 0) ON COMMIT DROP;
  INSERT INTO _p (fn, old, new) VALUES
    ('cf_is_land', 'x < 6 OR y < 6 OR x > 293 OR y > 293', 'x < 18 OR y < 18 OR x > 881 OR y > 881'),
    ('cf_is_land', 'mx int := x / 3; my int := y / 3', 'mx int := x / 9; my int := y / 9'),
    ('cf_is_land', 'idx := y * 300 + x;', 'idx := (y / 3) * 300 + x / 3;   -- part 169: the 300 x 300 mask covers 900 x 900'),
    ('cf_random_castle_spot', '18 + floor(random() * 264)', '54 + floor(random() * 792)'),
    ('cf_random_castle_spot', '12 + floor(random() * 276)', '36 + floor(random() * 828)'),
    ('cf_random_castle_spot', 'px := 2100; py := 2100;', 'px := 6300; py := 6300;'),
    ('cf_spawn_spot', 'WHEN 3 THEN 120 WHEN 2 THEN 330 ELSE 601', 'WHEN 3 THEN 360 WHEN 2 THEN 990 ELSE 1801'),
    ('cf_spawn_spot', 'WHEN 4 THEN 119.5 WHEN 3 THEN 329.5 WHEN 2 THEN 600 ELSE 1260', 'WHEN 4 THEN 359.5 WHEN 3 THEN 989.5 WHEN 2 THEN 1800 ELSE 3780'),
    ('cf_spawn_spot', 'x := round(900 + r * cos(a)); y := round(900 + r * sin(a));', 'x := round(2700 + r * cos(a)); y := round(2700 + r * sin(a));'),
    ('cf_spawn_spot', 'x < 18 OR y < 18 OR x > 1781 OR y > 1781', 'x < 108 OR y < 108 OR x > 5291 OR y > 5291'),
    ('cf_zone', 'WHEN d < 120 THEN 4 WHEN d < 330 THEN 3 WHEN d <= 600 THEN 2', 'WHEN d < 360 THEN 4 WHEN d < 990 THEN 3 WHEN d <= 1800 THEN 2'),
    ('cf_zone', 'power(gx - 900, 2) + power(gy - 900, 2)', 'power(gx - 2700, 2) + power(gy - 2700, 2)'),
    ('cf_in_black_soil', 'x BETWEEN 1918 AND 2323 AND y BETWEEN 1918 AND 2323', 'x BETWEEN 6118 AND 6523 AND y BETWEEN 6118 AND 6523'),
    ('cf_travel_seconds', '/ (240 *', '/ (480 *'),
    ('scout_castle', '/ (900 *', '/ (1800 *'),
    ('cf_castle_spot_near', 'sx < 6 OR sy < 6 OR sx > 293 OR sy > 293', 'sx < 18 OR sy < 18 OR sx > 881 OR sy > 881'),
    ('cf_castle_spot_outer', '6 + floor(random() * 288)', '18 + floor(random() * 864)'),
    ('found_stronghold', 'p_x NOT BETWEEN 9 AND 290 OR p_y NOT BETWEEN 9 AND 290', 'p_x NOT BETWEEN 18 AND 881 OR p_y NOT BETWEEN 18 AND 881'),
    ('send_expedition', 'p_x NOT BETWEEN 9 AND 290 OR p_y NOT BETWEEN 9 AND 290', 'p_x NOT BETWEEN 18 AND 881 OR p_y NOT BETWEEN 18 AND 881'),
    ('send_teleport_invite', 'p_x NOT BETWEEN 6 AND 293 OR p_y NOT BETWEEN 6 AND 293', 'p_x NOT BETWEEN 18 AND 881 OR p_y NOT BETWEEN 18 AND 881'),
    ('plant_banner', 'sx NOT BETWEEN 2 AND 297 OR sy NOT BETWEEN 2 AND 297', 'sx NOT BETWEEN 18 AND 881 OR sy NOT BETWEEN 18 AND 881'),
    ('cf_share_card', 'BETWEEN 0 AND 299', 'BETWEEN 0 AND 899'),
    ('cf_stress_seed', 'k BETWEEN 6 AND 293 AND y BETWEEN 6 AND 293', 'k BETWEEN 18 AND 881 AND y BETWEEN 18 AND 881'),
    ('cf_spawn_tick', 'FOR rl IN SELECT id FROM realms LOOP', 'FOR rl IN SELECT id FROM realms WHERE status <> ''CLOSED'' OR id LIKE ''stress-%'' LOOP   -- part 169'),
    ('cf_spawn_tick', '(ARRAY[210, 150, 90, 36])', '(ARRAY[840, 600, 360, 144])'),
    ('cf_spawn_tick', '(ARRAY[180, 135, 75, 30])', '(ARRAY[720, 540, 300, 120])'),
    ('cf_spawn_tick', 'WHEN 1 THEN ARRAY[1, 1, 1, 1] WHEN 2 THEN ARRAY[1, 1, 2, 2, 2, 2] WHEN 3 THEN ARRAY[3, 3, 3, 3, 4, 4] ELSE ARRAY[4, 4, 5, 5] END',
                      'WHEN 1 THEN ARRAY[1, 1, 1, 1, 1, 1, 1, 1] WHEN 2 THEN ARRAY[1, 1, 1, 1, 2, 2, 2, 2, 2, 2, 2, 2] WHEN 3 THEN ARRAY[3, 3, 3, 3, 3, 3, 3, 3, 4, 4, 4, 4] ELSE ARRAY[4, 4, 4, 4, 5, 5, 5, 5] END'),
    ('cf_spawn_wyrm', 'cx := coalesce(cx, 151); cy := coalesce(cy, 141);', 'cx := coalesce(cx, 451); cy := coalesce(cy, 441);');

  FOR f IN SELECT DISTINCT p.oid, p.proname FROM pg_proc p JOIN _p ON _p.fn = p.proname
            WHERE p.pronamespace = 'public'::regnamespace LOOP
    d := pg_get_functiondef(f.oid); o := d;
    FOR r IN SELECT * FROM _p WHERE fn = f.proname LOOP
      IF position(r.old IN d) > 0 THEN
        d := replace(d, r.old, r.new);
        UPDATE _p SET n = n + 1 WHERE fn = r.fn AND old = r.old;
      END IF;
    END LOOP;
    IF d <> o THEN EXECUTE d; END IF;
  END LOOP;
  SELECT string_agg(fn || ': ' || left(old, 40), E'\n') INTO miss FROM _p WHERE n = 0;
  IF miss IS NOT NULL THEN RAISE EXCEPTION 'part 169: patterns not found (already applied?):%', E'\n' || miss; END IF;
END $patch$;

-- ---------- 169b: everything on the map moves to the same place on the bigger map (once) ----------
CREATE OR REPLACE FUNCTION cf_x3_units(v int) RETURNS int LANGUAGE sql IMMUTABLE AS $$
  SELECT ((v / 14) * 3 + 1) * 14 + 7   -- the centre of square 3s + 1
$$;
CREATE OR REPLACE FUNCTION cf_x3_tile(v int) RETURNS int LANGUAGE sql IMMUTABLE AS $$
  SELECT ((v / 6) * 3 + 1) * 6 + 3     -- the centre tile of square 3s + 1
$$;

DO $do$
DECLARE throne text[];
BEGIN
  IF EXISTS (SELECT 1 FROM cf_flags WHERE key = 'realm_x9') THEN RETURN; END IF;
  SELECT coalesce(array_agg(id), '{}') INTO throne FROM landmarks WHERE kind IN ('CITADEL', 'TURRET');

  UPDATE realms SET map_width = 12600, map_height = 12600;
  UPDATE players SET pos_x = cf_x3_units(pos_x), pos_y = cf_x3_units(pos_y);
  UPDATE strongholds SET pos_x = cf_x3_units(pos_x), pos_y = cf_x3_units(pos_y);
  UPDATE camps SET pos_x = cf_x3_units(pos_x), pos_y = cf_x3_units(pos_y);
  UPDATE scout_missions SET start_x = cf_x3_units(start_x), start_y = cf_x3_units(start_y);
  -- marches and rallies on the throne complex move with it (+300 squares); everything else scales
  UPDATE marches SET start_x = cf_x3_units(start_x), start_y = cf_x3_units(start_y),
         target_x = CASE WHEN target_id = ANY (throne) THEN target_x + 4200 ELSE cf_x3_units(target_x) END,
         target_y = CASE WHEN target_id = ANY (throne) THEN target_y + 4200 ELSE cf_x3_units(target_y) END;
  UPDATE rallies SET
         target_x = CASE WHEN target_id = ANY (throne) THEN target_x + 4200 ELSE cf_x3_units(target_x) END,
         target_y = CASE WHEN target_id = ANY (throne) THEN target_y + 4200 ELSE cf_x3_units(target_y) END;
  UPDATE world_spawns SET grid_x = cf_x3_tile(grid_x), grid_y = cf_x3_tile(grid_y);
  UPDATE world_spawns SET pos_x = cf_units_of(grid_x), pos_y = cf_units_of(grid_y);
  UPDATE alliance_banners SET gx = cf_x3_tile(gx), gy = cf_x3_tile(gy);
  UPDATE world_nodes SET map_x = map_x * 3 + 1, map_y = map_y * 3 + 1;
  UPDATE landmarks SET map_x = map_x + 300, map_y = map_y + 300 WHERE kind IN ('CITADEL', 'TURRET');
  UPDATE landmarks SET map_x = map_x * 3 + 1, map_y = map_y * 3 + 1 WHERE kind NOT IN ('CITADEL', 'TURRET');
  UPDATE dragons SET map_x = map_x * 3 + 1, map_y = map_y * 3 + 1;
  UPDATE wyrms SET map_x = map_x + 300, map_y = map_y + 300;
  UPDATE teleport_invites SET sq_x = sq_x * 3 + 1, sq_y = sq_y * 3 + 1;
  INSERT INTO cf_flags (key) VALUES ('realm_x9');

  PERFORM cf_system_mail(id, 'The realm has grown',
    'The realm is now nine times larger. Your castle, your alliance and everything on the map kept its place '
    || 'relative to everyone else; you now stand at X:' || (pos_x / 14) || ' Y:' || (pos_y / 14) || '. '
    || 'Marches move faster across the open land, but long trips take a little longer than before. '
    || 'Update the game to see the new map.')
    FROM players WHERE NOT is_bot;
END $do$;
ALTER TABLE realms ALTER COLUMN map_width SET DEFAULT 12600, ALTER COLUMN map_height SET DEFAULT 12600;
REVOKE ALL ON FUNCTION cf_x3_units(int), cf_x3_tile(int) FROM PUBLIC, anon, authenticated;

-- ---------- 169c: the app loads monsters and resource tiles around the view (area of interest) ----------
-- Like map_spawns_since, but only spawns inside the box (units) plus every rally boss (the realm overview shows them).
CREATE OR REPLACE FUNCTION map_spawns_box(p_realm text, p_since timestamptz, p_x0 int, p_y0 int, p_x1 int, p_y1 int)
RETURNS jsonb LANGUAGE plpgsql STABLE SECURITY DEFINER SET search_path = public AS $$
DECLARE t timestamptz := clock_timestamp() - interval '2 seconds'; full_ boolean := p_since IS NULL OR p_since < now() - interval '1 hour';
BEGIN
  RETURN jsonb_build_object('now', t, 'full', full_,
    'rows', coalesce((SELECT jsonb_agg(to_jsonb(w) - 'changed_at') FROM world_spawns w
                       WHERE w.realm_id = p_realm AND (full_ OR w.changed_at > p_since)
                         AND (w.kind = 'BOSS' OR (w.pos_x BETWEEN p_x0 AND p_x1 AND w.pos_y BETWEEN p_y0 AND p_y1))), '[]'::jsonb),
    'gone', CASE WHEN full_ THEN '[]'::jsonb ELSE coalesce((SELECT jsonb_agg(g.id) FROM map_gone g
                       WHERE g.kind = 'SPAWN' AND g.realm_id = p_realm AND g.gone_at > p_since), '[]'::jsonb) END);
END $$;
REVOKE ALL ON FUNCTION map_spawns_box(text, timestamptz, int, int, int, int) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION map_spawns_box(text, timestamptz, int, int, int, int) TO authenticated;
CREATE INDEX IF NOT EXISTS world_spawns_realm_pos ON world_spawns (realm_id, pos_x, pos_y);
