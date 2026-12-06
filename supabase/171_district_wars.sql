-- Part 171: the District War engine (Districts Step 3).
--  * Gates, Capital Keeps and Grand Fortresses become landmarks (same ids), so attacks, garrisons and
--    reinforcements work exactly like today's landmarks.
--  * Realm phase clock: launch -> SEALED (all gates shut), day 8 -> BORDER_WARS (border gates open for capture),
--    day 22 -> CROWNLANDS (Imperial Gates too). Announced in kingdom chat and by mail.
--  * Sieges: an R4/R5 declares, the Siege Window opens 1 h later and lasts 2 h. Outside a window the structure is in
--    Fortified Peace. Hold it 30 min in a row to win, else the longest total hold wins. 24 h cooldown afterwards.
--  * Ruling House: the Keep holder rules the district: +15% production and +5% attack for members living there,
--    2% of what others gather there (paid by the realm, gatherers lose nothing) shared hourly, up to 3 officers.
--    Grand Fortress holders: +20% production, +7% attack for members living in that district.
--  * Coalitions = active alliance pacts: they share gate passage and fight on the same side of a siege.
--  * alliances.home_district, District chat, and the district picker for new and migrating lords.
-- Nothing changes for players until an admin launches a realm (admin_district_launch).

-- ---------- columns and tables ----------
ALTER TABLE landmarks DROP CONSTRAINT IF EXISTS landmarks_kind_check;
ALTER TABLE landmarks ADD CONSTRAINT landmarks_kind_check
  CHECK (kind IN ('MINE','QUARRY','LUMBER','FARM','SHRINE','CITADEL','TURRET','GATE','KEEP','FORTRESS'));
ALTER TABLE border_gates ADD COLUMN IF NOT EXISTS landmark_id text;
ALTER TABLE district_capitals ADD COLUMN IF NOT EXISTS peace_until timestamptz;
ALTER TABLE districts ADD COLUMN IF NOT EXISTS tax_pool jsonb NOT NULL DEFAULT '{}'::jsonb;
ALTER TABLE districts ADD COLUMN IF NOT EXISTS tax_paid_at timestamptz NOT NULL DEFAULT now();
ALTER TABLE districts ADD COLUMN IF NOT EXISTS tax_total bigint NOT NULL DEFAULT 0;
ALTER TABLE alliances ADD COLUMN IF NOT EXISTS home_district int;
ALTER TABLE players ADD COLUMN IF NOT EXISTS district_pick_until timestamptz;
ALTER TABLE chat_messages ADD COLUMN IF NOT EXISTS district_slot int;

DO $c$
DECLARE n text;
BEGIN
  FOR n IN SELECT conname FROM pg_constraint WHERE conrelid = 'chat_messages'::regclass AND contype = 'c'
             AND pg_get_constraintdef(oid) LIKE '%channel%' LOOP
    EXECUTE format('ALTER TABLE chat_messages DROP CONSTRAINT %I', n);
  END LOOP;
END $c$;
ALTER TABLE chat_messages ADD CONSTRAINT chat_messages_channel_check CHECK (channel IN ('WORLD', 'REALM', 'ROOM', 'DISTRICT'));
CREATE INDEX IF NOT EXISTS chat_messages_district_idx ON chat_messages (realm_id, district_slot, created_at DESC) WHERE channel = 'DISTRICT';

CREATE TABLE IF NOT EXISTS district_sieges (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  realm_id text NOT NULL REFERENCES realms(id) ON DELETE CASCADE,
  landmark_id text NOT NULL REFERENCES landmarks(id) ON DELETE CASCADE,
  structure_kind text NOT NULL,              -- GATE / KEEP / FORTRESS
  structure_name text NOT NULL,
  attacker_alliance_id uuid NOT NULL REFERENCES alliances(id) ON DELETE CASCADE,
  defender_alliance_id uuid REFERENCES alliances(id) ON DELETE SET NULL,   -- NULL: its guardians
  declared_by uuid REFERENCES players(id) ON DELETE SET NULL,
  declared_at timestamptz NOT NULL DEFAULT now(),
  window_start timestamptz NOT NULL,
  window_end timestamptz NOT NULL,
  status text NOT NULL DEFAULT 'DECLARED' CHECK (status IN ('DECLARED', 'ACTIVE', 'WON', 'FAILED', 'CANCELLED')),
  att_hold_secs int NOT NULL DEFAULT 0,
  att_hold_since timestamptz,
  last_tick timestamptz,
  ended_at timestamptz
);
CREATE UNIQUE INDEX IF NOT EXISTS district_sieges_one_per_structure ON district_sieges (landmark_id) WHERE status IN ('DECLARED', 'ACTIVE');
CREATE UNIQUE INDEX IF NOT EXISTS district_sieges_one_per_alliance ON district_sieges (attacker_alliance_id) WHERE status IN ('DECLARED', 'ACTIVE');
CREATE INDEX IF NOT EXISTS district_sieges_open ON district_sieges (status) WHERE status IN ('DECLARED', 'ACTIVE');

CREATE TABLE IF NOT EXISTS district_officers (
  realm_id text NOT NULL REFERENCES realms(id) ON DELETE CASCADE,
  slot int NOT NULL,
  title text NOT NULL CHECK (title IN ('MARSHAL', 'STEWARD', 'WARDEN')),
  player_id uuid NOT NULL REFERENCES players(id) ON DELETE CASCADE,
  appointed_at timestamptz NOT NULL DEFAULT now(),
  PRIMARY KEY (realm_id, slot, title)
);

ALTER TABLE district_sieges ENABLE ROW LEVEL SECURITY;
ALTER TABLE district_officers ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS "read sieges" ON district_sieges;
CREATE POLICY "read sieges" ON district_sieges FOR SELECT TO authenticated USING (cf_realm_visible(realm_id));
DROP POLICY IF EXISTS "read officers" ON district_officers;
CREATE POLICY "read officers" ON district_officers FOR SELECT TO authenticated USING (cf_realm_visible(realm_id));
REVOKE INSERT, UPDATE, DELETE ON district_sieges, district_officers FROM anon, authenticated;

-- ---------- structures become landmarks ----------
CREATE OR REPLACE FUNCTION cf_landmark_size(p_kind text) RETURNS integer LANGUAGE sql IMMUTABLE AS
$$ SELECT CASE p_kind WHEN 'CITADEL' THEN 9 WHEN 'GATE' THEN 4 WHEN 'KEEP' THEN 5 WHEN 'FORTRESS' THEN 5 ELSE 3 END $$;

-- guardians a single strong march can beat today (admins can tune them later)
UPDATE border_gates SET guardian_power = CASE level WHEN 1 THEN 90000 ELSE 250000 END;
UPDATE district_capitals SET guardian_power = CASE kind WHEN 'KEEP' THEN 60000 ELSE 150000 END WHERE kind <> 'THRONE';

CREATE OR REPLACE FUNCTION cf_seed_district_landmarks(p_realm text) RETURNS void
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
BEGIN
  INSERT INTO landmarks (id, realm_id, name, kind, resource, map_x, map_y, yield_per_hour, guardian_power)
  SELECT g.id, g.realm_id, g.name, 'GATE', NULL, g.gx, g.gy, 0, g.guardian_power FROM border_gates g WHERE g.realm_id = p_realm
  ON CONFLICT (id) DO NOTHING;
  INSERT INTO landmarks (id, realm_id, name, kind, resource, map_x, map_y, yield_per_hour, guardian_power)
  SELECT c.id, c.realm_id, c.name, CASE c.kind WHEN 'KEEP' THEN 'KEEP' ELSE 'FORTRESS' END, NULL, c.gx, c.gy, 0, c.guardian_power
    FROM district_capitals c WHERE c.realm_id = p_realm AND c.kind <> 'THRONE'
  ON CONFLICT (id) DO NOTHING;
  UPDATE border_gates SET landmark_id = id WHERE realm_id = p_realm AND landmark_id IS NULL;
  UPDATE district_capitals SET landmark_id = id WHERE realm_id = p_realm AND kind <> 'THRONE' AND landmark_id IS NULL;
