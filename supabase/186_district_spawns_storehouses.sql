-- 186: Monsters and tiles by district, a server-side map search, and one Storehouse per district.
--
-- Spawns (were rings round the centre, which cut across the districts and left the outer ones thin):
--   every outer district (Northwatch, Frostcrag, Duskmarsh, Sunspire) keeps 700 monsters Lv 1-20,
--   600 tiles Lv 1-6 and 8 rally bosses (tiers 1-3), spread evenly over the district;
--   The Crownlands keeps 500 monsters Lv 15-25, 400 tiles Lv 4-7 and 12 bosses (tiers 3-5).
--   world_spawns.district (set on insert). Up to 40 of each kind per district per tick while filling.
-- Search: find_map_spawn finds the nearest free monster / tile of a level anywhere in the realm (the app
--   used to search only what it had loaded round the camera), preferring the district you're looking at.
-- Storehouses: the Farm, Lumberyard, Quarry and Mines become one STOREHOUSE per district plus one in the
--   Crownlands. A held Storehouse pays Food, Wood, Stone and Gold every few minutes straight into the
--   holding alliance's Stronghold Treasury (outer 1,200 / 1,200 / 900 / 420 an hour, Crownlands double),
--   garrison or not. Old buildings in the right district are converted in place (holder and garrison
--   kept); extras are emptied (garrisons sent home) and moved to a district that has none, or removed.
--   The Ancient Shrine is unchanged. New realms get theirs from cf_seed_district_landmarks.

-- ===== spawns =====
ALTER TABLE world_spawns ADD COLUMN IF NOT EXISTS district smallint;
UPDATE world_spawns SET district = cf_district_slot(pos_x / 14, pos_y / 14) WHERE district IS NULL;
CREATE INDEX IF NOT EXISTS world_spawns_district_idx ON world_spawns (realm_id, district, kind);

CREATE OR REPLACE FUNCTION cf_spawn_set_district() RETURNS trigger
LANGUAGE plpgsql SET search_path = public, extensions AS $$
BEGIN
  NEW.district := cf_district_slot(NEW.pos_x / 14, NEW.pos_y / 14);
  RETURN NEW;
END $$;
DROP TRIGGER IF EXISTS world_spawns_district ON world_spawns;
CREATE TRIGGER world_spawns_district BEFORE INSERT OR UPDATE OF pos_x, pos_y ON world_spawns
  FOR EACH ROW EXECUTE FUNCTION cf_spawn_set_district();

-- A free spot (grid tiles, middle of its square) anywhere in district p_slot.
CREATE OR REPLACE FUNCTION cf_district_spawn_spot(p_realm text, p_slot int, p_size int, OUT gx int, OUT gy int)
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public, extensions AS $$
DECLARE i int; sx int; sy int; h int := p_size / 2;
BEGIN
  FOR i IN 1..40 LOOP
    IF p_slot = 5 THEN
      sx := 303 + floor(random() * 294)::int; sy := 303 + floor(random() * 294)::int;
    ELSE
      sx := CASE WHEN p_slot IN (1, 3) THEN 18 + floor(random() * 430)::int ELSE 452 + floor(random() * 430)::int END;
      sy := CASE WHEN p_slot IN (1, 2) THEN 18 + floor(random() * 430)::int ELSE 452 + floor(random() * 430)::int END;
    END IF;
    CONTINUE WHEN cf_district_slot(sx, sy) <> p_slot;
    CONTINUE WHEN cf_in_black_soil(cf_units_of(sx * 6 + 3), cf_units_of(sy * 6 + 3));
    CONTINUE WHEN NOT cf_foot_land(p_realm, sx - h, sy - h, p_size);
    CONTINUE WHEN NOT cf_foot_clear(p_realm, sx - h, sy - h, p_size);
    gx := sx * 6 + 3; gy := sy * 6 + 3; RETURN;
  END LOOP;
END $$;

CREATE OR REPLACE FUNCTION cf_spawn_in_district(p_realm text, p_kind text, p_slot int, p_level int) RETURNS void
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public, extensions AS $$
DECLARE s record; res text; r numeric := random(); pw bigint := 0; amt bigint := 0;
BEGIN
  s := cf_district_spawn_spot(p_realm, p_slot, cf_spawn_size(p_kind));
  IF s.gx IS NULL THEN RETURN; END IF;
  IF p_kind = 'TILE' THEN
    res := CASE WHEN r < 0.35 THEN 'FOOD' WHEN r < 0.70 THEN 'TIMBER' WHEN r < 0.90 OR p_level < 2 THEN 'STONE' ELSE 'GOLD' END;
    amt := cf_tile_reserve(res, p_level);
  ELSIF p_kind = 'MONSTER' THEN pw := (cf_monster_row(p_level)).power;
  ELSE pw := (cf_boss_row(p_level)).power; END IF;
  INSERT INTO world_spawns (realm_id, kind, level, zone, grid_x, grid_y, pos_x, pos_y, resource, reserve, remaining, power, district)
  VALUES (p_realm, p_kind, p_level, cf_zone(s.gx, s.gy), s.gx, s.gy, cf_units_of(s.gx), cf_units_of(s.gy), res, amt, amt, pw, p_slot);
