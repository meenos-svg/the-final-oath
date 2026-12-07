-- Part 181: alliance territory, part 1 (core rules).
--   * Every alliance building is paid from the Alliance Treasury (citadel_state), never from a member's city.
--     Banners cost Stone + Wood that rises with each banner (20,000 / 10,000, +25% per banner already up);
--     the stronghold is free while the alliance has none. Leaders and officers (R5 / R4) place both.
--   * Claims: banners 15 x 15 squares, the stronghold 21 x 21. A claim stops at district walls: it only covers
--     squares in its own district.
--   * Gates: an alliance holding an OPEN gate (inner gates: open in the Crownlands phase or during a Realm War)
--     claims a 19 x 19 bridge over both sides of the wall, if its supply line reaches the gate. Banners may chain
--     across a wall only through such a gate. Rival alliances can't claim a gate's approach.
--   * Supply lines: connectivity is recomputed (a breadth-first walk from the stronghold) whenever banners,
--     strongholds or gates change. Banners cut off (alliance_banners.connected = false) give no territory bonuses
--     and can't anchor new banners until the line is restored. Banners planted before this part keep their land
--     (trimmed at the wall) but can't anchor new banners past a wall.
--   * Treasury income: hourly from the stronghold (by level), plus 5% of members' gathering on connected land
--     (on top of their haul, not taken from it).

ALTER TABLE alliance_banners ADD COLUMN IF NOT EXISTS connected boolean NOT NULL DEFAULT true;
ALTER TABLE alliance_banners ADD COLUMN IF NOT EXISTS state text NOT NULL DEFAULT 'ACTIVE';
ALTER TABLE border_gates ADD COLUMN IF NOT EXISTS bridge_alliance_id uuid;
ALTER TABLE citadel_state ADD COLUMN IF NOT EXISTS income_at timestamptz NOT NULL DEFAULT now();
-- banners planted before part 181 keep their land (trimmed at the wall) but can't carry a supply line past a wall
ALTER TABLE alliance_banners ADD COLUMN IF NOT EXISTS legacy boolean NOT NULL DEFAULT false;
DO $$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_proc WHERE proname = 'cf_turf_recompute') THEN UPDATE alliance_banners SET legacy = true; END IF;
END $$;

-- ------------------------------------------------------------------ sizes and geometry
CREATE OR REPLACE FUNCTION cf_turf_half(p_kind text) RETURNS int LANGUAGE sql IMMUTABLE AS $$
  SELECT CASE p_kind WHEN 'STRONGHOLD' THEN 10 WHEN 'GATE' THEN 9 ELSE 7 END
$$;

-- squares on a district wall (same as Districts.onWall in the app)
CREATE OR REPLACE FUNCTION cf_on_district_wall(x int, y int) RETURNS boolean LANGUAGE sql IMMUTABLE AS $$
  SELECT (x BETWEEN 449 AND 451 AND (y < 302 OR y > 597)) OR (y BETWEEN 449 AND 451 AND (x < 302 OR x > 597))
      OR ((x BETWEEN 299 AND 301 OR x BETWEEN 598 AND 600) AND y BETWEEN 299 AND 600)
      OR ((y BETWEEN 299 AND 301 OR y BETWEEN 598 AND 600) AND x BETWEEN 299 AND 600)
$$;

-- a gate can bridge territory now: district gates while OPEN; inner (Crownlands) gates while OPEN or in a Realm War
CREATE OR REPLACE FUNCTION cf_gate_bridging(g border_gates) RETURNS boolean LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public AS $$
  SELECT g.state = 'OPEN' OR (g.b_slot = 5 AND coalesce((SELECT in_realm_war FROM realm_war_state w WHERE w.realm_id = g.realm_id), false))
$$;

-- what a new banner would cost (n = banners the alliance already has)
CREATE OR REPLACE FUNCTION cf_banner_cost(n int) RETURNS jsonb LANGUAGE sql IMMUTABLE AS $$
  SELECT jsonb_build_object('food', 0, 'timber', round(10000 * (1 + 0.25 * n))::bigint,
                            'stone', round(20000 * (1 + 0.25 * n))::bigint, 'gold', 0)