END $$;

CREATE OR REPLACE FUNCTION cf_seed_districts_trg() RETURNS trigger
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
BEGIN PERFORM cf_seed_districts(NEW.id); PERFORM cf_seed_district_landmarks(NEW.id); RETURN NULL; END $$;

SELECT cf_seed_district_landmarks(id) FROM realms;

-- bots leave district structures alone until Step 6 teaches them sieges
DO $patch$
DECLARE f record; d text;
BEGIN
  FOR f IN SELECT p.oid FROM pg_proc p WHERE p.pronamespace = 'public'::regnamespace AND p.proname ~ '^cf_bot'
             AND pg_get_functiondef(p.oid) ~ 'FROM landmarks l\M' LOOP
    d := pg_get_functiondef(f.oid);
    IF position('dw_skip' IN d) = 0 THEN
      d := regexp_replace(d, 'FROM landmarks l\M', 'FROM landmarks l JOIN LATERAL (SELECT 1) dw_skip ON l.kind NOT IN (''GATE'', ''KEEP'', ''FORTRESS'')', 'g');
      EXECUTE d;
    END IF;
  END LOOP;
END $patch$;

-- ---------- home district ----------
CREATE OR REPLACE FUNCTION cf_alliance_home_trg() RETURNS trigger
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
BEGIN
  IF NEW.home_district IS NULL THEN
    SELECT cf_district_slot(pos_x / 14, pos_y / 14) INTO NEW.home_district FROM players WHERE id = NEW.leader_id;
  END IF;
  RETURN NEW;
END $$;
DROP TRIGGER IF EXISTS cf_alliance_home ON alliances;
CREATE TRIGGER cf_alliance_home BEFORE INSERT ON alliances FOR EACH ROW EXECUTE FUNCTION cf_alliance_home_trg();

-- building the Alliance Fortress (stronghold) makes its district home
CREATE OR REPLACE FUNCTION cf_stronghold_home_trg() RETURNS trigger
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
BEGIN
  UPDATE alliances SET home_district = cf_district_slot(NEW.pos_x / 14, NEW.pos_y / 14) WHERE id = NEW.alliance_id;
  RETURN NULL;
END $$;
DROP TRIGGER IF EXISTS cf_stronghold_home ON strongholds;
CREATE TRIGGER cf_stronghold_home AFTER INSERT ON strongholds FOR EACH ROW EXECUTE FUNCTION cf_stronghold_home_trg();

UPDATE alliances a SET home_district = coalesce(
    (SELECT cf_district_slot(s.pos_x / 14, s.pos_y / 14) FROM strongholds s WHERE s.alliance_id = a.id ORDER BY s.created_at LIMIT 1),
    (SELECT cf_district_slot(p.pos_x / 14, p.pos_y / 14) FROM players p WHERE p.id = a.leader_id))
 WHERE a.home_district IS NULL;

-- ---------- helpers ----------
CREATE OR REPLACE FUNCTION cf_district_anchor(p_slot int, OUT x int, OUT y int) RETURNS record
LANGUAGE sql IMMUTABLE AS $$
  SELECT v.sx * 14 + 7, v.sy * 14 + 7 FROM (VALUES (1, 200, 200), (2, 700, 200), (3, 200, 700), (4, 700, 700), (5, 450, 360)) v(s, sx, sy)
   WHERE v.s = p_slot
$$;

-- the two districts a gate joins, when (sx, sy) is a gate square; NULL otherwise
CREATE OR REPLACE FUNCTION cf_gate_box_slots(sx int, sy int) RETURNS int[]
LANGUAGE sql IMMUTABLE AS $$
  SELECT ARRAY[g.a, g.b] FROM cf_gate_defs() g WHERE sx BETWEEN g.cx - 2 AND g.cx + 1 AND sy BETWEEN g.cy - 2 AND g.cy + 1 LIMIT 1
$$;

CREATE OR REPLACE FUNCTION cf_district_humans(p_realm text, p_slot int) RETURNS int
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public AS $$
  SELECT count(*)::int FROM players p WHERE p.home_realm_id = p_realm AND NOT p.is_bot AND cf_district_slot(p.pos_x / 14, p.pos_y / 14) = p_slot
$$;

CREATE OR REPLACE FUNCTION cf_emptiest_district(p_realm text) RETURNS int
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public AS $$
  SELECT coalesce((SELECT d.slot FROM districts d WHERE d.realm_id = p_realm AND d.kind = 'OUTER' AND cf_district_humans(p_realm, d.slot) < d.cap
                    ORDER BY cf_district_humans(p_realm, d.slot), random() LIMIT 1), 1)
$$;

CREATE OR REPLACE FUNCTION cf_castle_spot_in_slot(p_realm text, p_me uuid, p_slot int, OUT x int, OUT y int) RETURNS record
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE s record; i int;
BEGIN
  FOR i IN 1..60 LOOP
    s := cf_castle_spot_outer(p_realm, p_me);
    CONTINUE WHEN s.x IS NULL;
    IF cf_district_slot(s.x / 14, s.y / 14) = p_slot THEN x := s.x; y := s.y; RETURN; END IF;
  END LOOP;
END $$;

-- Herald lines in kingdom and district chat
CREATE OR REPLACE FUNCTION cf_realm_post(p_realm text, p_body text) RETURNS void
LANGUAGE sql SECURITY DEFINER SET search_path = public AS $$
  INSERT INTO chat_messages (channel, realm_id, sender_name, sender_vip, kind, body)
  VALUES ('REALM', p_realm, 'Herald', 0, 'ANNOUNCE', left(p_body, 300))
$$;
CREATE OR REPLACE FUNCTION cf_district_post(p_realm text, p_slot int, p_body text) RETURNS void
LANGUAGE sql SECURITY DEFINER SET search_path = public AS $$
  INSERT INTO chat_messages (channel, realm_id, district_slot, sender_name, sender_vip, kind, body)
  VALUES ('DISTRICT', p_realm, p_slot, 'Herald', 0, 'SYSTEM', left(p_body, 300))
$$;

CREATE OR REPLACE FUNCTION cf_structure_slots(p_landmark text) RETURNS int[]
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public AS $$
  SELECT coalesce((SELECT ARRAY[a_slot, b_slot] FROM border_gates WHERE id = p_landmark),
                  (SELECT ARRAY[slot] FROM district_capitals WHERE id = p_landmark), ARRAY[]::int[])
$$;

CREATE OR REPLACE FUNCTION cf_siege_post(p_landmark text, p_body text) RETURNS void
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE s int; r text := (SELECT realm_id FROM landmarks WHERE id = p_landmark);
BEGIN
  FOREACH s IN ARRAY cf_structure_slots(p_landmark) LOOP PERFORM cf_district_post(r, s, p_body); END LOOP;
END $$;

CREATE OR REPLACE FUNCTION cf_tag(p_alliance uuid) RETURNS text
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public AS $$
  SELECT coalesce((SELECT '[' || tag || ']' FROM alliances WHERE id = p_alliance), 'the guardians')
$$;