END $$;

CREATE OR REPLACE FUNCTION cf_spawn_tick(p_force boolean DEFAULT false) RETURNS integer
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public, extensions AS $$
DECLARE rl record; d int; n int; made int := 0; want int; lo int; hi int; t int; tiers int[];
BEGIN
  FOR rl IN SELECT id FROM realms WHERE status <> 'CLOSED' OR id LIKE 'stress-%' LOOP   -- part 169
    IF NOT p_force AND EXISTS (SELECT 1 FROM spawn_ticks WHERE realm_id = rl.id AND ticked_at > now() - interval '60 seconds') THEN CONTINUE; END IF;
    INSERT INTO spawn_ticks (realm_id, ticked_at) VALUES (rl.id, now())
      ON CONFLICT (realm_id) DO UPDATE SET ticked_at = now();
    -- gatherers that left (recalled, finished): the tile goes idle
    UPDATE world_spawns s SET gatherer = NULL, gather_amount = 0, idle_since = now()
     WHERE s.realm_id = rl.id AND s.gatherer IS NOT NULL
       AND NOT EXISTS (SELECT 1 FROM marches m WHERE m.id = s.gatherer AND m.status = 'MARCHING');
    DELETE FROM world_spawns WHERE realm_id = rl.id AND kind = 'TILE' AND gatherer IS NULL
       AND remaining < reserve AND idle_since < now() - interval '30 minutes';
    FOR d IN 1..5 LOOP   -- part 186: by district (1-4 outer, 5 The Crownlands)
      want := CASE WHEN d = 5 THEN 500 ELSE 700 END;
      lo := CASE WHEN d = 5 THEN 15 ELSE 1 END; hi := CASE WHEN d = 5 THEN 25 ELSE 20 END;
      SELECT count(*) INTO n FROM world_spawns WHERE realm_id = rl.id AND district = d AND kind = 'MONSTER';
      FOR t IN 1..LEAST(GREATEST(want - n, 0), 40) LOOP
        PERFORM cf_spawn_in_district(rl.id, 'MONSTER', d, lo + floor(random() * (hi - lo + 1))::int); made := made + 1;
      END LOOP;
      want := CASE WHEN d = 5 THEN 400 ELSE 600 END;
      lo := CASE WHEN d = 5 THEN 4 ELSE 1 END; hi := CASE WHEN d = 5 THEN 7 ELSE 6 END;
      SELECT count(*) INTO n FROM world_spawns WHERE realm_id = rl.id AND district = d AND kind = 'TILE';
      FOR t IN 1..LEAST(GREATEST(want - n, 0), 40) LOOP
        PERFORM cf_spawn_in_district(rl.id, 'TILE', d, lo + floor(random() * (hi - lo + 1))::int); made := made + 1;
      END LOOP;
      tiers := CASE WHEN d = 5 THEN ARRAY[3, 3, 3, 3, 4, 4, 4, 4, 5, 5, 5, 5] ELSE ARRAY[1, 1, 1, 2, 2, 2, 3, 3] END;
      FOR t IN SELECT DISTINCT u FROM unnest(tiers) u LOOP
        SELECT count(*) INTO n FROM world_spawns WHERE realm_id = rl.id AND district = d AND kind = 'BOSS' AND level = t;
        IF n < (SELECT count(*) FROM unnest(tiers) u WHERE u = t) THEN
          PERFORM cf_spawn_in_district(rl.id, 'BOSS', d, t); made := made + 1;
        END IF;
      END LOOP;
    END LOOP;
  END LOOP;
  RETURN made;
END $$;