$$;

-- ------------------------------------------------------------------ supply lines
-- Breadth-first walk from the alliance's stronghold(s): structures link when their claims touch in the same
-- district; a held, open gate links the structures touching its bridge on either side.
CREATE OR REPLACE FUNCTION cf_turf_recompute(p_alliance uuid) RETURNS void
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
BEGIN
  IF p_alliance IS NULL THEN RETURN; END IF;
  WITH RECURSIVE n AS (
      SELECT 'S' || s.id::text AS id, s.home_realm_id AS realm, floor(s.pos_x / 14.0)::int AS x, floor(s.pos_y / 14.0)::int AS y,
             10 AS h, ARRAY[cf_district_slot(floor(s.pos_x / 14.0)::int, floor(s.pos_y / 14.0)::int)] AS slots, true AS root, false AS gate
        FROM strongholds s WHERE s.alliance_id = p_alliance
      UNION ALL
      SELECT 'B' || b.id::text, b.realm_id, floor(b.gx / 6.0)::int, floor(b.gy / 6.0)::int, 7,
             ARRAY[cf_district_slot(floor(b.gx / 6.0)::int, floor(b.gy / 6.0)::int)], b.legacy, false
        FROM alliance_banners b WHERE b.alliance_id = p_alliance AND b.state = 'ACTIVE'
      UNION ALL
      SELECT 'G' || g.id, g.realm_id, g.gx, g.gy, 9, ARRAY[g.a_slot, g.b_slot], false, true
        FROM border_gates g WHERE g.holder_alliance_id = p_alliance AND cf_gate_bridging(g)
  ), r(id) AS (
      SELECT id FROM n WHERE root
      UNION
      SELECT n2.id FROM r JOIN n n1 ON n1.id = r.id
        JOIN n n2 ON n2.realm = n1.realm AND n2.id <> n1.id AND NOT (n1.gate AND n2.gate) AND n1.slots && n2.slots
                 AND greatest(abs(n1.x - n2.x), abs(n1.y - n2.y)) <= n1.h + n2.h + 1
  )
  , upd AS (
      UPDATE alliance_banners b SET connected = ('B' || b.id::text) IN (SELECT id FROM r)
       WHERE b.alliance_id = p_alliance AND b.connected IS DISTINCT FROM (('B' || b.id::text) IN (SELECT id FROM r))
       RETURNING 1
  )
  UPDATE border_gates g SET bridge_alliance_id = CASE WHEN ('G' || g.id) IN (SELECT id FROM r) THEN p_alliance END
   WHERE (g.holder_alliance_id = p_alliance OR g.bridge_alliance_id = p_alliance)
     AND g.bridge_alliance_id IS DISTINCT FROM (CASE WHEN ('G' || g.id) IN (SELECT id FROM r) THEN p_alliance END);
END $$;

CREATE OR REPLACE FUNCTION cf_turf_recompute_all() RETURNS void
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE a uuid;
BEGIN
  FOR a IN SELECT alliance_id FROM alliance_banners UNION SELECT alliance_id FROM strongholds
           UNION SELECT holder_alliance_id FROM border_gates WHERE holder_alliance_id IS NOT NULL
           UNION SELECT bridge_alliance_id FROM border_gates WHERE bridge_alliance_id IS NOT NULL LOOP
    PERFORM cf_turf_recompute(a);
  END LOOP;
END $$;

-- recompute as soon as anything that carries a supply line changes
CREATE OR REPLACE FUNCTION cf_turf_banner_trg() RETURNS trigger LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
BEGIN
  PERFORM cf_turf_recompute(CASE WHEN TG_OP = 'DELETE' THEN OLD.alliance_id ELSE NEW.alliance_id END);
  RETURN NULL;