-- ---------- chat: the District channel ----------
CREATE OR REPLACE FUNCTION cf_chat_district_trg() RETURNS trigger
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
BEGIN
  IF NEW.channel = 'DISTRICT' AND NEW.district_slot IS NULL THEN
    SELECT home_realm_id, cf_district_slot(pos_x / 14, pos_y / 14) INTO NEW.realm_id, NEW.district_slot FROM players WHERE id = NEW.sender_id;
  END IF;
  RETURN NEW;
END $$;
DROP TRIGGER IF EXISTS cf_chat_district ON chat_messages;
CREATE TRIGGER cf_chat_district BEFORE INSERT ON chat_messages FOR EACH ROW EXECUTE FUNCTION cf_chat_district_trg();

DO $patch$
DECLARE d text := pg_get_functiondef('send_chat(text,text,uuid)'::regprocedure);
BEGIN
  IF position('DISTRICT' IN d) = 0 THEN
    d := replace(d, 'IF p_channel NOT IN (''WORLD'',''REALM'',''ROOM'')', 'IF p_channel NOT IN (''WORLD'',''REALM'',''ROOM'',''DISTRICT'')');
    IF position('DISTRICT' IN d) = 0 THEN RAISE EXCEPTION 'part 171: send_chat pattern not found'; END IF;
    EXECUTE d;
  END IF;
END $patch$;

DROP POLICY IF EXISTS "chat I can see" ON chat_messages;
CREATE POLICY "chat I can see" ON chat_messages FOR SELECT TO authenticated USING (
  channel = 'WORLD'
  OR (channel = 'REALM' AND realm_id = (SELECT players.home_realm_id FROM players WHERE players.id = (SELECT auth.uid())))
  OR (channel = 'ROOM' AND cf_in_room(room_id))
  OR (channel = 'DISTRICT' AND (realm_id, district_slot) = (SELECT p.home_realm_id, cf_district_slot(p.pos_x / 14, p.pos_y / 14)
                                                              FROM players p WHERE p.id = (SELECT auth.uid()))));

-- ---------- routing: coalitions share gates, and a gate square belongs to both its sides ----------
CREATE OR REPLACE FUNCTION cf_route_units_s(p_realm text, p_alliance uuid, p_admin boolean, x1 int, y1 int, x2 int, y2 int, s1 int, s2 int)
RETURNS numeric LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public AS $$
  WITH RECURSIVE g AS (
    SELECT code, a_slot, b_slot, gx * 14 + 7 AS cx, gy * 14 + 7 AS cy FROM border_gates
     WHERE realm_id = p_realm
       AND (p_admin OR state = 'OPEN'
            OR (state = 'HELD' AND p_alliance IS NOT NULL AND (holder_alliance_id = p_alliance OR cf_at_peace(holder_alliance_id, p_alliance))))
  ), walk (slot, px, py, dist, used, depth) AS (
    SELECT s1, x1::numeric, y1::numeric, 0::numeric, ARRAY[]::text[], 0
    UNION ALL
    SELECT CASE WHEN g.a_slot = w.slot THEN g.b_slot ELSE g.a_slot END, g.cx::numeric, g.cy::numeric,
           w.dist + sqrt(power(g.cx - w.px, 2) + power(g.cy - w.py, 2)), w.used || g.code, w.depth + 1
      FROM walk w JOIN g ON (g.a_slot = w.slot OR g.b_slot = w.slot) AND NOT (g.code = ANY (w.used))
     WHERE w.depth < 4 AND w.slot <> s2
  )
  SELECT min(dist + sqrt(power(x2 - px, 2) + power(y2 - py, 2))) FROM walk WHERE slot = s2
$$;

CREATE OR REPLACE FUNCTION cf_route_units(p_realm text, p_alliance uuid, p_admin boolean, x1 int, y1 int, x2 int, y2 int)
RETURNS numeric LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public AS $$
  SELECT cf_route_units_s(p_realm, p_alliance, p_admin, x1, y1, x2, y2, cf_district_slot(x1 / 14, y1 / 14), cf_district_slot(x2 / 14, y2 / 14))
$$;

CREATE OR REPLACE FUNCTION cf_march_units(x1 int, y1 int, x2 int, y2 int, p_alliance uuid) RETURNS numeric
LANGUAGE plpgsql STABLE SECURITY DEFINER SET search_path = public AS $$
DECLARE v_realm text; v_admin boolean; d numeric; best numeric; a int; b int;
  straight numeric := sqrt(power(x2 - x1, 2) + power(y2 - y1, 2));
  f int[] := coalesce(cf_gate_box_slots(x1 / 14, y1 / 14), ARRAY[cf_district_slot(x1 / 14, y1 / 14)]);
  t int[] := coalesce(cf_gate_box_slots(x2 / 14, y2 / 14), ARRAY[cf_district_slot(x2 / 14, y2 / 14)]);
BEGIN
  IF f && t THEN RETURN straight; END IF;   -- same district, or a gate seen from either of its sides
  SELECT coalesce(p.active_visit_realm_id, p.home_realm_id), EXISTS (SELECT 1 FROM admins ad WHERE ad.player_id = p.id)
    INTO v_realm, v_admin FROM players p WHERE p.id = auth.uid();
  IF v_realm IS NULL OR NOT EXISTS (SELECT 1 FROM border_gates WHERE realm_id = v_realm) THEN RETURN straight; END IF;
  FOREACH a IN ARRAY f LOOP
    FOREACH b IN ARRAY t LOOP
      d := cf_route_units_s(v_realm, p_alliance, v_admin, x1, y1, x2, y2, a, b);
      IF d IS NOT NULL AND (best IS NULL OR d < best) THEN best := d; END IF;
    END LOOP;
  END LOOP;
  IF best IS NULL THEN
    RAISE EXCEPTION 'The way is shut. Capture the % first.', cf_route_blocker(v_realm, x1, y1, x2, y2);
  END IF;
  RETURN best;
END $$;

-- ---------- sieges ----------
-- May this alliance strike this structure right now? Only inside an open Siege Window, for either side.
CREATE OR REPLACE FUNCTION cf_siege_open_for(p_landmark text, p_alliance uuid) RETURNS boolean
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public AS $$
  SELECT p_alliance IS NOT NULL AND EXISTS (
    SELECT 1 FROM district_sieges s WHERE s.landmark_id = p_landmark AND s.status = 'ACTIVE'
       AND (s.attacker_alliance_id = p_alliance OR cf_at_peace(s.attacker_alliance_id, p_alliance)
            OR s.defender_alliance_id = p_alliance OR cf_at_peace(s.defender_alliance_id, p_alliance)))
$$;