-- The nearest free monster (or tile of a resource) of a level in the whole realm; the district of
-- (p_x, p_y) (map squares) first. Returns the spawn row as JSON, or null.
CREATE OR REPLACE FUNCTION find_map_spawn(p_realm text, p_kind text, p_level int, p_resource text, p_x int, p_y int) RETURNS jsonb
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public, extensions AS $$
  SELECT to_jsonb(s) FROM world_spawns s
   WHERE s.realm_id = p_realm AND s.level = p_level
     AND CASE WHEN p_kind = 'MONSTER' THEN s.kind = 'MONSTER'
              ELSE s.kind = 'TILE' AND s.resource = p_resource AND s.gatherer IS NULL AND s.alliance_id IS NULL END
   ORDER BY (s.district IS DISTINCT FROM cf_district_slot(p_x, p_y)),
            power(s.pos_x / 14 - p_x, 2) + power(s.pos_y / 14 - p_y, 2)
   LIMIT 1
$$;

-- ===== Storehouses =====
ALTER TABLE landmarks DROP CONSTRAINT IF EXISTS landmarks_kind_check;
ALTER TABLE landmarks ADD CONSTRAINT landmarks_kind_check
  CHECK (kind IN ('MINE', 'QUARRY', 'LUMBER', 'FARM', 'SHRINE', 'CITADEL', 'TURRET', 'GATE', 'KEEP', 'FORTRESS', 'STOREHOUSE'));
ALTER TABLE landmarks DROP CONSTRAINT IF EXISTS landmarks_resource_check;
ALTER TABLE landmarks ADD CONSTRAINT landmarks_resource_check CHECK (resource IN ('FOOD', 'TIMBER', 'STONE', 'GOLD', 'ALL'));

-- Sends a landmark's garrison home and clears its holder.
CREATE OR REPLACE FUNCTION cf_landmark_release(p_landmark text) RETURNS void
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public, extensions AS $$
DECLARE g landmark_garrisons;
BEGIN
  FOR g IN SELECT * FROM landmark_garrisons WHERE landmark_id = p_landmark LOOP
    PERFORM cf_return_troops(g.player_id, g.troops_json);
    DELETE FROM landmark_garrisons WHERE id = g.id;
  END LOOP;
  UPDATE landmarks SET holder_alliance_id = NULL, holder_since = NULL WHERE id = p_landmark;
END $$;

-- A clear 3 x 3 spot near (p_x, p_y) (squares) inside district p_slot.
CREATE OR REPLACE FUNCTION cf_storehouse_spot(p_realm text, p_slot int, p_x int, p_y int, OUT x int, OUT y int)
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public, extensions AS $$
DECLARE r int; dx int; dy int;
BEGIN
  FOR r IN 0..60 LOOP
    FOR dx IN -r..r LOOP
      FOR dy IN -r..r LOOP
        CONTINUE WHEN greatest(abs(dx), abs(dy)) <> r;
        CONTINUE WHEN cf_district_slot(p_x + dx, p_y + dy) <> p_slot;
        CONTINUE WHEN cf_in_black_soil(cf_units_of((p_x + dx) * 6 + 3), cf_units_of((p_y + dy) * 6 + 3));
        CONTINUE WHEN NOT cf_spot_ok(p_realm, p_x + dx, p_y + dy);
        CONTINUE WHEN NOT cf_foot_clear(p_realm, p_x + dx - 1, p_y + dy - 1, 3, 1, NULL, true);
        x := p_x + dx; y := p_y + dy; RETURN;
      END LOOP;
    END LOOP;
  END LOOP;
END $$;

CREATE OR REPLACE FUNCTION cf_seed_storehouses(p_realm text) RETURNS void
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public, extensions AS $$
DECLARE s int; l landmarks; nm text; base bigint; guard bigint; sp record;
        old text[] := ARRAY['FARM', 'LUMBER', 'QUARRY', 'MINE'];
