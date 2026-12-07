-- Part 183: alliance territory, part 3 (turrets and RvR forward outposts).
--   Both are alliance buildings in alliance_banners (kind TURRET / OUTPOST), paid from the Treasury by officers or
--   the leader, and raised like banners: a site that members build with construction marches (part 182).
--   * TURRET: on the alliance's own connected land; claims no land. Every minute it strikes each enemy march within
--     10 squares for 3% of its troops (most go to the hospital), at most 5 strikes per march. Members whose castle
--     stands within 10 squares get +10% troop defense. Up to 4 per alliance. 60k Stone, 40k Wood, 20k Gold.
--   * OUTPOST: on the Crownlands side (within 9 squares) of an inner gate the alliance holds while the gate can
--     bridge. It claims 15 x 15 and is a supply-line root while that gate stays held, so an alliance (also invaders
--     from another realm) can chain banners in the Crownlands without a stronghold in that realm. One per alliance
--     per realm. 100k Stone, 50k Wood, 50k Gold.

ALTER TABLE alliance_banners ADD COLUMN IF NOT EXISTS kind text NOT NULL DEFAULT 'BANNER';
ALTER TABLE marches ADD COLUMN IF NOT EXISTS turret_hits int NOT NULL DEFAULT 0;

-- supply lines: banners and outposts carry them (an outpost is a root while its inner gate is held and open);
-- turrets are "connected" when they stand on the alliance's land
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
             ARRAY[cf_district_slot(floor(b.gx / 6.0)::int, floor(b.gy / 6.0)::int)],
             b.legacy OR (b.kind = 'OUTPOST' AND EXISTS (SELECT 1 FROM border_gates og WHERE og.realm_id = b.realm_id
                 AND og.holder_alliance_id = p_alliance AND og.b_slot = 5 AND cf_gate_bridging(og)
                 AND abs(og.gx - floor(b.gx / 6.0)) <= 9 AND abs(og.gy - floor(b.gy / 6.0)) <= 9)),
             false
        FROM alliance_banners b WHERE b.alliance_id = p_alliance AND b.state = 'ACTIVE' AND b.kind IN ('BANNER', 'OUTPOST')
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
       WHERE b.alliance_id = p_alliance AND b.kind IN ('BANNER', 'OUTPOST')
         AND b.connected IS DISTINCT FROM (('B' || b.id::text) IN (SELECT id FROM r))
       RETURNING 1
  )
  UPDATE border_gates g SET bridge_alliance_id = CASE WHEN ('G' || g.id) IN (SELECT id FROM r) THEN p_alliance END
   WHERE (g.holder_alliance_id = p_alliance OR g.bridge_alliance_id = p_alliance)
     AND g.bridge_alliance_id IS DISTINCT FROM (CASE WHEN ('G' || g.id) IN (SELECT id FROM r) THEN p_alliance END);
  -- turrets: powered while they stand on the alliance's (connected) land
  UPDATE alliance_banners t SET connected = (cf_turf_owner(t.realm_id, cf_units_of(t.gx), cf_units_of(t.gy)) IS NOT DISTINCT FROM p_alliance)
   WHERE t.alliance_id = p_alliance AND t.kind = 'TURRET'
     AND t.connected IS DISTINCT FROM (cf_turf_owner(t.realm_id, cf_units_of(t.gx), cf_units_of(t.gy)) IS NOT DISTINCT FROM p_alliance);
END $$;

-- turrets claim no land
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
      FROM alliance_banners b, qs WHERE b.realm_id = p_realm AND b.connected AND b.state = 'ACTIVE' AND b.kind IN ('BANNER', 'OUTPOST')
       AND abs(floor(b.gx / 6.0) - qs.x) <= 7 AND abs(floor(b.gy / 6.0) - qs.y) <= 7
       AND cf_district_slot(floor(b.gx / 6.0)::int, floor(b.gy / 6.0)::int) = qs.slot
    UNION ALL
    SELECT g.bridge_alliance_id, greatest(abs(g.gx - qs.x), abs(g.gy - qs.y)), 2
      FROM border_gates g, qs WHERE g.realm_id = p_realm AND g.bridge_alliance_id IS NOT NULL
       AND abs(g.gx - qs.x) <= 9 AND abs(g.gy - qs.y) <= 9
  ) x ORDER BY d, pri LIMIT 1
$$;