END $$;
DROP TRIGGER IF EXISTS cf_turf_banner_ins ON alliance_banners;
CREATE TRIGGER cf_turf_banner_ins AFTER INSERT OR DELETE ON alliance_banners FOR EACH ROW EXECUTE FUNCTION cf_turf_banner_trg();
DROP TRIGGER IF EXISTS cf_turf_banner_state ON alliance_banners;
CREATE TRIGGER cf_turf_banner_state AFTER UPDATE OF state, gx, gy ON alliance_banners FOR EACH ROW
  WHEN (OLD.state IS DISTINCT FROM NEW.state OR OLD.gx <> NEW.gx OR OLD.gy <> NEW.gy) EXECUTE FUNCTION cf_turf_banner_trg();
DROP TRIGGER IF EXISTS cf_turf_stronghold ON strongholds;
CREATE TRIGGER cf_turf_stronghold AFTER INSERT OR DELETE ON strongholds FOR EACH ROW EXECUTE FUNCTION cf_turf_banner_trg();

CREATE OR REPLACE FUNCTION cf_turf_gate_trg() RETURNS trigger LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
BEGIN
  PERFORM cf_turf_recompute(OLD.holder_alliance_id);
  IF NEW.holder_alliance_id IS DISTINCT FROM OLD.holder_alliance_id THEN PERFORM cf_turf_recompute(NEW.holder_alliance_id); END IF;
  RETURN NULL;
END $$;
DROP TRIGGER IF EXISTS cf_turf_gate ON border_gates;
CREATE TRIGGER cf_turf_gate AFTER UPDATE OF holder_alliance_id, state ON border_gates FOR EACH ROW
  WHEN (OLD.holder_alliance_id IS DISTINCT FROM NEW.holder_alliance_id OR OLD.state IS DISTINCT FROM NEW.state)
  EXECUTE FUNCTION cf_turf_gate_trg();

CREATE OR REPLACE FUNCTION cf_turf_war_trg() RETURNS trigger LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE a uuid;
BEGIN
  FOR a IN SELECT DISTINCT holder_alliance_id FROM border_gates WHERE realm_id = NEW.realm_id AND holder_alliance_id IS NOT NULL LOOP
    PERFORM cf_turf_recompute(a);
  END LOOP;
  RETURN NULL;
END $$;
DROP TRIGGER IF EXISTS cf_turf_war ON realm_war_state;
CREATE TRIGGER cf_turf_war AFTER UPDATE OF in_realm_war ON realm_war_state FOR EACH ROW
  WHEN (OLD.in_realm_war IS DISTINCT FROM NEW.in_realm_war) EXECUTE FUNCTION cf_turf_war_trg();

-- ------------------------------------------------------------------ who owns a square
-- Nearest claim wins: strongholds and connected, active banners cover only their own district; a bridged gate
-- covers its 19 x 19 bridge on both sides of the wall.
CREATE OR REPLACE FUNCTION cf_turf_owner(p_realm text, p_x numeric, p_y numeric) RETURNS uuid
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public AS $$
  WITH q AS (SELECT floor(p_x / 14.0)::int AS x, floor(p_y / 14.0)::int AS y),
       qs AS (SELECT x, y, cf_district_slot(x, y) AS slot FROM q)
  SELECT a FROM (
    SELECT s.alliance_id AS a, greatest(abs(floor(s.pos_x / 14.0) - qs.x), abs(floor(s.pos_y / 14.0) - qs.y)) AS d, 0 AS pri
      FROM strongholds s, qs WHERE s.home_realm_id = p_realm
       AND abs(floor(s.pos_x / 14.0) - qs.x) <= 10 AND abs(floor(s.pos_y / 14.0) - qs.y) <= 10
       AND cf_district_slot(floor(s.pos_x / 14.0)::int, floor(s.pos_y / 14.0)::int) = qs.slot
    UNION ALL
    SELECT b.alliance_id, greatest(abs(floor(b.gx / 6.0) - qs.x), abs(floor(b.gy / 6.0) - qs.y)), 1
      FROM alliance_banners b, qs WHERE b.realm_id = p_realm AND b.connected AND b.state = 'ACTIVE'
       AND abs(floor(b.gx / 6.0) - qs.x) <= 7 AND abs(floor(b.gy / 6.0) - qs.y) <= 7
       AND cf_district_slot(floor(b.gx / 6.0)::int, floor(b.gy / 6.0)::int) = qs.slot
    UNION ALL
    SELECT g.bridge_alliance_id, greatest(abs(g.gx - qs.x), abs(g.gy - qs.y)), 2
      FROM border_gates g, qs WHERE g.realm_id = p_realm AND g.bridge_alliance_id IS NOT NULL
       AND abs(g.gx - qs.x) <= 9 AND abs(g.gy - qs.y) <= 9
  ) x ORDER BY d, pri LIMIT 1
