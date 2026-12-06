-- ===== 170: districts, walls and gates (district Step 1) =====
-- Every 900 x 900 realm is split into 5 districts:
--   1 Northwatch (north-west)  2 Frostcrag (north-east)  3 Duskmarsh (south-west)  4 Sunspire (south-east)
--   5 The Crownlands: squares 300-599 x 300-599 in the middle, with the Realm Throne (the Sovereign Citadel).
-- The 4 outer districts are L-shapes split by the lines x = 450 and y = 450 around the Crownlands.
-- Walls: 3-square bands on every border (nothing is built or spawns there). Marches cross a wall only at a gate:
--   4 Border Gates between neighbours and 4 Imperial Gates into the Crownlands (one per district, in a pinwheel).
-- A march's travel time follows the route through the gates (cf_route_units). A route only uses gates that are
-- OPEN, or HELD by the marching lord's alliance; admins ignore gates. Until the District War engine launches a realm
-- (Step 3), every gate is OPEN: borders cost travel time but never block.
-- Castles, landmarks and spawns standing on the new walls, gates or district capital sites move to open ground in
-- their own district.
-- When a realm's district war has launched (realm_war_state.launched_at set): random teleports stay in your district,
-- and a precise teleport into another district needs a route there.

-- ---------- geometry (pure arithmetic, same for every realm) ----------
CREATE OR REPLACE FUNCTION cf_district_slot(x int, y int) RETURNS int
LANGUAGE sql IMMUTABLE AS $$
  SELECT CASE WHEN x BETWEEN 300 AND 599 AND y BETWEEN 300 AND 599 THEN 5
              WHEN y < 450 THEN CASE WHEN x < 450 THEN 1 ELSE 2 END
              ELSE CASE WHEN x < 450 THEN 3 ELSE 4 END END
$$;

-- gate centres (squares): slot pairs and level
CREATE OR REPLACE FUNCTION cf_gate_defs() RETURNS TABLE (code text, a int, b int, lvl int, cx int, cy int, name text)
LANGUAGE sql IMMUTABLE AS $$
  VALUES ('g12', 1, 2, 1, 450, 150, 'Northwatch-Frostcrag Gate'),
         ('g24', 2, 4, 1, 750, 450, 'Frostcrag-Sunspire Gate'),
         ('g34', 3, 4, 1, 450, 750, 'Duskmarsh-Sunspire Gate'),
         ('g13', 1, 3, 1, 150, 450, 'Northwatch-Duskmarsh Gate'),
         ('i1', 1, 5, 2, 375, 300, 'Northwatch Imperial Gate'),
         ('i2', 2, 5, 2, 600, 375, 'Frostcrag Imperial Gate'),
         ('i4', 4, 5, 2, 525, 600, 'Sunspire Imperial Gate'),
         ('i3', 3, 5, 2, 300, 525, 'Duskmarsh Imperial Gate')
$$;

-- capital sites (squares): a Keep in each district's outer half, a Grand Fortress by its Imperial Gate
CREATE OR REPLACE FUNCTION cf_capital_defs() RETURNS TABLE (code text, slot int, kind text, cx int, cy int, name text)
LANGUAGE sql IMMUTABLE AS $$
  VALUES ('k1', 1, 'KEEP', 180, 180, 'Northwatch Keep'), ('k2', 2, 'KEEP', 720, 180, 'Frostcrag Keep'),
         ('k3', 3, 'KEEP', 180, 720, 'Duskmarsh Keep'),  ('k4', 4, 'KEEP', 720, 720, 'Sunspire Keep'),
         ('f1', 1, 'GRAND_FORTRESS', 375, 268, 'Northwatch Grand Fortress'),
         ('f2', 2, 'GRAND_FORTRESS', 632, 375, 'Frostcrag Grand Fortress'),
         ('f4', 4, 'GRAND_FORTRESS', 545, 632, 'Sunspire Grand Fortress'),
         ('f3', 3, 'GRAND_FORTRESS', 268, 525, 'Duskmarsh Grand Fortress')
$$;

-- walls: the x = 450 / y = 450 lines outside the Crownlands, and the Crownlands' edge (3 squares wide)
CREATE OR REPLACE FUNCTION cf_on_wall(x int, y int) RETURNS boolean
LANGUAGE sql IMMUTABLE AS $$
  SELECT (x BETWEEN 449 AND 451 AND (y < 302 OR y > 597))
      OR (y BETWEEN 449 AND 451 AND (x < 302 OR x > 597))
      OR ((x BETWEEN 299 AND 301 OR x BETWEEN 598 AND 600) AND y BETWEEN 299 AND 600)
      OR ((y BETWEEN 299 AND 301 OR y BETWEEN 598 AND 600) AND x BETWEEN 299 AND 600)