DO $patch$
DECLARE d text := pg_get_functiondef('cf_landmark_target(players,text,text)'::regprocedure);
BEGIN
  IF position('cf_siege_open_for' IN d) = 0 THEN
    d := replace(d, 'x := l.map_x * 14; y := l.map_y * 14; tname := l.name;',
'IF l.kind IN (''GATE'', ''KEEP'', ''FORTRESS'') AND p_type = ''RAID'' AND NOT cf_siege_open_for(l.id, p_src.alliance_id) THEN   -- part 171
RAISE EXCEPTION ''% rests in Fortified Peace. Declare a siege: attacks land only in its Siege Window.'', l.name;
END IF;
x := l.map_x * 14; y := l.map_y * 14; tname := l.name;');
    IF position('cf_siege_open_for' IN d) = 0 THEN RAISE EXCEPTION 'part 171: cf_landmark_target pattern not found'; END IF;
    EXECUTE d;
  END IF;
  d := pg_get_functiondef('cf_resolve_landmark_march(uuid)'::regprocedure);
  IF position('cf_siege_open_for' IN d) = 0 THEN
    d := replace(d, 'IF l.kind = ''CITADEL'' AND m.march_type <> ''REINFORCE'' THEN PERFORM cf_citadel_march(m, att, l); RETURN; END IF;',
'IF l.kind = ''CITADEL'' AND m.march_type <> ''REINFORCE'' THEN PERFORM cf_citadel_march(m, att, l); RETURN; END IF;
-- part 171: a district structure can only be struck inside an open Siege Window
IF l.kind IN (''GATE'', ''KEEP'', ''FORTRESS'') AND m.march_type <> ''REINFORCE'' AND NOT cf_siege_open_for(l.id, att.alliance_id) THEN
PERFORM cf_march_home(m, m.troops_json); RETURN;
END IF;');
    IF position('cf_siege_open_for' IN d) = 0 THEN RAISE EXCEPTION 'part 171: cf_resolve_landmark_march pattern not found'; END IF;
    EXECUTE d;
  END IF;
END $patch$;

CREATE OR REPLACE FUNCTION declare_siege(p_landmark text) RETURNS jsonb
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE me players := cf_me_for_update(); l landmarks; ws realm_war_state; g border_gates; c district_capitals;
  my_slot int; ok boolean := false; v_peace timestamptz; v_id uuid; s int; a record; v_open timestamptz; v_close timestamptz;
BEGIN
  IF me.alliance_id IS NULL OR me.alliance_role NOT IN ('LEADER', 'OFFICER') THEN
    RAISE EXCEPTION 'Only your alliance leader or officers can declare a siege.';
  END IF;
  SELECT * INTO l FROM landmarks WHERE id = p_landmark FOR UPDATE;
  IF NOT FOUND OR l.kind NOT IN ('GATE', 'KEEP', 'FORTRESS') THEN
    RAISE EXCEPTION 'Sieges are declared on gates, Capital Keeps and Grand Fortresses.';
  END IF;
  IF l.realm_id <> me.home_realm_id THEN RAISE EXCEPTION '% is in another realm.', l.name; END IF;
  SELECT * INTO ws FROM realm_war_state WHERE realm_id = l.realm_id;
  IF ws.launched_at IS NULL THEN RAISE EXCEPTION 'The District Wars have not begun in this realm yet.'; END IF;
  IF l.holder_alliance_id IS NOT NULL AND (l.holder_alliance_id = me.alliance_id OR cf_at_peace(me.alliance_id, l.holder_alliance_id)) THEN
    RAISE EXCEPTION '% is already held by your side.', l.name;
  END IF;
  IF EXISTS (SELECT 1 FROM district_sieges WHERE landmark_id = l.id AND status IN ('DECLARED', 'ACTIVE')) THEN
    RAISE EXCEPTION 'A siege on % is already declared.', l.name;
  END IF;
  IF EXISTS (SELECT 1 FROM district_sieges WHERE attacker_alliance_id = me.alliance_id AND status IN ('DECLARED', 'ACTIVE')) THEN
    RAISE EXCEPTION 'Your alliance already has a siege declared. Finish it first.';
  END IF;

  my_slot := cf_district_slot(me.pos_x / 14, me.pos_y / 14);
  IF l.kind = 'GATE' THEN
    SELECT * INTO g FROM border_gates WHERE id = l.id;
    IF g.state = 'SEALED' THEN
      RAISE EXCEPTION '% stays sealed until %.', l.name,
        CASE g.level WHEN 1 THEN 'the Border Wars (day 8)' ELSE 'the Crownlands Conquest (day 22)' END;
    END IF;
    v_peace := g.peace_until;
    FOREACH s IN ARRAY ARRAY[g.a_slot, g.b_slot] LOOP
      a := cf_district_anchor(s);
      ok := ok OR my_slot = s OR cf_route_units(l.realm_id, me.alliance_id, false, me.pos_x, me.pos_y, a.x, a.y) IS NOT NULL;
    END LOOP;
  ELSE
    SELECT * INTO c FROM district_capitals WHERE id = l.id;
    IF c.kind = 'GRAND_FORTRESS' AND ws.phase = 'SEALED' THEN
      RAISE EXCEPTION 'Grand Fortresses can be besieged from the Border Wars (day 8).';
    END IF;
    IF c.kind = 'KEEP' AND ws.phase = 'SEALED' AND (SELECT home_district FROM alliances WHERE id = me.alliance_id) IS DISTINCT FROM c.slot THEN
      RAISE EXCEPTION 'While the gates are sealed, only alliances whose home is % can besiege its Keep.',
        (SELECT name FROM districts WHERE realm_id = l.realm_id AND slot = c.slot);
    END IF;
    v_peace := c.peace_until;
    ok := my_slot = c.slot OR cf_route_units(l.realm_id, me.alliance_id, false, me.pos_x, me.pos_y, c.gx * 14 + 7, c.gy * 14 + 7) IS NOT NULL;
  END IF;
  IF v_peace > now() THEN
    RAISE EXCEPTION '% rests in Fortified Peace until % UTC.', l.name, to_char(v_peace AT TIME ZONE 'UTC', 'Dy HH24:MI');
  END IF;
  IF NOT ok THEN RAISE EXCEPTION 'Your side holds no way through the gates to %.', l.name; END IF;

  v_open := now() + interval '1 hour'; v_close := v_open + interval '2 hours';
  INSERT INTO district_sieges (realm_id, landmark_id, structure_kind, structure_name, attacker_alliance_id, defender_alliance_id,
                               declared_by, window_start, window_end)
  VALUES (l.realm_id, l.id, l.kind, l.name, me.alliance_id, l.holder_alliance_id, me.id, v_open, v_close)
  RETURNING id INTO v_id;

  PERFORM cf_herald_with_allies(me.alliance_id, format('%s declared a siege on %s! The Siege Window opens at %s UTC and lasts 2 hours: hold it 30 minutes in a row to take it.',
    me.username, l.name, to_char(v_open AT TIME ZONE 'UTC', 'HH24:MI')));
  IF l.holder_alliance_id IS NOT NULL THEN
    PERFORM cf_herald_with_allies(l.holder_alliance_id, format('%s declared a siege on our %s! Their window opens at %s UTC. Reinforce the garrison.',
      cf_tag(me.alliance_id), l.name, to_char(v_open AT TIME ZONE 'UTC', 'HH24:MI')));
  END IF;
  PERFORM cf_siege_post(l.id, format('%s declared a siege on %s. Siege Window %s-%s UTC.', cf_tag(me.alliance_id), l.name,
    to_char(v_open AT TIME ZONE 'UTC', 'HH24:MI'), to_char(v_close AT TIME ZONE 'UTC', 'HH24:MI')));
  RETURN jsonb_build_object('id', v_id, 'window_start', v_open, 'window_end', v_close);
END $$;

-- Ends a siege: the structure goes to the winner (or back to its guardians), the losers' garrisons march home.
CREATE OR REPLACE FUNCTION cf_end_siege(p_siege uuid, p_won boolean) RETURNS void
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE s district_sieges; l landmarks; g landmark_garrisons; winner uuid; v_holder uuid; v_old_ruler uuid; v_dname text;
BEGIN
  SELECT * INTO s FROM district_sieges WHERE id = p_siege FOR UPDATE;
  IF NOT FOUND OR s.status NOT IN ('DECLARED', 'ACTIVE') THEN RETURN; END IF;
  SELECT * INTO l FROM landmarks WHERE id = s.landmark_id FOR UPDATE;
  winner := CASE WHEN p_won THEN s.attacker_alliance_id ELSE s.defender_alliance_id END;
  v_holder := CASE WHEN winner IS NOT NULL AND l.holder_alliance_id IS NOT NULL
                    AND (l.holder_alliance_id = winner OR cf_at_peace(l.holder_alliance_id, winner)) THEN l.holder_alliance_id ELSE winner END;
  IF l.holder_alliance_id IS DISTINCT FROM v_holder THEN
    FOR g IN SELECT * FROM landmark_garrisons WHERE landmark_id = l.id FOR UPDATE LOOP
      PERFORM cf_return_troops(g.player_id, g.troops_json);
      DELETE FROM landmark_garrisons WHERE id = g.id;
    END LOOP;
    UPDATE landmarks SET holder_alliance_id = v_holder, holder_since = now(), last_paid_at = now() WHERE id = l.id;
  END IF;

  IF l.kind = 'GATE' THEN
    UPDATE border_gates SET holder_alliance_id = v_holder, state = CASE WHEN v_holder IS NULL THEN 'OPEN' ELSE 'HELD' END,
                            peace_until = now() + interval '24 hours'
     WHERE id = l.id;
  ELSE
    UPDATE district_capitals SET holder_alliance_id = v_holder, peace_until = now() + interval '24 hours' WHERE id = l.id;
    IF l.kind = 'KEEP' THEN
      SELECT ruler_alliance_id, name INTO v_old_ruler, v_dname FROM districts d
       WHERE d.realm_id = l.realm_id AND d.slot = (SELECT slot FROM district_capitals WHERE id = l.id);
      IF v_old_ruler IS DISTINCT FROM v_holder THEN
        UPDATE districts SET ruler_alliance_id = v_holder, ruled_since = CASE WHEN v_holder IS NULL THEN NULL ELSE now() END
         WHERE realm_id = l.realm_id AND slot = (SELECT slot FROM district_capitals WHERE id = l.id);
        DELETE FROM district_officers WHERE realm_id = l.realm_id AND slot = (SELECT slot FROM district_capitals WHERE id = l.id);
        IF v_holder IS NOT NULL THEN
          PERFORM cf_realm_post(l.realm_id, format('%s is now the Ruling House of %s!', cf_tag(v_holder), v_dname));
        END IF;
      END IF;
    END IF;
  END IF;

  UPDATE district_sieges SET status = CASE WHEN p_won THEN 'WON' ELSE 'FAILED' END, ended_at = now() WHERE id = s.id;
  IF p_won THEN
    PERFORM cf_herald_with_allies(s.attacker_alliance_id, format('Victory! %s is ours. It rests in Fortified Peace for 24 hours.', l.name));
    IF s.defender_alliance_id IS NOT NULL THEN PERFORM cf_herald_with_allies(s.defender_alliance_id, format('%s fell to %s.', l.name, cf_tag(s.attacker_alliance_id))); END IF;
    PERFORM cf_siege_post(l.id, format('%s took %s.', cf_tag(s.attacker_alliance_id), l.name));
  ELSE
    PERFORM cf_herald_with_allies(s.attacker_alliance_id, format('The siege of %s failed.', l.name));
    IF s.defender_alliance_id IS NOT NULL THEN PERFORM cf_herald_with_allies(s.defender_alliance_id, format('We held %s against %s!', l.name, cf_tag(s.attacker_alliance_id))); END IF;
    PERFORM cf_siege_post(l.id, format('%s held %s against %s.', cf_tag(s.defender_alliance_id), l.name, cf_tag(s.attacker_alliance_id)));
  END IF;
END $$;

-- ---------- the phase clock ----------
CREATE OR REPLACE FUNCTION cf_district_phase(p_realm text, p_phase text) RETURNS void
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE v_subject text; v_body text; p record; s int;
BEGIN
  UPDATE realm_war_state SET phase = p_phase, phase_started_at = now() WHERE realm_id = p_realm;
  IF p_phase = 'PREVIEW' THEN
    UPDATE border_gates SET state = CASE WHEN holder_alliance_id IS NULL THEN 'OPEN' ELSE 'HELD' END WHERE realm_id = p_realm;
    RETURN;
  ELSIF p_phase = 'SEALED' THEN
    UPDATE border_gates SET state = 'SEALED' WHERE realm_id = p_realm;
    v_subject := 'The District Wars begin';
    v_body := 'Every gate between the districts is sealed for 7 days. Unite your district: an alliance leader or officer can declare a siege on its Capital Keep. The Keep''s holder becomes its Ruling House: +15% production, +5% attack, and a share of the district''s gathering.';
  ELSIF p_phase = 'BORDER_WARS' THEN
    UPDATE border_gates SET state = CASE WHEN holder_alliance_id IS NULL THEN 'OPEN' ELSE 'HELD' END WHERE realm_id = p_realm AND level = 1;
    v_subject := 'The Border Wars begin';
    v_body := 'The four Border Gates have unsealed. Besiege a gate to hold the way between districts, and contest the Grand Fortresses on the inner edges. The Imperial Gates stay sealed until day 22.';
  ELSE
    UPDATE border_gates SET state = CASE WHEN holder_alliance_id IS NULL THEN 'OPEN' ELSE 'HELD' END WHERE realm_id = p_realm;
    v_subject := 'The Crownlands Conquest begins';
    v_body := 'The Imperial Gates have opened. The way to the Realm Throne is through them: take one, then take the Throne.';
  END IF;
  PERFORM cf_realm_post(p_realm, v_subject || '! ' || v_body);
  FOR s IN 1..5 LOOP PERFORM cf_district_post(p_realm, s, v_subject || '!'); END LOOP;
  FOR p IN SELECT id FROM players WHERE home_realm_id = p_realm AND NOT is_bot LOOP
    PERFORM cf_system_mail(p.id, v_subject, v_body);
  END LOOP;
END $$;

-- ---------- the Ruling House ----------
CREATE OR REPLACE FUNCTION cf_district_pct(p_player uuid, p_kind text) RETURNS integer
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public AS $$
  SELECT CASE WHEN p_kind NOT IN ('prod', 'atk') THEN 0 ELSE coalesce((
    SELECT sum(CASE c.kind WHEN 'KEEP' THEN CASE p_kind WHEN 'prod' THEN 15 ELSE 5 END
                           ELSE CASE p_kind WHEN 'prod' THEN 20 ELSE 7 END END)
      FROM players p
      JOIN district_capitals c ON c.realm_id = p.home_realm_id AND c.kind IN ('KEEP', 'GRAND_FORTRESS')
                              AND c.slot = cf_district_slot(p.pos_x / 14, p.pos_y / 14) AND c.holder_alliance_id = p.alliance_id
     WHERE p.id = p_player AND p.alliance_id IS NOT NULL AND cf_district_launched(p.home_realm_id)), 0)::int END
$$;

DO $patch$
DECLARE d text := pg_get_functiondef('cf_title_pct(uuid,text)'::regprocedure);
BEGIN
  IF position('cf_district_pct' IN d) = 0 THEN
    d := replace(d, '+ coalesce(cf_decor_pct(p_player, p_kind), 0)',
                    '+ coalesce(cf_decor_pct(p_player, p_kind), 0) + cf_district_pct(p_player, p_kind)   -- part 171: Ruling House');
    IF position('cf_district_pct' IN d) = 0 THEN RAISE EXCEPTION 'part 171: cf_title_pct pattern not found'; END IF;
    EXECUTE d;
  END IF;
END $patch$;

-- 2% of what other alliances gather in a ruled district goes into its tax pool (the realm pays it; gatherers lose nothing)
CREATE OR REPLACE FUNCTION cf_district_tax_trg() RETURNS trigger
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE tx int; ty int; d districts; f bigint; t bigint; s bigint; g bigint;
BEGIN
  IF NEW.march_id IS NULL OR NOT cf_district_launched(NEW.realm_id) THEN RETURN NULL; END IF;
  SELECT target_x, target_y INTO tx, ty FROM marches WHERE id = NEW.march_id;
  IF tx IS NULL THEN RETURN NULL; END IF;
  SELECT * INTO d FROM districts WHERE realm_id = NEW.realm_id AND slot = cf_district_slot(tx / 14, ty / 14);
  IF NOT FOUND OR d.ruler_alliance_id IS NULL OR d.ruler_alliance_id = NEW.attacker_alliance_id
     OR cf_at_peace(d.ruler_alliance_id, NEW.attacker_alliance_id) THEN RETURN NULL; END IF;
  f := floor(coalesce(NEW.loot_food, 0) * 0.02); t := floor(coalesce(NEW.loot_timber, 0) * 0.02);
  s := floor(coalesce(NEW.loot_stone, 0) * 0.02); g := floor(coalesce(NEW.loot_gold, 0) * 0.02);
  IF f + t + s + g <= 0 THEN RETURN NULL; END IF;
  UPDATE districts SET tax_total = tax_total + f + t + s + g, tax_pool = jsonb_build_object(
      'food', coalesce((tax_pool->>'food')::bigint, 0) + f, 'timber', coalesce((tax_pool->>'timber')::bigint, 0) + t,
      'stone', coalesce((tax_pool->>'stone')::bigint, 0) + s, 'gold', coalesce((tax_pool->>'gold')::bigint, 0) + g)
   WHERE id = d.id;
  RETURN NULL;
END $$;
DROP TRIGGER IF EXISTS cf_district_tax ON battle_logs;
CREATE TRIGGER cf_district_tax AFTER INSERT ON battle_logs FOR EACH ROW WHEN (NEW.battle_type = 'GATHER') EXECUTE FUNCTION cf_district_tax_trg();

-- hourly: the pool is shared by the Ruling House's members living in the district (else all its members in the realm)
CREATE OR REPLACE FUNCTION cf_pay_district_taxes() RETURNS void
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE d districts; n int; f bigint; t bigint; s bigint; g bigint; here boolean;
BEGIN
  FOR d IN SELECT * FROM districts WHERE ruler_alliance_id IS NOT NULL AND tax_paid_at <= now() - interval '1 hour'
             AND tax_pool <> '{}'::jsonb FOR UPDATE SKIP LOCKED LOOP
    SELECT count(*) INTO n FROM players WHERE alliance_id = d.ruler_alliance_id AND home_realm_id = d.realm_id
       AND cf_district_slot(pos_x / 14, pos_y / 14) = d.slot;
    here := n > 0;
    IF NOT here THEN SELECT count(*) INTO n FROM players WHERE alliance_id = d.ruler_alliance_id AND home_realm_id = d.realm_id; END IF;
    UPDATE districts SET tax_pool = '{}'::jsonb, tax_paid_at = now() WHERE id = d.id;
    CONTINUE WHEN n = 0;
    f := coalesce((d.tax_pool->>'food')::bigint, 0) / n; t := coalesce((d.tax_pool->>'timber')::bigint, 0) / n;
    s := coalesce((d.tax_pool->>'stone')::bigint, 0) / n; g := coalesce((d.tax_pool->>'gold')::bigint, 0) / n;
    UPDATE players SET food = food + f, timber = timber + t, stone = stone + s, gold = gold + g
     WHERE alliance_id = d.ruler_alliance_id AND home_realm_id = d.realm_id
       AND (NOT here OR cf_district_slot(pos_x / 14, pos_y / 14) = d.slot);
  END LOOP;
END $$;

CREATE OR REPLACE FUNCTION appoint_district_officer(p_slot int, p_title text, p_player uuid) RETURNS void
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE me players := cf_me_for_update(); d districts; t text := upper(coalesce(p_title, ''));
BEGIN
  SELECT * INTO d FROM districts WHERE realm_id = me.home_realm_id AND slot = p_slot;
  IF NOT FOUND OR d.ruler_alliance_id IS NULL OR d.ruler_alliance_id IS DISTINCT FROM me.alliance_id OR me.alliance_role <> 'LEADER' THEN
    RAISE EXCEPTION 'Only the leader of the Ruling House can name district officers.';
  END IF;
  IF t NOT IN ('MARSHAL', 'STEWARD', 'WARDEN') THEN RAISE EXCEPTION 'Titles are Marshal, Steward and Warden.'; END IF;
  IF p_player IS NULL THEN
    DELETE FROM district_officers WHERE realm_id = d.realm_id AND slot = d.slot AND title = t;
    RETURN;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM players WHERE id = p_player AND alliance_id = me.alliance_id) THEN
    RAISE EXCEPTION 'Officers must be members of your alliance.';
  END IF;
  DELETE FROM district_officers WHERE realm_id = d.realm_id AND slot = d.slot AND player_id = p_player;
  INSERT INTO district_officers (realm_id, slot, title, player_id) VALUES (d.realm_id, d.slot, t, p_player)
  ON CONFLICT (realm_id, slot, title) DO UPDATE SET player_id = EXCLUDED.player_id, appointed_at = now();
  PERFORM cf_district_post(d.realm_id, d.slot, format('%s is now %s of %s.', (SELECT username FROM players WHERE id = p_player), initcap(t), d.name));
END $$;

-- ---------- the tick (every minute) ----------
CREATE OR REPLACE FUNCTION cf_district_tick() RETURNS int
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE w realm_war_state; s district_sieges; v_holder uuid; v_el int; n int := 0;
BEGIN
  FOR w IN SELECT * FROM realm_war_state WHERE launched_at IS NOT NULL AND phase IN ('SEALED', 'BORDER_WARS') FOR UPDATE SKIP LOCKED LOOP
    IF w.phase = 'SEALED' AND now() >= w.launched_at + interval '7 days' THEN
      PERFORM cf_district_phase(w.realm_id, 'BORDER_WARS'); n := n + 1;
    ELSIF w.phase = 'BORDER_WARS' AND now() >= w.launched_at + interval '21 days' THEN
      PERFORM cf_district_phase(w.realm_id, 'CROWNLANDS'); n := n + 1;
    END IF;
  END LOOP;

  FOR s IN SELECT * FROM district_sieges WHERE status = 'DECLARED' AND window_start <= now() FOR UPDATE SKIP LOCKED LOOP
    UPDATE district_sieges SET status = 'ACTIVE', last_tick = window_start WHERE id = s.id;
    PERFORM cf_herald_with_allies(s.attacker_alliance_id, format('The Siege Window on %s is open! Take it and hold it 30 minutes in a row.', s.structure_name));
    IF s.defender_alliance_id IS NOT NULL THEN
      PERFORM cf_herald_with_allies(s.defender_alliance_id, format('%s storm %s now! The window closes at %s UTC.',
        cf_tag(s.attacker_alliance_id), s.structure_name, to_char(s.window_end AT TIME ZONE 'UTC', 'HH24:MI')));
    END IF;
    PERFORM cf_siege_post(s.landmark_id, format('The Siege Window on %s is open until %s UTC.', s.structure_name, to_char(s.window_end AT TIME ZONE 'UTC', 'HH24:MI')));
    n := n + 1;
  END LOOP;

  FOR s IN SELECT * FROM district_sieges WHERE status = 'ACTIVE' FOR UPDATE SKIP LOCKED LOOP
    SELECT holder_alliance_id INTO v_holder FROM landmarks WHERE id = s.landmark_id;
    v_el := greatest(0, floor(extract(epoch FROM least(now(), s.window_end) - coalesce(s.last_tick, s.window_start))))::int;
    IF v_holder IS NOT NULL AND (v_holder = s.attacker_alliance_id OR cf_at_peace(v_holder, s.attacker_alliance_id)) THEN
      s.att_hold_secs := s.att_hold_secs + v_el;
      s.att_hold_since := coalesce(s.att_hold_since, coalesce(s.last_tick, s.window_start));
    ELSE
      s.att_hold_since := NULL;
    END IF;
    UPDATE district_sieges SET att_hold_secs = s.att_hold_secs, att_hold_since = s.att_hold_since, last_tick = now() WHERE id = s.id;
    IF s.att_hold_since IS NOT NULL AND least(now(), s.window_end) - s.att_hold_since >= interval '30 minutes' THEN
      PERFORM cf_end_siege(s.id, true); n := n + 1;
    ELSIF now() >= s.window_end THEN
      PERFORM cf_end_siege(s.id, s.att_hold_secs * 2 > extract(epoch FROM s.window_end - s.window_start)); n := n + 1;
    END IF;
  END LOOP;

  PERFORM cf_pay_district_taxes();
  RETURN n;
END $$;

-- ---------- district picker ----------
DO $patch$
DECLARE d text := pg_get_functiondef('create_player(text,text)'::regprocedure);
BEGIN
  IF position('cf_emptiest_district' IN d) = 0 THEN
    d := replace(d, 'SELECT s.px, s.py INTO v_x, v_y FROM cf_random_castle_spot(v_realm.id) s;',
'SELECT s.px, s.py INTO v_x, v_y FROM cf_random_castle_spot(v_realm.id) s;
SELECT coalesce(q.x, v_x), coalesce(q.y, v_y) INTO v_x, v_y FROM cf_castle_spot_in_slot(v_realm.id, v_uid, cf_emptiest_district(v_realm.id)) q;   -- part 171');
    d := replace(d, 'RETURNING * INTO v_row;',
'RETURNING * INTO v_row;
UPDATE players SET district_pick_until = now() + interval ''24 hours'' WHERE id = v_uid RETURNING * INTO v_row;   -- part 171: pick a district');
    IF position('cf_emptiest_district' IN d) = 0 OR position('district_pick_until' IN d) = 0 THEN
      RAISE EXCEPTION 'part 171: create_player pattern not found';
    END IF;
    EXECUTE d;
  END IF;
  d := pg_get_functiondef('migrate_realm(text,text,boolean)'::regprocedure);
  IF position('cf_emptiest_district' IN d) = 0 THEN
    d := replace(d, 's := cf_castle_spot_outer(p_realm, me.id);',
's := cf_castle_spot_in_slot(p_realm, me.id, cf_emptiest_district(p_realm));   -- part 171
IF s.x IS NULL THEN s := cf_castle_spot_outer(p_realm, me.id); END IF;');
    d := replace(d, 'realm_moved_at = now()', 'realm_moved_at = now(), district_pick_until = now() + interval ''24 hours''');
    IF position('cf_emptiest_district' IN d) = 0 OR position('district_pick_until' IN d) = 0 THEN
      RAISE EXCEPTION 'part 171: migrate_realm pattern not found';
    END IF;
    EXECUTE d;
  END IF;
END $patch$;

CREATE OR REPLACE FUNCTION district_choices() RETURNS jsonb
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public AS $$
  SELECT jsonb_build_object(
    'pick_until', p.district_pick_until,
    'mine', cf_district_slot(p.pos_x / 14, p.pos_y / 14),
    'suggested', cf_emptiest_district(p.home_realm_id),
    'districts', (SELECT coalesce(jsonb_agg(jsonb_build_object('slot', d.slot, 'name', d.name, 'cap', d.cap,
                    'lords', cf_district_humans(d.realm_id, d.slot),
                    'full', cf_district_humans(d.realm_id, d.slot) >= d.cap,
                    'ruler', (SELECT tag FROM alliances WHERE id = d.ruler_alliance_id)) ORDER BY d.slot), '[]'::jsonb)
                  FROM districts d WHERE d.realm_id = p.home_realm_id AND d.kind = 'OUTER'))
    FROM players p WHERE p.id = auth.uid()
$$;

CREATE OR REPLACE FUNCTION choose_district(p_slot int) RETURNS players
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE me players := cf_me_for_update(); d districts; s record;
BEGIN
  IF me.district_pick_until IS NULL OR me.district_pick_until < now() THEN
    RAISE EXCEPTION 'You can pick a district only in your first day in a realm.';
  END IF;
  IF p_slot = cf_district_slot(me.pos_x / 14, me.pos_y / 14) THEN
    UPDATE players SET district_pick_until = NULL WHERE id = me.id RETURNING * INTO me;
    RETURN me;
  END IF;
  SELECT * INTO d FROM districts WHERE realm_id = me.home_realm_id AND slot = p_slot AND kind = 'OUTER';
  IF NOT FOUND THEN RAISE EXCEPTION 'Pick one of the four outer districts.'; END IF;
  IF cf_district_humans(d.realm_id, d.slot) >= d.cap THEN RAISE EXCEPTION '% is full. Pick another district.', d.name; END IF;
  IF NOT cf_all_home(me.id) THEN RAISE EXCEPTION 'Bring every march home before you move.'; END IF;
  s := cf_castle_spot_in_slot(me.home_realm_id, me.id, p_slot);
  IF s.x IS NULL THEN RAISE EXCEPTION 'No open ground found in %. Try again.', d.name; END IF;
  UPDATE players SET pos_x = s.x, pos_y = s.y, district_pick_until = NULL WHERE id = me.id RETURNING * INTO me;
  RETURN me;
END $$;

-- ---------- reads ----------
CREATE OR REPLACE FUNCTION cf_siege_json(s district_sieges, p_me players) RETURNS jsonb
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public AS $$
  SELECT jsonb_build_object('id', s.id, 'landmark_id', s.landmark_id, 'name', s.structure_name, 'kind', s.structure_kind,
    'status', s.status, 'window_start', s.window_start, 'window_end', s.window_end,
    'attacker', (SELECT tag FROM alliances WHERE id = s.attacker_alliance_id),
    'defender', (SELECT tag FROM alliances WHERE id = s.defender_alliance_id),
    'holder', (SELECT a.tag FROM landmarks l JOIN alliances a ON a.id = l.holder_alliance_id WHERE l.id = s.landmark_id),
    'att_hold_secs', s.att_hold_secs, 'att_hold_since', s.att_hold_since,
    'side', CASE WHEN p_me.alliance_id IS NULL THEN NULL
                 WHEN s.attacker_alliance_id = p_me.alliance_id OR cf_at_peace(s.attacker_alliance_id, p_me.alliance_id) THEN 'ATTACK'
                 WHEN s.defender_alliance_id = p_me.alliance_id OR cf_at_peace(s.defender_alliance_id, p_me.alliance_id) THEN 'DEFEND' END)
$$;

CREATE OR REPLACE FUNCTION district_war_status(p_realm text) RETURNS jsonb
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public AS $$
  SELECT jsonb_build_object(
    'now', now(),
    'phase', w.phase, 'launched_at', w.launched_at,
    'next_phase', CASE w.phase WHEN 'SEALED' THEN 'BORDER_WARS' WHEN 'BORDER_WARS' THEN 'CROWNLANDS' END,
    'next_phase_at', CASE w.phase WHEN 'SEALED' THEN w.launched_at + interval '7 days' WHEN 'BORDER_WARS' THEN w.launched_at + interval '21 days' END,
    'my_slot', cf_district_slot(me.pos_x / 14, me.pos_y / 14),
    'can_declare', me.alliance_role IN ('LEADER', 'OFFICER'),
    'sieges', (SELECT coalesce(jsonb_agg(cf_siege_json(s, me) ORDER BY s.window_start), '[]'::jsonb)
                 FROM district_sieges s WHERE s.realm_id = p_realm AND s.status IN ('DECLARED', 'ACTIVE')))
    FROM realm_war_state w, players me
   WHERE w.realm_id = p_realm AND me.id = auth.uid() AND cf_realm_visible(p_realm)
$$;

CREATE OR REPLACE FUNCTION district_panel(p_realm text, p_slot int) RETURNS jsonb
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public AS $$
  SELECT jsonb_build_object(
    'slot', d.slot, 'name', d.name, 'kind', d.kind, 'cap', d.cap,
    'lords', cf_district_humans(d.realm_id, d.slot),
    'ruler', (SELECT jsonb_build_object('tag', a.tag, 'name', a.name, 'since', d.ruled_since) FROM alliances a WHERE a.id = d.ruler_alliance_id),
    'officers', (SELECT coalesce(jsonb_agg(jsonb_build_object('title', o.title, 'name', p.username, 'id', p.id) ORDER BY o.title), '[]'::jsonb)
                   FROM district_officers o JOIN players p ON p.id = o.player_id WHERE o.realm_id = d.realm_id AND o.slot = d.slot),
    'tax_pool', d.tax_pool, 'tax_total', d.tax_total,
    'gates', (SELECT coalesce(jsonb_agg(jsonb_build_object('id', g.id, 'name', g.name, 'state', g.state, 'level', g.level,
                    'holder', (SELECT tag FROM alliances WHERE id = g.holder_alliance_id), 'peace_until', g.peace_until) ORDER BY g.level, g.code), '[]'::jsonb)
                FROM border_gates g WHERE g.realm_id = d.realm_id AND d.slot IN (g.a_slot, g.b_slot)),
    'capitals', (SELECT coalesce(jsonb_agg(jsonb_build_object('id', c.id, 'name', c.name, 'kind', c.kind,
                    'holder', (SELECT tag FROM alliances WHERE id = c.holder_alliance_id), 'peace_until', c.peace_until) ORDER BY c.kind DESC), '[]'::jsonb)
                FROM district_capitals c WHERE c.realm_id = d.realm_id AND c.slot = d.slot),
    'leaders', (SELECT coalesce(jsonb_agg(x ORDER BY (x->>'power')::bigint DESC), '[]'::jsonb) FROM (
                  SELECT jsonb_build_object('tag', a.tag, 'name', a.name, 'lords', count(*), 'power', sum(p.power)) x
                    FROM players p JOIN alliances a ON a.id = p.alliance_id
                   WHERE p.home_realm_id = d.realm_id AND cf_district_slot(p.pos_x / 14, p.pos_y / 14) = d.slot
                   GROUP BY a.id ORDER BY sum(p.power) DESC LIMIT 5) t))
    FROM districts d WHERE d.realm_id = p_realm AND d.slot = p_slot AND cf_realm_visible(p_realm)
$$;

-- realm_layout: gates and capitals now carry their landmark id, live holder and open siege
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
    'gates', (SELECT coalesce(jsonb_agg(jsonb_build_object('id', g.id, 'code', g.code, 'name', g.name, 'a', g.a_slot, 'b', g.b_slot, 'level', g.level,
                    'x', g.gx, 'y', g.gy, 'state', g.state,
                    'holder', (SELECT a.tag FROM alliances a WHERE a.id = coalesce(l.holder_alliance_id, g.holder_alliance_id)),
                    'siege', (SELECT s.status FROM district_sieges s WHERE s.landmark_id = g.id AND s.status IN ('DECLARED', 'ACTIVE'))) ORDER BY g.code), '[]'::jsonb)
              FROM border_gates g LEFT JOIN landmarks l ON l.id = g.landmark_id WHERE g.realm_id = p_realm),
    'capitals', (SELECT coalesce(jsonb_agg(jsonb_build_object('id', c.id, 'name', c.name, 'kind', c.kind, 'slot', c.slot, 'x', c.gx, 'y', c.gy,
                    'holder', (SELECT a.tag FROM alliances a WHERE a.id = coalesce(l.holder_alliance_id, c.holder_alliance_id)),
                    'siege', (SELECT s.status FROM district_sieges s WHERE s.landmark_id = c.id AND s.status IN ('DECLARED', 'ACTIVE'))) ORDER BY c.id), '[]'::jsonb)
              FROM district_capitals c LEFT JOIN landmarks l ON l.id = c.landmark_id AND c.kind <> 'THRONE' WHERE c.realm_id = p_realm))
  WHERE cf_realm_visible(p_realm)
$$;

-- ---------- admin: launch / stop a realm's District Wars (more controls in Step 5) ----------
CREATE OR REPLACE FUNCTION admin_district_launch(p_realm text, p_launch boolean) RETURNS jsonb
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE me players := cf_admin_me(); s uuid;
BEGIN
  IF NOT EXISTS (SELECT 1 FROM realm_war_state WHERE realm_id = p_realm) THEN RAISE EXCEPTION 'Unknown realm.'; END IF;
  IF p_launch THEN
    IF cf_district_launched(p_realm) THEN RAISE EXCEPTION 'The District Wars are already running there.'; END IF;
    UPDATE realm_war_state SET launched_at = now() WHERE realm_id = p_realm;
    PERFORM cf_district_phase(p_realm, 'SEALED');
  ELSE
    FOR s IN SELECT id FROM district_sieges WHERE realm_id = p_realm AND status IN ('DECLARED', 'ACTIVE') LOOP
      UPDATE district_sieges SET status = 'CANCELLED', ended_at = now() WHERE id = s;
    END LOOP;
    UPDATE realm_war_state SET launched_at = NULL WHERE realm_id = p_realm;
    PERFORM cf_district_phase(p_realm, 'PREVIEW');
  END IF;
  RETURN (SELECT to_jsonb(w) FROM realm_war_state w WHERE realm_id = p_realm);
END $$;

-- ---------- schedule ----------
SELECT cron.unschedule(jobid) FROM cron.job WHERE jobname = 'crownfall-districts';
SELECT cron.schedule('crownfall-districts', '* * * * *', 'SELECT cf_district_tick()');

-- ---------- grants ----------
REVOKE ALL ON FUNCTION cf_seed_district_landmarks(text), cf_alliance_home_trg(), cf_stronghold_home_trg(), cf_chat_district_trg(),
  cf_castle_spot_in_slot(text, uuid, int), cf_realm_post(text, text), cf_district_post(text, int, text), cf_siege_post(text, text),
  cf_end_siege(uuid, boolean), cf_district_phase(text, text), cf_district_tax_trg(), cf_pay_district_taxes(), cf_district_tick(),
  cf_siege_json(district_sieges, players) FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION cf_district_anchor(int), cf_gate_box_slots(int, int), cf_district_humans(text, int), cf_emptiest_district(text),
  cf_structure_slots(text), cf_tag(uuid), cf_route_units_s(text, uuid, boolean, int, int, int, int, int, int), cf_siege_open_for(text, uuid),
  cf_district_pct(uuid, text) FROM PUBLIC, anon;
REVOKE ALL ON FUNCTION declare_siege(text), appoint_district_officer(int, text, uuid), district_choices(), choose_district(int),
  district_war_status(text), district_panel(text, int), admin_district_launch(text, boolean) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION declare_siege(text), appoint_district_officer(int, text, uuid), district_choices(), choose_district(int),
  district_war_status(text), district_panel(text, int), admin_district_launch(text, boolean) TO authenticated;