$$;

-- ------------------------------------------------------------------ the Treasury
CREATE OR REPLACE FUNCTION cf_treasury_lock(p_alliance uuid) RETURNS citadel_state
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE t citadel_state;
BEGIN
  INSERT INTO citadel_state (alliance_id) VALUES (p_alliance) ON CONFLICT (alliance_id) DO NOTHING;
  SELECT * INTO t FROM citadel_state WHERE alliance_id = p_alliance FOR UPDATE;
  RETURN t;
END $$;

-- take a cost from the Treasury or refuse with the exact shortfall
CREATE OR REPLACE FUNCTION cf_treasury_spend(p_alliance uuid, p_cost jsonb) RETURNS void
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE t citadel_state := cf_treasury_lock(p_alliance); short text[] := '{}';
  f bigint := coalesce((p_cost->>'food')::bigint, 0); w bigint := coalesce((p_cost->>'timber')::bigint, 0);
  s bigint := coalesce((p_cost->>'stone')::bigint, 0); g bigint := coalesce((p_cost->>'gold')::bigint, 0);
BEGIN
  IF t.food < f THEN short := short || (to_char(f - t.food, 'FM999,999,999') || ' Food'); END IF;
  IF t.timber < w THEN short := short || (to_char(w - t.timber, 'FM999,999,999') || ' Wood'); END IF;
  IF t.stone < s THEN short := short || (to_char(s - t.stone, 'FM999,999,999') || ' Stone'); END IF;
  IF t.gold < g THEN short := short || (to_char(g - t.gold, 'FM999,999,999') || ' Gold'); END IF;
  IF cardinality(short) > 0 THEN
    RAISE EXCEPTION 'Insufficient Alliance Treasury: % more needed.', array_to_string(short, ', ');
  END IF;
  UPDATE citadel_state SET food = food - f, timber = timber - w, stone = stone - s, gold = gold - g, updated_at = now()
   WHERE alliance_id = p_alliance;
END $$;

-- ------------------------------------------------------------------ planting banners
CREATE OR REPLACE FUNCTION plant_banner(p_x integer, p_y integer) RETURNS jsonb
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE me players := cf_me_for_update(); sx int := floor(p_x / 14.0); sy int := floor(p_y / 14.0); n int;
  v_slot int := cf_district_slot(floor(p_x / 14.0)::int, floor(p_y / 14.0)::int); v_cost jsonb; g border_gates;
  v_across int; gname text;