$$;

-- nothing is built or spawns on a wall, a gate (4 x 4) or a capital site (5 x 5)
CREATE OR REPLACE FUNCTION cf_reserved_square(x int, y int) RETURNS boolean
LANGUAGE sql IMMUTABLE AS $$
  SELECT cf_on_wall(x, y)
      OR EXISTS (SELECT 1 FROM cf_gate_defs() g WHERE x BETWEEN g.cx - 2 AND g.cx + 1 AND y BETWEEN g.cy - 2 AND g.cy + 1)
      OR EXISTS (SELECT 1 FROM cf_capital_defs() c WHERE x BETWEEN c.cx - 2 AND c.cx + 2 AND y BETWEEN c.cy - 2 AND c.cy + 2)
$$;

-- ---------- tables ----------
CREATE TABLE IF NOT EXISTS districts (
  id text PRIMARY KEY,                       -- 'realm-1:d1'
  realm_id text NOT NULL REFERENCES realms(id) ON DELETE CASCADE,
  slot int NOT NULL CHECK (slot BETWEEN 1 AND 5),
  name text NOT NULL,
  kind text NOT NULL CHECK (kind IN ('OUTER', 'CORE')),
  cap int NOT NULL,
  ruler_alliance_id uuid REFERENCES alliances(id) ON DELETE SET NULL,
  ruled_since timestamptz,
  UNIQUE (realm_id, slot)
);
CREATE TABLE IF NOT EXISTS border_gates (
  id text PRIMARY KEY,                       -- 'realm-1:g12'
  realm_id text NOT NULL REFERENCES realms(id) ON DELETE CASCADE,
  code text NOT NULL,
  a_slot int NOT NULL, b_slot int NOT NULL,
  level int NOT NULL CHECK (level IN (1, 2)),
  gx int NOT NULL, gy int NOT NULL,          -- centre square
  name text NOT NULL,
  state text NOT NULL DEFAULT 'OPEN' CHECK (state IN ('SEALED', 'OPEN', 'HELD')),
  holder_alliance_id uuid REFERENCES alliances(id) ON DELETE SET NULL,
  guardian_power bigint NOT NULL DEFAULT 0,
  peace_until timestamptz,
  UNIQUE (realm_id, code)
);
CREATE TABLE IF NOT EXISTS district_capitals (
  id text PRIMARY KEY,                       -- 'realm-1:k1'
  realm_id text NOT NULL REFERENCES realms(id) ON DELETE CASCADE,
  slot int NOT NULL,
  kind text NOT NULL CHECK (kind IN ('KEEP', 'GRAND_FORTRESS', 'THRONE')),
  gx int NOT NULL, gy int NOT NULL,
  name text NOT NULL,
  holder_alliance_id uuid REFERENCES alliances(id) ON DELETE SET NULL,
  guardian_power bigint NOT NULL DEFAULT 0,
  landmark_id text                           -- THRONE: the realm's Citadel landmark
);
CREATE TABLE IF NOT EXISTS realm_war_state (
  realm_id text PRIMARY KEY REFERENCES realms(id) ON DELETE CASCADE,
  phase text NOT NULL DEFAULT 'PREVIEW' CHECK (phase IN ('PREVIEW', 'SEALED', 'BORDER_WARS', 'CROWNLANDS')),
  phase_started_at timestamptz NOT NULL DEFAULT now(),
  launched_at timestamptz,                   -- NULL until the District War engine (Step 3) launches the realm
  in_realm_war boolean NOT NULL DEFAULT false,
  realm_war_id uuid
);
ALTER TABLE districts ENABLE ROW LEVEL SECURITY;
ALTER TABLE border_gates ENABLE ROW LEVEL SECURITY;
ALTER TABLE district_capitals ENABLE ROW LEVEL SECURITY;
ALTER TABLE realm_war_state ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS "read districts" ON districts;
CREATE POLICY "read districts" ON districts FOR SELECT TO authenticated USING (cf_realm_visible(realm_id));
DROP POLICY IF EXISTS "read gates" ON border_gates;
CREATE POLICY "read gates" ON border_gates FOR SELECT TO authenticated USING (cf_realm_visible(realm_id));
DROP POLICY IF EXISTS "read capitals" ON district_capitals;
CREATE POLICY "read capitals" ON district_capitals FOR SELECT TO authenticated USING (cf_realm_visible(realm_id));
DROP POLICY IF EXISTS "read war state" ON realm_war_state;
CREATE POLICY "read war state" ON realm_war_state FOR SELECT TO authenticated USING (cf_realm_visible(realm_id));
REVOKE INSERT, UPDATE, DELETE ON districts, border_gates, district_capitals, realm_war_state FROM anon, authenticated;