BEGIN
  FOR s IN 1..5 LOOP
    CONTINUE WHEN EXISTS (SELECT 1 FROM landmarks WHERE realm_id = p_realm AND kind = 'STOREHOUSE' AND cf_district_slot(map_x, map_y) = s);
    nm := (ARRAY['Northwatch', 'Frostcrag', 'Duskmarsh', 'Sunspire', 'Crownlands'])[s] || ' Storehouse';
    base := CASE WHEN s = 5 THEN 2400 ELSE 1200 END;
    guard := CASE WHEN s = 5 THEN 120000 ELSE 40000 END;
    -- an old resource building already in this district becomes its Storehouse (holder and garrison kept)
    SELECT * INTO l FROM landmarks WHERE realm_id = p_realm AND kind = ANY (old) AND cf_district_slot(map_x, map_y) = s
     ORDER BY holder_alliance_id IS NULL, id LIMIT 1;
    IF FOUND THEN
      UPDATE landmarks SET kind = 'STOREHOUSE', resource = 'ALL', name = nm, yield_per_hour = base, guardian_power = guard WHERE id = l.id;
      CONTINUE;
    END IF;
    sp := cf_storehouse_spot(p_realm, s, (ARRAY[150, 750, 150, 750, 530])[s], (ARRAY[150, 150, 750, 750, 370])[s]);
    CONTINUE WHEN sp.x IS NULL;
    -- otherwise a spare old building (unheld first) moves here, emptied
    SELECT * INTO l FROM landmarks WHERE realm_id = p_realm AND kind = ANY (old)
       AND NOT EXISTS (SELECT 1 FROM marches m WHERE m.target_type = 'LANDMARK' AND m.target_id = landmarks.id AND m.status = 'MARCHING')
     ORDER BY holder_alliance_id IS NOT NULL, id LIMIT 1;
    IF FOUND THEN
      PERFORM cf_landmark_release(l.id);
      UPDATE landmarks SET kind = 'STOREHOUSE', resource = 'ALL', name = nm, yield_per_hour = base, guardian_power = guard,
             map_x = sp.x, map_y = sp.y, last_paid_at = now() WHERE id = l.id;
    ELSE
      INSERT INTO landmarks (id, realm_id, name, kind, resource, map_x, map_y, yield_per_hour, guardian_power)
      VALUES (p_realm || ':store' || s, p_realm, nm, 'STOREHOUSE', 'ALL', sp.x, sp.y, base, guard)
      ON CONFLICT (id) DO NOTHING;
    END IF;
  END LOOP;
  -- old buildings left over: garrisons home, removed (unless a march is on its way; the next run gets it)
  FOR l IN SELECT * FROM landmarks WHERE realm_id = p_realm AND kind = ANY (old)
       AND NOT EXISTS (SELECT 1 FROM marches m WHERE m.target_type = 'LANDMARK' AND m.target_id = landmarks.id AND m.status = 'MARCHING') LOOP
    PERFORM cf_landmark_release(l.id);
    DELETE FROM landmarks WHERE id = l.id;
  END LOOP;
END $$;

-- A held Storehouse pays all four resources into the holder's Stronghold Treasury (no garrison needed).
DO $patch$
DECLARE d text := pg_get_functiondef('public.cf_pay_landmark(text)'::regprocedure);
        a text := 'IF v_amount <= 0 THEN RETURN; END IF;';
BEGIN
  IF position('STOREHOUSE' IN d) > 0 THEN RETURN; END IF;
  IF position(a IN d) = 0 THEN RAISE EXCEPTION '186: cf_pay_landmark anchor not found'; END IF;
  EXECUTE replace(d, a, a || '
  IF l.kind = ''STOREHOUSE'' THEN   -- part 186: Food, Wood, Stone, Gold into the Stronghold Treasury
    INSERT INTO citadel_state (alliance_id, food, timber, stone, gold)
    VALUES (l.holder_alliance_id, v_amount, v_amount, floor(v_amount * 0.75), floor(v_amount * 0.35))
    ON CONFLICT (alliance_id) DO UPDATE SET food = citadel_state.food + EXCLUDED.food, timber = citadel_state.timber + EXCLUDED.timber,
      stone = citadel_state.stone + EXCLUDED.stone, gold = citadel_state.gold + EXCLUDED.gold, updated_at = now();
    RETURN;
  END IF;');
END $patch$;

-- New realms get their Storehouses with the district landmarks.
DO $patch$
DECLARE d text := pg_get_functiondef('public.cf_seed_district_landmarks(text)'::regprocedure);
        a text := 'UPDATE district_capitals SET landmark_id = id WHERE realm_id = p_realm AND kind <> ''THRONE'' AND landmark_id IS NULL;';
BEGIN
  IF position('cf_seed_storehouses' IN d) > 0 THEN RETURN; END IF;
  IF position(a IN d) = 0 THEN RAISE EXCEPTION '186: cf_seed_district_landmarks anchor not found'; END IF;
  EXECUTE replace(d, a, a || '
  PERFORM cf_seed_storehouses(p_realm);   -- part 186');
END $patch$;

SELECT cf_seed_storehouses(id) FROM realms WHERE id NOT LIKE 'stress-%';   -- the stress-test realm is left as it is

REVOKE ALL ON FUNCTION cf_spawn_set_district() FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION cf_district_spawn_spot(text, int, int) FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION cf_spawn_in_district(text, text, int, int) FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION cf_landmark_release(text) FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION cf_storehouse_spot(text, int, int, int) FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION cf_seed_storehouses(text) FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION find_map_spawn(text, text, int, text, int, int) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION find_map_spawn(text, text, int, text, int, int) TO authenticated;