BEGIN
  IF me.alliance_id IS NULL OR me.alliance_role NOT IN ('LEADER', 'OFFICER') THEN RAISE EXCEPTION 'R4/R5 rank required: only officers and the leader plant banners.'; END IF;
  IF sx NOT BETWEEN 18 AND 881 OR sy NOT BETWEEN 18 AND 881 THEN RAISE EXCEPTION 'Too close to the edge of the realm.'; END IF;
  IF cf_in_black_soil(p_x, p_y) THEN RAISE EXCEPTION 'The Black Soil can''t be claimed.'; END IF;
  IF cf_on_district_wall(sx, sy) THEN RAISE EXCEPTION 'Banners can''t stand on a district wall.'; END IF;
  IF NOT EXISTS (SELECT 1 FROM strongholds WHERE alliance_id = me.alliance_id AND home_realm_id = me.home_realm_id) THEN
    RAISE EXCEPTION 'Raise your alliance stronghold first: every supply line starts there.';
  END IF;
  SELECT count(*) INTO n FROM alliance_banners WHERE alliance_id = me.alliance_id;
  IF n >= cf_banner_cap(me.alliance_id) THEN
    RAISE EXCEPTION 'Your alliance has all % banners up (Banner Expansion adds more).', cf_banner_cap(me.alliance_id);
  END IF;
  -- rivals' land (claims only meet inside one district)
  IF EXISTS (SELECT 1 FROM alliance_banners b WHERE b.realm_id = me.home_realm_id AND b.alliance_id <> me.alliance_id
               AND cf_district_slot(floor(b.gx / 6.0)::int, floor(b.gy / 6.0)::int) = v_slot
               AND abs(floor(b.gx / 6.0) - sx) <= 14 AND abs(floor(b.gy / 6.0) - sy) <= 14)
     OR EXISTS (SELECT 1 FROM strongholds s WHERE s.home_realm_id = me.home_realm_id AND s.alliance_id <> me.alliance_id
               AND cf_district_slot(floor(s.pos_x / 14.0)::int, floor(s.pos_y / 14.0)::int) = v_slot
               AND abs(floor(s.pos_x / 14.0) - sx) <= 17 AND abs(floor(s.pos_y / 14.0) - sy) <= 17) THEN
    RAISE EXCEPTION 'Another alliance holds land there.';
  END IF;
  -- a gate's approach belongs to the gate's holder
  SELECT * INTO g FROM border_gates WHERE realm_id = me.home_realm_id AND abs(gx - sx) <= 16 AND abs(gy - sy) <= 16
     AND holder_alliance_id IS DISTINCT FROM me.alliance_id ORDER BY greatest(abs(gx - sx), abs(gy - sy)) LIMIT 1;
  IF FOUND THEN RAISE EXCEPTION 'That''s the approach to the %: only the alliance holding the gate can claim it.', g.name; END IF;
  IF EXISTS (SELECT 1 FROM alliance_banners b WHERE b.alliance_id = me.alliance_id
               AND abs(floor(b.gx / 6.0) - sx) <= 7 AND abs(floor(b.gy / 6.0) - sy) <= 7) THEN
    RAISE EXCEPTION 'One of your banners already claims that spot: plant further out.';
  END IF;
  -- must touch connected land in this district, or a gate bridge the alliance holds
  IF NOT EXISTS (SELECT 1 FROM alliance_banners b WHERE b.alliance_id = me.alliance_id AND b.realm_id = me.home_realm_id
                   AND b.connected AND b.state = 'ACTIVE'
                   AND cf_district_slot(floor(b.gx / 6.0)::int, floor(b.gy / 6.0)::int) = v_slot
                   -- pre-181 banners past a wall hold their land but don't anchor new banners there
                   AND (NOT b.legacy OR EXISTS (SELECT 1 FROM strongholds s2 WHERE s2.alliance_id = me.alliance_id
                          AND cf_district_slot(floor(s2.pos_x / 14.0)::int, floor(s2.pos_y / 14.0)::int) = v_slot))
                   AND abs(floor(b.gx / 6.0) - sx) <= 15 AND abs(floor(b.gy / 6.0) - sy) <= 15)
     AND NOT EXISTS (SELECT 1 FROM strongholds s WHERE s.alliance_id = me.alliance_id AND s.home_realm_id = me.home_realm_id
                   AND cf_district_slot(floor(s.pos_x / 14.0)::int, floor(s.pos_y / 14.0)::int) = v_slot
                   AND abs(floor(s.pos_x / 14.0) - sx) <= 18 AND abs(floor(s.pos_y / 14.0) - sy) <= 18)
     AND NOT EXISTS (SELECT 1 FROM border_gates bg WHERE bg.realm_id = me.home_realm_id AND bg.bridge_alliance_id = me.alliance_id
                   AND v_slot IN (bg.a_slot, bg.b_slot) AND abs(bg.gx - sx) <= 17 AND abs(bg.gy - sy) <= 17) THEN
    -- say why: a wall in the way (which gate), a cut supply line, or simply too far
    SELECT cf_district_slot(floor(b.gx / 6.0)::int, floor(b.gy / 6.0)::int) INTO v_across
      FROM alliance_banners b WHERE b.alliance_id = me.alliance_id AND b.realm_id = me.home_realm_id AND b.connected
       AND abs(floor(b.gx / 6.0) - sx) <= 15 AND abs(floor(b.gy / 6.0) - sy) <= 15
       AND cf_district_slot(floor(b.gx / 6.0)::int, floor(b.gy / 6.0)::int) <> v_slot LIMIT 1;
    IF v_across IS NULL THEN
      SELECT cf_district_slot(floor(s.pos_x / 14.0)::int, floor(s.pos_y / 14.0)::int) INTO v_across
        FROM strongholds s WHERE s.alliance_id = me.alliance_id AND s.home_realm_id = me.home_realm_id
         AND abs(floor(s.pos_x / 14.0) - sx) <= 18 AND abs(floor(s.pos_y / 14.0) - sy) <= 18
         AND cf_district_slot(floor(s.pos_x / 14.0)::int, floor(s.pos_y / 14.0)::int) <> v_slot LIMIT 1;
    END IF;
    IF v_across IS NOT NULL THEN
      SELECT * INTO g FROM border_gates WHERE realm_id = me.home_realm_id
         AND ((a_slot = v_across AND b_slot = v_slot) OR (a_slot = v_slot AND b_slot = v_across)) LIMIT 1;
      gname := (SELECT name FROM districts WHERE realm_id = me.home_realm_id AND slot = v_slot);
      IF g.id IS NULL THEN RAISE EXCEPTION 'A wall is in the way: banners can''t reach across it.'; END IF;
      IF NOT cf_gate_bridging(g) THEN
        RAISE EXCEPTION '% locked (%).', CASE WHEN g.b_slot = 5 THEN 'Crownlands gate' ELSE 'District gate' END,
          CASE WHEN g.b_slot = 5 THEN 'opens in the Crownlands phase or a Realm War' ELSE 'opens during the District War' END;
      END IF;
      RAISE EXCEPTION 'Capture the % to expand into %.', g.name, coalesce(gname, 'that district');
    END IF;
    IF EXISTS (SELECT 1 FROM alliance_banners b WHERE b.alliance_id = me.alliance_id AND b.realm_id = me.home_realm_id AND NOT b.connected
                 AND abs(floor(b.gx / 6.0) - sx) <= 15 AND abs(floor(b.gy / 6.0) - sy) <= 15) THEN
      RAISE EXCEPTION 'Supply line disconnected from the stronghold: those banners are cut off.';
    END IF;
    RAISE EXCEPTION 'A banner must touch your alliance''s land.';
  END IF;
  v_cost := cf_banner_cost(n);
  PERFORM cf_treasury_spend(me.alliance_id, v_cost);
  INSERT INTO alliance_banners (alliance_id, realm_id, gx, gy, placed_by) VALUES (me.alliance_id, me.home_realm_id, sx * 6 + 3, sy * 6 + 3, me.id);
  PERFORM cf_system_message(me.alliance_id, format('%s planted a banner at (%s, %s) for %s Stone and %s Wood from the Treasury.',
    me.username, sx, sy, to_char((v_cost->>'stone')::bigint, 'FM999,999'), to_char((v_cost->>'timber')::bigint, 'FM999,999')));
  RETURN jsonb_build_object('banners', n + 1, 'cap', cf_banner_cap(me.alliance_id), 'next_cost', cf_banner_cost(n + 1));