-- seed one realm (idempotent)
CREATE OR REPLACE FUNCTION cf_seed_districts(p_realm text) RETURNS void
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
BEGIN
  INSERT INTO districts (id, realm_id, slot, name, kind, cap)
  SELECT p_realm || ':d' || s, p_realm, s, n, CASE WHEN s = 5 THEN 'CORE' ELSE 'OUTER' END, CASE WHEN s = 5 THEN 50 ELSE 150 END
    FROM (VALUES (1, 'Northwatch'), (2, 'Frostcrag'), (3, 'Duskmarsh'), (4, 'Sunspire'), (5, 'The Crownlands')) v(s, n)
  ON CONFLICT (id) DO NOTHING;
  INSERT INTO border_gates (id, realm_id, code, a_slot, b_slot, level, gx, gy, name, guardian_power)
  SELECT p_realm || ':' || g.code, p_realm, g.code, g.a, g.b, g.lvl, g.cx, g.cy, g.name, CASE g.lvl WHEN 1 THEN 400000 ELSE 1200000 END
    FROM cf_gate_defs() g
  ON CONFLICT (id) DO NOTHING;
  INSERT INTO district_capitals (id, realm_id, slot, kind, gx, gy, name, guardian_power)
  SELECT p_realm || ':' || c.code, p_realm, c.slot, c.kind, c.cx, c.cy, c.name, CASE c.kind WHEN 'KEEP' THEN 300000 ELSE 800000 END
    FROM cf_capital_defs() c
  ON CONFLICT (id) DO NOTHING;
  INSERT INTO district_capitals (id, realm_id, slot, kind, gx, gy, name, landmark_id)
  SELECT p_realm || ':throne', p_realm, 5, 'THRONE', l.map_x, l.map_y, 'Realm Throne', l.id
    FROM landmarks l WHERE l.realm_id = p_realm AND l.kind = 'CITADEL'
  ON CONFLICT (id) DO NOTHING;
  INSERT INTO realm_war_state (realm_id) VALUES (p_realm) ON CONFLICT (realm_id) DO NOTHING;
END $$;

CREATE OR REPLACE FUNCTION cf_seed_districts_trg() RETURNS trigger
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
BEGIN PERFORM cf_seed_districts(NEW.id); RETURN NULL; END $$;
DROP TRIGGER IF EXISTS cf_seed_districts ON realms;
CREATE TRIGGER cf_seed_districts AFTER INSERT ON realms FOR EACH ROW EXECUTE FUNCTION cf_seed_districts_trg();

SELECT cf_seed_districts(id) FROM realms;