-- plant_banner: an active outpost can stand in for the stronghold; only banners count toward the banner cap;
-- turrets don't anchor banners
DO $$
DECLARE src text := pg_get_functiondef('plant_banner(integer,integer)'::regprocedure);
  sh_old text := 'IF NOT EXISTS (SELECT 1 FROM strongholds WHERE alliance_id = me.alliance_id AND home_realm_id = me.home_realm_id) THEN';
  sh_new text := 'IF NOT EXISTS (SELECT 1 FROM strongholds WHERE alliance_id = me.alliance_id AND home_realm_id = me.home_realm_id)
     AND NOT EXISTS (SELECT 1 FROM alliance_banners o WHERE o.alliance_id = me.alliance_id AND o.realm_id = me.home_realm_id
                       AND o.kind = ''OUTPOST'' AND o.state = ''ACTIVE'' AND o.connected) THEN   -- part 183: or a forward outpost';
  n_old text := 'SELECT count(*) INTO n FROM alliance_banners WHERE alliance_id = me.alliance_id;';
  n_new text := 'SELECT count(*) INTO n FROM alliance_banners WHERE alliance_id = me.alliance_id AND kind = ''BANNER'';   -- part 183';
  t_old text := $o$AND b.connected AND b.state = 'ACTIVE'
$o$;
  t_new text := $o$AND b.connected AND b.state = 'ACTIVE' AND b.kind <> 'TURRET'
$o$;
BEGIN
  IF position('part 183' IN src) > 0 THEN RETURN; END IF;
  IF position(sh_old IN src) = 0 OR position(n_old IN src) = 0 OR position(t_old IN src) = 0 THEN RAISE EXCEPTION 'part 183: plant_banner text not as expected'; END IF;
  EXECUTE replace(replace(replace(src, sh_old, sh_new), n_old, n_new), t_old, t_new);
END $$;

CREATE OR REPLACE FUNCTION cf_building_cost(p_kind text) RETURNS jsonb LANGUAGE sql IMMUTABLE AS $$
  SELECT CASE p_kind
    WHEN 'TURRET'  THEN jsonb_build_object('food', 0, 'timber', 40000, 'stone', 60000, 'gold', 20000)
    WHEN 'OUTPOST' THEN jsonb_build_object('food', 0, 'timber', 50000, 'stone', 100000, 'gold', 50000) END
$$;

-- place a turret or a forward outpost (a site that members then build)
CREATE OR REPLACE FUNCTION place_alliance_building(p_kind text, p_x integer, p_y integer) RETURNS jsonb
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE me players := cf_me_for_update(); sx int := floor(p_x / 14.0); sy int := floor(p_y / 14.0); g border_gates;
  v_kind text := upper(coalesce(p_kind, '')); v_cost jsonb; v_label text;
BEGIN
  IF v_kind NOT IN ('TURRET', 'OUTPOST') THEN RAISE EXCEPTION 'Pick a turret or a forward outpost.'; END IF;
  IF me.alliance_id IS NULL OR me.alliance_role NOT IN ('LEADER', 'OFFICER') THEN RAISE EXCEPTION 'R4/R5 rank required: only officers and the leader build these.'; END IF;
  IF sx NOT BETWEEN 18 AND 881 OR sy NOT BETWEEN 18 AND 881 THEN RAISE EXCEPTION 'Too close to the edge of the realm.'; END IF;
  IF cf_in_black_soil(p_x, p_y) THEN RAISE EXCEPTION 'Nothing can be built on the Black Soil.'; END IF;
  IF cf_on_district_wall(sx, sy) THEN RAISE EXCEPTION 'Nothing can be built on a district wall.'; END IF;
  IF EXISTS (SELECT 1 FROM alliance_banners b WHERE b.realm_id = me.home_realm_id AND abs(floor(b.gx / 6.0) - sx) <= 2 AND abs(floor(b.gy / 6.0) - sy) <= 2) THEN
    RAISE EXCEPTION 'Too close to another alliance building.';
  END IF;
  IF v_kind = 'TURRET' THEN
    IF cf_turf_owner(me.home_realm_id, p_x, p_y) IS DISTINCT FROM me.alliance_id THEN
      RAISE EXCEPTION 'Turrets go on your alliance''s connected land.';
    END IF;
    IF (SELECT count(*) FROM alliance_banners WHERE alliance_id = me.alliance_id AND kind = 'TURRET') >= 4 THEN
      RAISE EXCEPTION 'Your alliance has all 4 turrets up.';
    END IF;
    v_label := 'turret';
  ELSE
    SELECT * INTO g FROM border_gates WHERE realm_id = me.home_realm_id AND b_slot = 5
       AND abs(gx - sx) <= 9 AND abs(gy - sy) <= 9 ORDER BY greatest(abs(gx - sx), abs(gy - sy)) LIMIT 1;
    IF NOT FOUND OR cf_district_slot(sx, sy) <> 5 THEN
      RAISE EXCEPTION 'A forward outpost stands just inside an inner gate, on the Crownlands side.';
    END IF;
    IF NOT cf_gate_bridging(g) THEN RAISE EXCEPTION 'Crownlands gate locked (opens in the Crownlands phase or a Realm War).'; END IF;
    IF g.holder_alliance_id IS DISTINCT FROM me.alliance_id THEN RAISE EXCEPTION 'Capture the % to raise an outpost behind it.', g.name; END IF;
    IF EXISTS (SELECT 1 FROM alliance_banners WHERE alliance_id = me.alliance_id AND realm_id = me.home_realm_id AND kind = 'OUTPOST') THEN
      RAISE EXCEPTION 'Your alliance already has a forward outpost in this realm.';
    END IF;
    v_label := 'forward outpost';
  END IF;
  v_cost := cf_building_cost(v_kind);
  PERFORM cf_treasury_spend(me.alliance_id, v_cost);
  INSERT INTO alliance_banners (alliance_id, realm_id, gx, gy, placed_by, state, kind, build_required)
    VALUES (me.alliance_id, me.home_realm_id, sx * 6 + 3, sy * 6 + 3, me.id, 'CONSTRUCTING', v_kind,
            CASE v_kind WHEN 'TURRET' THEN 6840000000 ELSE 10260000000 END);
  PERFORM cf_system_message(me.alliance_id, format('%s placed a %s site at (%s, %s), paid from the Treasury. Send troops to build it!', me.username, v_label, sx, sy));
  RETURN jsonb_build_object('kind', v_kind, 'cost', v_cost);