END $$;
REVOKE ALL ON FUNCTION plant_banner(integer, integer) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION plant_banner(integer, integer) TO authenticated;

-- my_turf: banner count / cap, the next banner's cost and the Treasury
CREATE OR REPLACE FUNCTION my_turf() RETURNS jsonb
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public AS $$
  SELECT jsonb_build_object('in_turf', cf_in_own_turf(p),
    'banners', (SELECT count(*) FROM alliance_banners WHERE alliance_id = p.alliance_id),
    'cap', CASE WHEN p.alliance_id IS NOT NULL THEN cf_banner_cap(p.alliance_id) ELSE 0 END,
    'can_plant', p.alliance_role IN ('LEADER', 'OFFICER'),
    'next_cost', cf_banner_cost((SELECT count(*) FROM alliance_banners WHERE alliance_id = p.alliance_id)::int),
    'treasury', (SELECT jsonb_build_object('food', food, 'timber', timber, 'stone', stone, 'gold', gold) FROM citadel_state WHERE alliance_id = p.alliance_id),
    'has_stronghold', EXISTS (SELECT 1 FROM strongholds WHERE alliance_id = p.alliance_id),
    'cut_off', (SELECT count(*) FROM alliance_banners WHERE alliance_id = p.alliance_id AND NOT connected),
    'mine', (SELECT jsonb_build_object('id', id, 'resource', resource, 'x', pos_x, 'y', pos_y) FROM world_spawns WHERE alliance_id = p.alliance_id LIMIT 1))
  FROM players p WHERE p.id = auth.uid()