-- ---------- land: walls, gates and capital sites are not buildable ----------
DO $patch$
DECLARE d text := pg_get_functiondef('cf_is_land(text,integer,integer)'::regprocedure);
BEGIN
  IF position('cf_reserved_square' IN d) = 0 THEN
    d := replace(d, 'x > 881 OR y > 881 THEN RETURN false; END IF;',
                    'x > 881 OR y > 881 THEN RETURN false; END IF;
  IF cf_reserved_square(x, y) THEN RETURN false; END IF;   -- part 170: walls, gates, capital sites');
    IF position('cf_reserved_square' IN d) = 0 THEN RAISE EXCEPTION 'part 170: cf_is_land pattern not found'; END IF;
    EXECUTE d;
  END IF;
END $patch$;

-- ---------- routing ----------
-- Shortest distance (units) from (x1, y1) to (x2, y2) through gates the alliance may pass; NULL = no way through.
CREATE OR REPLACE FUNCTION cf_route_units(p_realm text, p_alliance uuid, p_admin boolean, x1 int, y1 int, x2 int, y2 int)
RETURNS numeric LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public AS $$
  WITH RECURSIVE g AS (
    SELECT code, a_slot, b_slot, gx * 14 + 7 AS cx, gy * 14 + 7 AS cy FROM border_gates
     WHERE realm_id = p_realm AND (p_admin OR state = 'OPEN' OR (state = 'HELD' AND holder_alliance_id = p_alliance))
  ), walk (slot, px, py, dist, used, depth) AS (
    SELECT cf_district_slot(x1 / 14, y1 / 14), x1::numeric, y1::numeric, 0::numeric, ARRAY[]::text[], 0
    UNION ALL
    SELECT CASE WHEN g.a_slot = w.slot THEN g.b_slot ELSE g.a_slot END, g.cx::numeric, g.cy::numeric,
           w.dist + sqrt(power(g.cx - w.px, 2) + power(g.cy - w.py, 2)), w.used || g.code, w.depth + 1
      FROM walk w JOIN g ON (g.a_slot = w.slot OR g.b_slot = w.slot) AND NOT (g.code = ANY (w.used))
     WHERE w.depth < 4 AND w.slot <> cf_district_slot(x2 / 14, y2 / 14)
  )
  SELECT min(dist + sqrt(power(x2 - px, 2) + power(y2 - py, 2))) FROM walk WHERE slot = cf_district_slot(x2 / 14, y2 / 14)
$$;

-- The gate a lord would need to capture to reach (x2, y2): the first closed gate out of their district toward it.
CREATE OR REPLACE FUNCTION cf_route_blocker(p_realm text, x1 int, y1 int, x2 int, y2 int) RETURNS text
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public AS $$
  SELECT name FROM border_gates
   WHERE realm_id = p_realm
     AND ((a_slot = cf_district_slot(x1 / 14, y1 / 14) AND b_slot = cf_district_slot(x2 / 14, y2 / 14))
       OR (b_slot = cf_district_slot(x1 / 14, y1 / 14) AND a_slot = cf_district_slot(x2 / 14, y2 / 14)))
   UNION ALL SELECT 'gates out of your district'
   LIMIT 1
$$;

-- Distance a march really covers: straight inside a district, through the gates between districts.
-- The realm is the marching lord's (auth.uid()); server jobs with no lord get the straight line.
CREATE OR REPLACE FUNCTION cf_march_units(x1 int, y1 int, x2 int, y2 int, p_alliance uuid) RETURNS numeric
LANGUAGE plpgsql STABLE SECURITY DEFINER SET search_path = public AS $$
DECLARE v_realm text; v_admin boolean; d numeric; straight numeric := sqrt(power(x2 - x1, 2) + power(y2 - y1, 2));
BEGIN
  IF cf_district_slot(x1 / 14, y1 / 14) = cf_district_slot(x2 / 14, y2 / 14) THEN RETURN straight; END IF;
  SELECT coalesce(p.active_visit_realm_id, p.home_realm_id), EXISTS (SELECT 1 FROM admins a WHERE a.player_id = p.id)
    INTO v_realm, v_admin FROM players p WHERE p.id = auth.uid();
  IF v_realm IS NULL OR NOT EXISTS (SELECT 1 FROM border_gates WHERE realm_id = v_realm) THEN RETURN straight; END IF;
  d := cf_route_units(v_realm, p_alliance, v_admin, x1, y1, x2, y2);
  IF d IS NULL THEN
    RAISE EXCEPTION 'The way is shut. Capture the % first.', cf_route_blocker(v_realm, x1, y1, x2, y2);
  END IF;
  RETURN d;
END $$;

DO $patch$
DECLARE d text := pg_get_functiondef('cf_travel_seconds(integer,integer,integer,integer,uuid)'::regprocedure);
BEGIN
  IF position('cf_march_units' IN d) = 0 THEN
    d := replace(d, 'ceil(sqrt(power(x2 - x1, 2) + power(y2 - y1, 2)) * 3 / 7.0',
                    'ceil(cf_march_units(x1, y1, x2, y2, p_alliance) * 3 / 7.0   /* part 170: through the gates */');
    IF position('cf_march_units' IN d) = 0 THEN RAISE EXCEPTION 'part 170: cf_travel_seconds pattern not found'; END IF;
    EXECUTE d;
  END IF;
END $patch$;

-- ---------- teleports (once a realm's district war has launched) ----------
CREATE OR REPLACE FUNCTION cf_district_launched(p_realm text) RETURNS boolean
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public AS $$
  SELECT coalesce((SELECT launched_at IS NOT NULL FROM realm_war_state WHERE realm_id = p_realm), false)
$$;

-- a random spot in the lord's own district (launched realms), else anywhere as before
CREATE OR REPLACE FUNCTION cf_castle_spot_home_district(me players, OUT x int, OUT y int)
RETURNS record LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE s record; i int; want int := cf_district_slot(me.pos_x / 14, me.pos_y / 14);
BEGIN
  FOR i IN 1..40 LOOP
    s := cf_castle_spot_outer(me.home_realm_id, me.id);
    CONTINUE WHEN s.x IS NULL;
    IF NOT cf_district_launched(me.home_realm_id) OR cf_district_slot(s.x / 14, s.y / 14) = want THEN
      x := s.x; y := s.y; RETURN;
    END IF;
  END LOOP;
END $$;

CREATE OR REPLACE FUNCTION cf_district_teleport_check(me players, p_kind text, x int, y int) RETURNS void
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
BEGIN
  IF x IS NULL OR NOT cf_district_launched(me.home_realm_id) OR cf_is_admin(me.id) THEN RETURN; END IF;
  IF cf_district_slot(x / 14, y / 14) = cf_district_slot(me.pos_x / 14, me.pos_y / 14) THEN RETURN; END IF;
  IF cf_route_units(me.home_realm_id, me.alliance_id, false, me.pos_x, me.pos_y, x, y) IS NULL THEN
    RAISE EXCEPTION 'Your side holds no gate into % yet.', (SELECT name FROM districts WHERE realm_id = me.home_realm_id AND slot = cf_district_slot(x / 14, y / 14));
  END IF;
END $$;

DO $patch$
DECLARE d text := pg_get_functiondef('cf_teleport(players,text,integer,integer)'::regprocedure);
BEGIN
  IF position('cf_district_teleport_check' IN d) = 0 THEN
    d := replace(d, 's := cf_castle_spot_outer(me.home_realm_id, me.id);',
                    's := cf_castle_spot_home_district(me);   -- part 170: stays in your district once wars launch');
    d := replace(d, 'UPDATE players SET pos_x = x, pos_y = y WHERE id = me.id;',
                    'PERFORM cf_district_teleport_check(me, p_kind, x, y);   -- part 170
  UPDATE players SET pos_x = x, pos_y = y WHERE id = me.id;');
    IF position('cf_district_teleport_check' IN d) = 0 OR position('cf_castle_spot_home_district' IN d) = 0 THEN
      RAISE EXCEPTION 'part 170: cf_teleport pattern not found';
    END IF;
    EXECUTE d;
  END IF;
END $patch$;

-- ---------- move what stands on the new walls, gates and capital sites ----------
DO $do$
DECLARE p record; nx int; ny int; i int; moved int := 0; want int;
BEGIN
  IF EXISTS (SELECT 1 FROM cf_flags WHERE key = 'districts_settled') THEN RETURN; END IF;
  FOR p IN SELECT * FROM players
            WHERE cf_reserved_square(pos_x / 14, pos_y / 14) OR cf_reserved_square(pos_x / 14 + 1, pos_y / 14)
               OR cf_reserved_square(pos_x / 14, pos_y / 14 + 1) OR cf_reserved_square(pos_x / 14 + 1, pos_y / 14 + 1) LOOP
    want := cf_district_slot(p.pos_x / 14, p.pos_y / 14);
    IF want = 5 THEN   -- on the Crownlands wall: step out to the outer district on that side
      want := CASE WHEN p.pos_y / 14 < 450 THEN CASE WHEN p.pos_x / 14 < 450 THEN 1 ELSE 2 END
                   ELSE CASE WHEN p.pos_x / 14 < 450 THEN 3 ELSE 4 END END;
    END IF;
    nx := NULL; ny := NULL;
    FOR i IN 1..12 LOOP
      SELECT q.x, q.y INTO nx, ny FROM cf_castle_spot_near(p.home_realm_id, p.id, p.pos_x / 14, p.pos_y / 14, 3, 6 + i * 2) q;
      EXIT WHEN nx IS NOT NULL AND cf_district_slot(nx / 14, ny / 14) = want;
      nx := NULL; ny := NULL;
    END LOOP;
    IF nx IS NULL THEN SELECT q.x, q.y INTO nx, ny FROM cf_castle_spot_outer(p.home_realm_id, p.id) q; END IF;
    CONTINUE WHEN nx IS NULL;
    UPDATE players SET pos_x = nx, pos_y = ny WHERE id = p.id;
    moved := moved + 1;
    IF NOT p.is_bot THEN
      PERFORM cf_system_mail(p.id, 'Your castle moved',
        'The realm is now split into districts by mountain walls and gates. Your castle stood where a wall now rises, '
        || 'so it was moved for free to X:' || (nx / 14) || ' Y:' || (ny / 14) || ' in '
        || (SELECT name FROM districts WHERE realm_id = p.home_realm_id AND slot = cf_district_slot(nx / 14, ny / 14)) || '.');
    END IF;
  END LOOP;
  -- strongholds and camps: nudge them off (rare)
  FOR p IN SELECT * FROM strongholds WHERE cf_reserved_square(pos_x / 14, pos_y / 14) LOOP
    SELECT q.x, q.y INTO nx, ny FROM cf_castle_spot_near(p.home_realm_id, NULL, p.pos_x / 14, p.pos_y / 14, 4, 20) q;
    IF nx IS NOT NULL THEN UPDATE strongholds SET pos_x = nx, pos_y = ny WHERE id = p.id; END IF;
  END LOOP;
  -- monsters and tiles on reserved squares that nobody is using go; the next spawn tick refills elsewhere
  DELETE FROM world_spawns w WHERE cf_reserved_square(w.grid_x / 6, w.grid_y / 6) AND w.gatherer IS NULL
     AND NOT EXISTS (SELECT 1 FROM marches m WHERE m.target_id = w.id::text AND m.status = 'MARCHING');
  INSERT INTO cf_flags (key) VALUES ('districts_settled');
  RAISE NOTICE 'part 170: % castles moved off walls', moved;
END $do$;

-- ---------- reads ----------
-- The district layout of a realm for the app: districts with lords, gates and capitals.
CREATE OR REPLACE FUNCTION realm_layout(p_realm text) RETURNS jsonb
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public AS $$
  SELECT jsonb_build_object(
    'phase', (SELECT phase FROM realm_war_state WHERE realm_id = p_realm),
    'launched', cf_district_launched(p_realm),
    'districts', (SELECT coalesce(jsonb_agg(jsonb_build_object('slot', d.slot, 'name', d.name, 'kind', d.kind, 'cap', d.cap,
                    'lords', (SELECT count(*) FROM players p WHERE p.home_realm_id = p_realm AND NOT p.is_bot AND cf_district_slot(p.pos_x / 14, p.pos_y / 14) = d.slot),
                    'bots', (SELECT count(*) FROM players p WHERE p.home_realm_id = p_realm AND p.is_bot AND cf_district_slot(p.pos_x / 14, p.pos_y / 14) = d.slot),
                    'ruler', (SELECT tag FROM alliances WHERE id = d.ruler_alliance_id)) ORDER BY d.slot), '[]'::jsonb)
                  FROM districts d WHERE d.realm_id = p_realm),
    'gates', (SELECT coalesce(jsonb_agg(jsonb_build_object('code', g.code, 'name', g.name, 'a', g.a_slot, 'b', g.b_slot, 'level', g.level,
                    'x', g.gx, 'y', g.gy, 'state', g.state, 'holder', (SELECT tag FROM alliances WHERE id = g.holder_alliance_id)) ORDER BY g.code), '[]'::jsonb)
              FROM border_gates g WHERE g.realm_id = p_realm),
    'capitals', (SELECT coalesce(jsonb_agg(jsonb_build_object('id', c.id, 'name', c.name, 'kind', c.kind, 'slot', c.slot, 'x', c.gx, 'y', c.gy,
                    'holder', (SELECT tag FROM alliances WHERE id = c.holder_alliance_id)) ORDER BY c.id), '[]'::jsonb)
              FROM district_capitals c WHERE c.realm_id = p_realm))
  WHERE cf_realm_visible(p_realm)
$$;

REVOKE ALL ON FUNCTION cf_seed_districts(text), cf_seed_districts_trg(), cf_route_blocker(text, int, int, int, int),
  cf_castle_spot_home_district(players), cf_district_teleport_check(players, text, int, int) FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION cf_route_units(text, uuid, boolean, int, int, int, int), cf_march_units(int, int, int, int, uuid),
  cf_district_launched(text) FROM PUBLIC, anon;
REVOKE ALL ON FUNCTION realm_layout(text) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION realm_layout(text) TO authenticated;