END $$;
REVOKE ALL ON FUNCTION place_alliance_building(text, integer, integer) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION place_alliance_building(text, integer, integer) TO authenticated;

-- finishing message names the building
CREATE OR REPLACE FUNCTION cf_build_check(p_banner uuid) RETURNS boolean
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE b alliance_banners := cf_build_settle(p_banner);
BEGIN
  IF b.id IS NULL OR b.build_points < b.build_required THEN RETURN false; END IF;
  PERFORM cf_build_release(b.id);
  UPDATE alliance_banners SET state = 'ACTIVE', build_rate = 0, build_points = build_required WHERE id = b.id;
  PERFORM cf_system_message(b.alliance_id, format('%s at (%s, %s) is built%s The builders are heading home.',
    CASE b.kind WHEN 'TURRET' THEN 'A turret' WHEN 'OUTPOST' THEN 'Our forward outpost' ELSE 'A banner' END,
    floor(b.gx / 6.0), floor(b.gy / 6.0),
    CASE b.kind WHEN 'TURRET' THEN ': it guards our land.' ELSE ': its land is ours.' END));
  RETURN true;
END $$;

CREATE OR REPLACE FUNCTION cf_build_target(p_src players, p_id text, OUT x integer, OUT y integer, OUT tname text, OUT defense bigint)
LANGUAGE plpgsql STABLE SECURITY DEFINER SET search_path = public AS $$
DECLARE b alliance_banners;
BEGIN
  SELECT * INTO b FROM alliance_banners WHERE id::text = p_id;
  IF NOT FOUND THEN RAISE EXCEPTION 'That building site is already gone.'; END IF;
  IF b.realm_id <> p_src.home_realm_id THEN RAISE EXCEPTION 'That building site is in another realm.'; END IF;
  IF p_src.alliance_id IS NULL OR b.alliance_id <> p_src.alliance_id THEN RAISE EXCEPTION 'Only members of its alliance can build it.'; END IF;
  IF b.state <> 'CONSTRUCTING' THEN RAISE EXCEPTION 'That is already built.'; END IF;
  x := cf_units_of(b.gx); y := cf_units_of(b.gy);
  tname := CASE b.kind WHEN 'TURRET' THEN 'Turret site' WHEN 'OUTPOST' THEN 'Outpost site' ELSE 'Banner site' END; defense := 0;
END $$;

-- turrets strike enemy marches within 10 squares, once a minute each (3%, at most 5 strikes a march)
CREATE OR REPLACE FUNCTION cf_turret_tick() RETURNS int
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE t alliance_banners; m record; v_left jsonb; n int := 0;
BEGIN
  FOR t IN SELECT * FROM alliance_banners WHERE kind = 'TURRET' AND state = 'ACTIVE' AND connected LOOP
    FOR m IN
      SELECT mm.id, mm.player_id, mm.troops_json, mm.troop_power FROM marches mm JOIN players p ON p.id = mm.player_id
       WHERE mm.realm_id = t.realm_id AND mm.status = 'MARCHING' AND mm.march_type <> 'RALLY' AND mm.turret_hits < 5
         AND mm.troops_json IS NOT NULL AND mm.arrives_at > now()
         AND p.alliance_id IS DISTINCT FROM t.alliance_id AND NOT cf_at_peace(p.alliance_id, t.alliance_id)
         AND greatest(
               abs(floor((mm.start_x + (mm.target_x - mm.start_x) * least(1, greatest(0, extract(epoch FROM now() - mm.departed_at)
                    / greatest(1, extract(epoch FROM mm.arrives_at - mm.departed_at))))) / 14.0) - floor(t.gx / 6.0)),
               abs(floor((mm.start_y + (mm.target_y - mm.start_y) * least(1, greatest(0, extract(epoch FROM now() - mm.departed_at)
                    / greatest(1, extract(epoch FROM mm.arrives_at - mm.departed_at))))) / 14.0) - floor(t.gy / 6.0))) <= 10
       FOR UPDATE OF mm SKIP LOCKED
    LOOP
      v_left := cf_scale_troops(m.troops_json, 0.97);
      PERFORM cf_hospitalize(m.player_id, m.troops_json, v_left, 0.6);
      UPDATE marches SET troops_json = v_left, troop_power = round(coalesce(troop_power, 0) * 0.97), turret_hits = turret_hits + 1 WHERE id = m.id;
      n := n + 1;
    END LOOP;
  END LOOP;
  RETURN n;