$$;

-- ------------------------------------------------------------------ the stronghold: R4/R5, free, outer districts only
DO $$
DECLARE src text := pg_get_functiondef('found_stronghold'::regproc);
  role_old text := $o$IF me.alliance_role <> 'LEADER' THEN RAISE EXCEPTION 'Only the alliance leader can found a stronghold.'; END IF;$o$;
  role_new text := $o$IF me.alliance_role NOT IN ('LEADER', 'OFFICER') THEN RAISE EXCEPTION 'R4/R5 rank required: only officers and the leader raise the stronghold.'; END IF;   -- part 181$o$;
  cost_old text := $o$IF me.stone < 3000 OR me.gold < 2000 THEN RAISE EXCEPTION 'A stronghold costs 3,000 Stone and 2,000 Gold.'; END IF;$o$;
  cost_new text := $o$-- part 181: free while the alliance has none (paid by no one); outer districts only, never on gate or capital approaches
  IF cf_district_slot(p_x, p_y) = 5 THEN RAISE EXCEPTION 'The home stronghold isn''t allowed in the Crownlands.'; END IF;
  IF cf_on_district_wall(p_x, p_y) THEN RAISE EXCEPTION 'A stronghold can''t stand on a district wall.'; END IF;
  IF EXISTS (SELECT 1 FROM border_gates bg WHERE bg.realm_id = me.home_realm_id AND abs(bg.gx - p_x) <= 19 AND abs(bg.gy - p_y) <= 19) THEN
    RAISE EXCEPTION 'Too close to a border gate: its approach must stay open.';
  END IF;
  IF EXISTS (SELECT 1 FROM landmarks l WHERE l.realm_id = me.home_realm_id AND l.kind IN ('KEEP', 'FORTRESS', 'CITADEL')
               AND abs(l.map_x - p_x) <= 15 AND abs(l.map_y - p_y) <= 15) THEN
    RAISE EXCEPTION 'Too close to a Capital Keep or the Citadel.';
  END IF;$o$;
  pay_old text := 'UPDATE players SET stone = stone - 3000, gold = gold - 2000 WHERE id = me.id;';
BEGIN
  IF position('part 181' IN src) > 0 THEN RETURN; END IF;
  IF position(role_old IN src) = 0 OR position(cost_old IN src) = 0 OR position(pay_old IN src) = 0 THEN
    RAISE EXCEPTION 'part 181: found_stronghold text not as expected';
  END IF;
  src := replace(src, role_old, role_new);
  src := replace(src, cost_old, cost_new);
  src := replace(src, pay_old, 'NULL;   -- part 181: no cost from the founder''s city');
  EXECUTE src;
END $$;

-- ------------------------------------------------------------------ Treasury income
-- 5% of a gather on the alliance's own connected land goes to its Treasury (on top of the member's haul)
CREATE OR REPLACE FUNCTION cf_turf_tribute_trg() RETURNS trigger LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE tx int; ty int;
BEGIN
  IF NEW.march_id IS NULL OR NEW.attacker_alliance_id IS NULL THEN RETURN NULL; END IF;
  SELECT target_x, target_y INTO tx, ty FROM marches WHERE id = NEW.march_id;
  IF tx IS NULL OR cf_turf_owner(NEW.realm_id, tx, ty) IS DISTINCT FROM NEW.attacker_alliance_id THEN RETURN NULL; END IF;
  IF coalesce(NEW.loot_food, 0) + coalesce(NEW.loot_timber, 0) + coalesce(NEW.loot_stone, 0) + coalesce(NEW.loot_gold, 0) <= 0 THEN RETURN NULL; END IF;
  PERFORM cf_treasury_lock(NEW.attacker_alliance_id);
  UPDATE citadel_state SET food = food + floor(coalesce(NEW.loot_food, 0) * 0.05), timber = timber + floor(coalesce(NEW.loot_timber, 0) * 0.05),
         stone = stone + floor(coalesce(NEW.loot_stone, 0) * 0.05), gold = gold + floor(coalesce(NEW.loot_gold, 0) * 0.05), updated_at = now()
   WHERE alliance_id = NEW.attacker_alliance_id;
  RETURN NULL;
END $$;
DROP TRIGGER IF EXISTS cf_turf_tribute ON battle_logs;
CREATE TRIGGER cf_turf_tribute AFTER INSERT ON battle_logs FOR EACH ROW WHEN (NEW.battle_type = 'GATHER') EXECUTE FUNCTION cf_turf_tribute_trg();

-- hourly from the stronghold: per level 2,000 Food / Wood / Stone and 1,000 Gold (up to 24 hours caught up)
CREATE OR REPLACE FUNCTION cf_treasury_income() RETURNS void LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE s record; h int;
BEGIN
  FOR s IN SELECT alliance_id, max(level) AS lv FROM strongholds GROUP BY alliance_id LOOP
    PERFORM cf_treasury_lock(s.alliance_id);
    SELECT least(24, floor(extract(epoch FROM now() - income_at) / 3600))::int INTO h FROM citadel_state WHERE alliance_id = s.alliance_id;
    IF h >= 1 THEN
      UPDATE citadel_state SET food = food + 2000 * s.lv * h, timber = timber + 2000 * s.lv * h, stone = stone + 2000 * s.lv * h,
             gold = gold + 1000 * s.lv * h, income_at = income_at + make_interval(hours => h), updated_at = now()
       WHERE alliance_id = s.alliance_id;
    END IF;
  END LOOP;
END $$;

-- run both from the district clock (every minute): income, and a safety recompute of every supply line
DO $$
DECLARE src text := pg_get_functiondef('cf_district_tick'::regproc);
BEGIN
  IF position('part 181' IN src) > 0 THEN RETURN; END IF;
  IF position('n := n + cf_realm_war_tick();   -- part 173' IN src) = 0 THEN RAISE EXCEPTION 'part 181: cf_district_tick anchor not found'; END IF;
  src := replace(src, 'n := n + cf_realm_war_tick();   -- part 173',
    E'n := n + cf_realm_war_tick();   -- part 173\n  PERFORM cf_treasury_income();   -- part 181\n  PERFORM cf_turf_recompute_all();');
  EXECUTE src;
END $$;

REVOKE ALL ON FUNCTION cf_turf_half(text), cf_on_district_wall(int, int), cf_gate_bridging(border_gates), cf_banner_cost(int),
  cf_turf_recompute(uuid), cf_turf_recompute_all(), cf_treasury_lock(uuid), cf_treasury_spend(uuid, jsonb), cf_treasury_income()
  FROM PUBLIC, anon, authenticated;

-- every existing banner: recompute now (claims trimmed at walls by cf_turf_owner)
SELECT cf_turf_recompute_all();