END $$;

-- +10% troop defense for members whose castle stands within 10 squares of one of their alliance's turrets
CREATE OR REPLACE FUNCTION cf_turret_pct(p_player uuid, p_kind text) RETURNS int
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public AS $$
  SELECT CASE WHEN p_kind = 'def' AND EXISTS (
      SELECT 1 FROM players p JOIN alliance_banners t ON t.alliance_id = p.alliance_id AND t.realm_id = p.home_realm_id
       WHERE p.id = p_player AND t.kind = 'TURRET' AND t.state = 'ACTIVE' AND t.connected
         AND abs(floor(p.pos_x / 14.0) - floor(t.gx / 6.0)) <= 10 AND abs(floor(p.pos_y / 14.0) - floor(t.gy / 6.0)) <= 10)
    THEN 10 ELSE 0 END
$$;

DO $$
DECLARE src text := pg_get_functiondef('cf_title_pct(uuid,text)'::regprocedure);
  old text := '+ cf_district_pct(p_player, p_kind)   -- part 171: Ruling House';
BEGIN
  IF position('part 183' IN src) > 0 THEN RETURN; END IF;
  IF position(old IN src) = 0 THEN RAISE EXCEPTION 'part 183: cf_title_pct text not as expected'; END IF;
  EXECUTE replace(src, old, old || E'\n  + cf_turret_pct(p_player, p_kind)   -- part 183: alliance turrets');
END $$;

DO $$
DECLARE src text := pg_get_functiondef('cf_district_tick'::regproc);
BEGIN
  IF position('part 183' IN src) > 0 THEN RETURN; END IF;
  src := replace(src, 'PERFORM cf_build_tick();   -- part 182', E'PERFORM cf_build_tick();   -- part 182\n  PERFORM cf_turret_tick();   -- part 183');
  IF position('part 183' IN src) = 0 THEN RAISE EXCEPTION 'part 183: cf_district_tick anchor not found'; END IF;
  EXECUTE src;
END $$;

-- my_turf: banners only in the banner count; turrets / outpost and their costs
CREATE OR REPLACE FUNCTION my_turf() RETURNS jsonb
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public AS $$
  SELECT jsonb_build_object('in_turf', cf_in_own_turf(p),
    'banners', (SELECT count(*) FROM alliance_banners WHERE alliance_id = p.alliance_id AND kind = 'BANNER'),
    'cap', CASE WHEN p.alliance_id IS NOT NULL THEN cf_banner_cap(p.alliance_id) ELSE 0 END,
    'can_plant', p.alliance_role IN ('LEADER', 'OFFICER'),
    'next_cost', cf_banner_cost((SELECT count(*) FROM alliance_banners WHERE alliance_id = p.alliance_id AND kind = 'BANNER')::int),
    'turrets', (SELECT count(*) FROM alliance_banners WHERE alliance_id = p.alliance_id AND kind = 'TURRET'),
    'turret_cost', cf_building_cost('TURRET'), 'outpost_cost', cf_building_cost('OUTPOST'),
    'treasury', (SELECT jsonb_build_object('food', food, 'timber', timber, 'stone', stone, 'gold', gold) FROM citadel_state WHERE alliance_id = p.alliance_id),
    'has_stronghold', EXISTS (SELECT 1 FROM strongholds WHERE alliance_id = p.alliance_id),
    'cut_off', (SELECT count(*) FROM alliance_banners WHERE alliance_id = p.alliance_id AND kind <> 'TURRET' AND NOT connected),
    'mine', (SELECT jsonb_build_object('id', id, 'resource', resource, 'x', pos_x, 'y', pos_y) FROM world_spawns WHERE alliance_id = p.alliance_id LIMIT 1))
  FROM players p WHERE p.id = auth.uid()
$$;

REVOKE ALL ON FUNCTION cf_building_cost(text), cf_turret_tick(), cf_turret_pct(uuid, text) FROM PUBLIC, anon, authenticated;
SELECT cf_turf_recompute_all();
