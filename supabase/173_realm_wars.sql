-- Part 173: Realm Wars (Districts Step 4).
--  * realm_wars: two realms, PREP -> INVASION -> ENDED. Started by hand from the Admin panel while we test
--    (later: set dates and cycles). Scores per realm and per lord (realm_war_scores).
--  * Invasion: Rift Gates in each of the 4 districts; lords at the war's minimum Castle level get a free War Teleport into
--    an enemy district (war_teleport). The castle really moves there (home_realm_id), and realm_war_invaders remembers
--    the home realm, spot and district; players.war_from_realm marks invaders for the map's crimson nameplate.
--  * Points: 1 per enemy troop killed (both ways), 1 per 1,000 resources gathered in the enemy realm,
--    +50 a minute for each enemy Capital Keep / Grand Fortress an alliance holds, +200 a minute for the enemy Throne.
--  * Auto-return: wall at 0 in the enemy realm, the war's end, or "Return home" -> marches recalled, garrisons and
--    reinforcements home, castle back by its home spot (nearest open square), 1 h shield, mail. RETURNING rows retry.
--  * Migration lock during a war; civil truce at home (on by default); Coalition chat (everyone from your realm).
--  * Rewards by mail gift at the end; the winner's banner shows in the realm browser for 4 weeks.

-- ---------- tables and columns ----------
CREATE TABLE IF NOT EXISTS realm_wars (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  realm_a text NOT NULL REFERENCES realms(id) ON DELETE CASCADE,
  realm_b text NOT NULL REFERENCES realms(id) ON DELETE CASCADE,
  status text NOT NULL DEFAULT 'PREP' CHECK (status IN ('PREP', 'INVASION', 'ENDED', 'CANCELLED')),
  starts_at timestamptz NOT NULL DEFAULT now(),
  invasion_starts_at timestamptz NOT NULL,
  ends_at timestamptz NOT NULL,
  score_a bigint NOT NULL DEFAULT 0,
  score_b bigint NOT NULL DEFAULT 0,
  winner text,
  truce boolean NOT NULL DEFAULT true,
  min_castle int NOT NULL DEFAULT 12,
  points_at timestamptz,
  rewards_paid_at timestamptz,
  created_by uuid REFERENCES players(id) ON DELETE SET NULL,
  CHECK (realm_a <> realm_b)
);
CREATE INDEX IF NOT EXISTS realm_wars_open ON realm_wars (status) WHERE status IN ('PREP', 'INVASION');

CREATE TABLE IF NOT EXISTS realm_war_scores (
  war_id uuid NOT NULL REFERENCES realm_wars(id) ON DELETE CASCADE,
  player_id uuid NOT NULL REFERENCES players(id) ON DELETE CASCADE,
  realm_id text NOT NULL,
  points bigint NOT NULL DEFAULT 0,
  kills bigint NOT NULL DEFAULT 0,
  gathered bigint NOT NULL DEFAULT 0,
  PRIMARY KEY (war_id, player_id)
);

CREATE TABLE IF NOT EXISTS realm_war_invaders (
  player_id uuid PRIMARY KEY REFERENCES players(id) ON DELETE CASCADE,
  war_id uuid NOT NULL REFERENCES realm_wars(id) ON DELETE CASCADE,
  home_realm_id text NOT NULL,
  home_x int NOT NULL,
  home_y int NOT NULL,
  home_slot int NOT NULL,
  target_realm_id text NOT NULL,
  entered_at timestamptz NOT NULL DEFAULT now(),
  status text NOT NULL DEFAULT 'IN' CHECK (status IN ('IN', 'RETURNING')),
  return_reason text,
  tries int NOT NULL DEFAULT 0
);

ALTER TABLE players ADD COLUMN IF NOT EXISTS war_from_realm text;
GRANT SELECT (war_from_realm) ON players TO authenticated;
ALTER TABLE realms ADD COLUMN IF NOT EXISTS war_banner text;
ALTER TABLE realms ADD COLUMN IF NOT EXISTS war_banner_until timestamptz;

ALTER TABLE realm_wars ENABLE ROW LEVEL SECURITY;
ALTER TABLE realm_war_scores ENABLE ROW LEVEL SECURITY;
ALTER TABLE realm_war_invaders ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS "read realm wars" ON realm_wars;
CREATE POLICY "read realm wars" ON realm_wars FOR SELECT TO authenticated USING (true);
DROP POLICY IF EXISTS "read war scores" ON realm_war_scores;
CREATE POLICY "read war scores" ON realm_war_scores FOR SELECT TO authenticated USING (true);
DROP POLICY IF EXISTS "read my invasion" ON realm_war_invaders;
CREATE POLICY "read my invasion" ON realm_war_invaders FOR SELECT TO authenticated USING (player_id = (SELECT auth.uid()));
REVOKE INSERT, UPDATE, DELETE ON realm_wars, realm_war_scores, realm_war_invaders FROM anon, authenticated;

-- ---------- helpers ----------
CREATE OR REPLACE FUNCTION cf_origin_realm(p_player uuid) RETURNS text
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public AS $$
  SELECT coalesce(war_from_realm, home_realm_id) FROM players WHERE id = p_player
$$;

-- the open (PREP / INVASION) war a realm is in
CREATE OR REPLACE FUNCTION cf_realm_war_of(p_realm text) RETURNS realm_wars
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public AS $$
  SELECT * FROM realm_wars WHERE status IN ('PREP', 'INVASION') AND p_realm IN (realm_a, realm_b) ORDER BY starts_at DESC LIMIT 1
$$;

CREATE OR REPLACE FUNCTION cf_war_add_points(p_war uuid, p_player uuid, p_side text, p_points bigint, p_kills bigint, p_gathered bigint) RETURNS void
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
BEGIN
  IF coalesce(p_points, 0) <= 0 THEN RETURN; END IF;
  IF p_player IS NOT NULL THEN
    INSERT INTO realm_war_scores (war_id, player_id, realm_id, points, kills, gathered)
    VALUES (p_war, p_player, p_side, p_points, coalesce(p_kills, 0), coalesce(p_gathered, 0))
    ON CONFLICT (war_id, player_id) DO UPDATE SET points = realm_war_scores.points + EXCLUDED.points,
      kills = realm_war_scores.kills + EXCLUDED.kills, gathered = realm_war_scores.gathered + EXCLUDED.gathered;
  END IF;
  UPDATE realm_wars SET score_a = score_a + CASE WHEN realm_a = p_side THEN p_points ELSE 0 END,
                        score_b = score_b + CASE WHEN realm_b = p_side THEN p_points ELSE 0 END
   WHERE id = p_war;
END $$;

-- kills and gathering in an INVASION war
CREATE OR REPLACE FUNCTION cf_realm_war_battle_trg() RETURNS trigger
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE w realm_wars; ao text; d_o text; g bigint;
BEGIN
  IF NOT EXISTS (SELECT 1 FROM realm_wars WHERE status = 'INVASION') THEN RETURN NULL; END IF;
  ao := cf_origin_realm(NEW.attacker_id);
  IF ao IS NULL THEN RETURN NULL; END IF;
  w := cf_realm_war_of(ao);
  IF w.id IS NULL OR w.status <> 'INVASION' THEN RETURN NULL; END IF;
  IF NEW.battle_type = 'GATHER' THEN
    IF NEW.realm_id IS DISTINCT FROM ao AND NEW.realm_id IN (w.realm_a, w.realm_b) THEN
      g := coalesce(NEW.loot_food, 0) + coalesce(NEW.loot_timber, 0) + coalesce(NEW.loot_stone, 0) + coalesce(NEW.loot_gold, 0);
      PERFORM cf_war_add_points(w.id, NEW.attacker_id, ao, g / 1000, 0, g);
    END IF;
    RETURN NULL;
  END IF;
  IF NEW.defender_id IS NULL THEN RETURN NULL; END IF;
  d_o := cf_origin_realm(NEW.defender_id);
  IF d_o IS NULL OR d_o = ao OR d_o NOT IN (w.realm_a, w.realm_b) THEN RETURN NULL; END IF;
  PERFORM cf_war_add_points(w.id, NEW.attacker_id, ao, coalesce(NEW.defender_losses, 0), coalesce(NEW.defender_losses, 0), 0);
  PERFORM cf_war_add_points(w.id, NEW.defender_id, d_o, coalesce(NEW.attacker_losses, 0), coalesce(NEW.attacker_losses, 0), 0);
  RETURN NULL;
END $$;
DROP TRIGGER IF EXISTS cf_realm_war_battle ON battle_logs;
CREATE TRIGGER cf_realm_war_battle AFTER INSERT ON battle_logs FOR EACH ROW WHEN (NEW.attacker_id IS NOT NULL)
  EXECUTE FUNCTION cf_realm_war_battle_trg();

-- the civil truce: lords of the same realm don't fight each other while it is at war
CREATE OR REPLACE FUNCTION cf_war_truce(a players, b players) RETURNS boolean
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public AS $$
  SELECT coalesce(a.war_from_realm, a.home_realm_id) = coalesce(b.war_from_realm, b.home_realm_id)
     AND coalesce((cf_realm_war_of(coalesce(a.war_from_realm, a.home_realm_id))).truce, false)
$$;

DO $patch$
DECLARE d text := pg_get_functiondef('cf_war_target(players,text,text)'::regprocedure);
BEGIN
  IF position('cf_war_truce' IN d) = 0 THEN
    d := replace(d, 'x := d.pos_x; y := d.pos_y; tname := d.username; owner := d.id;',
'IF cf_war_truce(p_me, d) THEN RAISE EXCEPTION ''Civil truce: your realm is at war. Strike the invaders, not your own.''; END IF;   -- part 173
x := d.pos_x; y := d.pos_y; tname := d.username; owner := d.id;');
    IF position('cf_war_truce' IN d) = 0 THEN RAISE EXCEPTION 'part 173: cf_war_target pattern not found'; END IF;
    EXECUTE d;
  END IF;
  d := pg_get_functiondef('migrate_realm(text,text,boolean)'::regprocedure);
  IF position('cf_realm_war_of' IN d) = 0 THEN
    d := replace(d, 'chk := cf_migration_checks(me, p_realm);',
'IF me.war_from_realm IS NOT NULL OR (cf_realm_war_of(me.home_realm_id)).id IS NOT NULL OR (cf_realm_war_of(p_realm)).id IS NOT NULL THEN   -- part 173
RAISE EXCEPTION ''Realm Passage is closed while a Realm War is on. It reopens when the war''''s rewards are paid.'';
END IF;
chk := cf_migration_checks(me, p_realm);');
    IF position('cf_realm_war_of' IN d) = 0 THEN RAISE EXCEPTION 'part 173: migrate_realm pattern not found'; END IF;
    EXECUTE d;
  END IF;
END $patch$;

-- ---------- going in and coming home ----------
CREATE OR REPLACE FUNCTION war_teleport(p_slot int) RETURNS players
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE me players := cf_me_for_update(); w realm_wars; enemy text; s record;
BEGIN
  IF me.war_from_realm IS NOT NULL THEN RAISE EXCEPTION 'You are already in the enemy realm.'; END IF;
  w := cf_realm_war_of(me.home_realm_id);
  IF w.id IS NULL THEN RAISE EXCEPTION 'Your realm is not at war.'; END IF;
  IF w.status <> 'INVASION' THEN RAISE EXCEPTION 'The Rift Gates open at % UTC.', to_char(w.invasion_starts_at AT TIME ZONE 'UTC', 'Dy HH24:MI'); END IF;
  IF me.keep_level < w.min_castle THEN RAISE EXCEPTION 'The War Teleport needs Castle level %.', w.min_castle; END IF;
  IF p_slot NOT BETWEEN 1 AND 4 THEN RAISE EXCEPTION 'Pick one of the four Rift Gates.'; END IF;
  IF NOT cf_all_home(me.id) THEN RAISE EXCEPTION 'Bring every march, garrison and reinforcement home before you cross the rift.'; END IF;
  enemy := CASE WHEN w.realm_a = me.home_realm_id THEN w.realm_b ELSE w.realm_a END;
  s := cf_castle_spot_in_slot(enemy, me.id, p_slot);
  IF s.x IS NULL THEN RAISE EXCEPTION 'No open ground by that Rift Gate. Try another.'; END IF;
  INSERT INTO realm_war_invaders (player_id, war_id, home_realm_id, home_x, home_y, home_slot, target_realm_id)
  VALUES (me.id, w.id, me.home_realm_id, me.pos_x, me.pos_y, cf_district_slot(me.pos_x / 14, me.pos_y / 14), enemy);
  UPDATE players SET war_from_realm = me.home_realm_id, home_realm_id = enemy, pos_x = s.x, pos_y = s.y, active_visit_realm_id = NULL
   WHERE id = me.id RETURNING * INTO me;
  PERFORM cf_realm_post(enemy, format('An invader crossed the %s Rift: %s from %s!', (SELECT name FROM districts WHERE realm_id = enemy AND slot = p_slot),
    me.username, (SELECT name FROM realms WHERE id = me.war_from_realm)));
  RETURN me;
END $$;

-- Brings an invader home. false = no open ground right now (the tick retries).
CREATE OR REPLACE FUNCTION cf_war_send_home(p_player uuid, p_reason text) RETURNS boolean
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE inv realm_war_invaders; me players; s record; m marches; g record; rp record;
BEGIN
  SELECT * INTO inv FROM realm_war_invaders WHERE player_id = p_player FOR UPDATE SKIP LOCKED;
  IF NOT FOUND THEN RETURN true; END IF;
  SELECT * INTO me FROM players WHERE id = p_player FOR UPDATE;
  s := cf_castle_spot_near(inv.home_realm_id, me.id, inv.home_x / 14, inv.home_y / 14, 0, 12);
  IF s.x IS NULL THEN s := cf_castle_spot_in_slot(inv.home_realm_id, me.id, inv.home_slot); END IF;
  IF s.x IS NULL THEN s := cf_castle_spot_outer(inv.home_realm_id, me.id); END IF;
  IF s.x IS NULL THEN
    UPDATE realm_war_invaders SET status = 'RETURNING', return_reason = coalesce(return_reason, p_reason), tries = tries + 1 WHERE player_id = p_player;
    RETURN false;
  END IF;
  -- marches recalled (rally marches finish on their own; troops always come back to the lord)
  FOR m IN SELECT * FROM marches WHERE player_id = p_player AND status = 'MARCHING' AND rally_id IS NULL FOR UPDATE LOOP
    UPDATE marches SET status = 'RECALLED', returns_at = now() WHERE id = m.id;
    PERFORM cf_march_home(m, m.troops_json);
  END LOOP;
  FOR g IN SELECT * FROM landmark_garrisons WHERE player_id = p_player FOR UPDATE LOOP
    PERFORM cf_return_troops(g.player_id, g.troops_json); DELETE FROM landmark_garrisons WHERE id = g.id;
  END LOOP;
  FOR g IN SELECT * FROM castle_reinforcements WHERE player_id = p_player OR host_id = p_player FOR UPDATE LOOP
    PERFORM cf_return_troops(g.player_id, g.troops_json);
    DELETE FROM castle_reinforcements WHERE host_id = g.host_id AND player_id = g.player_id;
  END LOOP;
  FOR rp IN SELECT p.* FROM rally_participants p JOIN rallies r ON r.id = p.rally_id
             WHERE p.player_id = p_player AND r.status = 'GATHERING' FOR UPDATE OF p LOOP
    PERFORM cf_return_troops(rp.player_id, rp.troops_json);
    DELETE FROM rally_participants WHERE rally_id = rp.rally_id AND player_id = rp.player_id;
    UPDATE rallies SET total_power = greatest(0, total_power - coalesce(rp.power, 0)) WHERE id = rp.rally_id;
  END LOOP;
  UPDATE players SET home_realm_id = inv.home_realm_id, pos_x = s.x, pos_y = s.y, war_from_realm = NULL, active_visit_realm_id = NULL,
                     shield_until = greatest(coalesce(shield_until, now()), now() + interval '1 hour')   -- 1 h recovery shield
   WHERE id = p_player;
  DELETE FROM realm_war_invaders WHERE player_id = p_player;
  PERFORM cf_system_mail(p_player, 'Home from the Realm War',
    format('%s Your castle stands again at X:%s Y:%s in %s, with a 1-hour recovery shield.', p_reason, s.x / 14, s.y / 14,
      (SELECT name FROM realms WHERE id = inv.home_realm_id)));
  RETURN true;
END $$;

CREATE OR REPLACE FUNCTION war_return_home() RETURNS players
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE me players := cf_me_for_update();
BEGIN
  IF me.war_from_realm IS NULL THEN RAISE EXCEPTION 'You are not in the enemy realm.'; END IF;
  IF NOT cf_war_send_home(me.id, 'You crossed back through the rift.') THEN
    RAISE EXCEPTION 'No open ground at home right now. You will be brought back within a minute.';
  END IF;
  SELECT * INTO me FROM players WHERE id = me.id;
  RETURN me;
END $$;

-- ---------- the war's end ----------
CREATE OR REPLACE FUNCTION cf_end_realm_war(p_war uuid, p_pay boolean) RETURNS void
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE w realm_wars; i record; p record; win_name text; lose_name text; lose text;
BEGIN
  SELECT * INTO w FROM realm_wars WHERE id = p_war FOR UPDATE;
  IF NOT FOUND OR w.status NOT IN ('PREP', 'INVASION') THEN RETURN; END IF;
  w.winner := CASE WHEN w.score_a > w.score_b THEN w.realm_a WHEN w.score_b > w.score_a THEN w.realm_b END;
  UPDATE realm_wars SET status = CASE WHEN p_pay THEN 'ENDED' ELSE 'CANCELLED' END, winner = CASE WHEN p_pay THEN w.winner END, ends_at = least(ends_at, now())
   WHERE id = w.id;
  FOR i IN SELECT player_id FROM realm_war_invaders WHERE war_id = w.id LOOP
    PERFORM cf_war_send_home(i.player_id, CASE WHEN p_pay THEN 'The Realm War is over.' ELSE 'The Realm War was called off.' END);
  END LOOP;
  UPDATE realm_war_state SET in_realm_war = false, realm_war_id = NULL WHERE realm_id IN (w.realm_a, w.realm_b);
  IF NOT p_pay THEN
    PERFORM cf_realm_post(w.realm_a, 'The Realm War was called off.'); PERFORM cf_realm_post(w.realm_b, 'The Realm War was called off.');
    RETURN;
  END IF;

  IF w.winner IS NOT NULL THEN
    lose := CASE WHEN w.winner = w.realm_a THEN w.realm_b ELSE w.realm_a END;
    SELECT name INTO win_name FROM realms WHERE id = w.winner;
    SELECT name INTO lose_name FROM realms WHERE id = lose;
    UPDATE realms SET war_banner = format('Won the Realm War against %s', lose_name), war_banner_until = now() + interval '28 days' WHERE id = w.winner;
    FOR p IN SELECT id FROM players WHERE coalesce(war_from_realm, home_realm_id) = w.winner AND NOT is_bot LOOP
      PERFORM cf_system_mail_gift(p.id, 'Victory in the Realm War',
        format('%s won the Realm War against %s, %s to %s. The Oath holds: take the victors'' spoils.', win_name, lose_name,
          greatest(w.score_a, w.score_b), least(w.score_a, w.score_b)),
        '[["GEMS",500],["SPEEDUP_60",5],["CRATE_GOLD",100000],["MAT_2",3]]'::jsonb);
    END LOOP;
  END IF;
  FOR p IN SELECT s.player_id, s.points, rank() OVER (ORDER BY s.points DESC) rk FROM realm_war_scores s
            WHERE s.war_id = w.id AND s.points > 0 LOOP
    PERFORM cf_system_mail_gift(p.player_id, 'Realm War: your share',
      format('You scored %s points in the Realm War (rank %s). Your share of the spoils:', p.points, p.rk),
      CASE WHEN p.rk <= 10 THEN '[["CRATE_FOOD",200000],["CRATE_TIMBER",200000],["SPEEDUP_15",20],["GEMS",200]]'::jsonb
           ELSE '[["CRATE_FOOD",100000],["CRATE_TIMBER",100000],["SPEEDUP_15",10]]'::jsonb END);
  END LOOP;
  UPDATE realm_wars SET rewards_paid_at = now() WHERE id = w.id;
  PERFORM cf_realm_post(w.realm_a, CASE WHEN w.winner IS NULL THEN 'The Realm War ended in a draw.' ELSE format('The Realm War is over: %s wins!', win_name) END);
  PERFORM cf_realm_post(w.realm_b, CASE WHEN w.winner IS NULL THEN 'The Realm War ended in a draw.' ELSE format('The Realm War is over: %s wins!', win_name) END);
END $$;

-- ---------- the tick (every minute, with the District War tick) ----------
CREATE OR REPLACE FUNCTION cf_realm_war_tick() RETURNS int
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE w realm_wars; i record; n int := 0; mins numeric; c record; p record;
BEGIN
  FOR w IN SELECT * FROM realm_wars WHERE status = 'PREP' AND invasion_starts_at <= now() FOR UPDATE SKIP LOCKED LOOP
    UPDATE realm_wars SET status = 'INVASION', points_at = now() WHERE id = w.id;
    PERFORM cf_realm_post(w.realm_a, 'The Rift Gates are open! Cross into the enemy realm from the Realm War screen.');
    PERFORM cf_realm_post(w.realm_b, 'The Rift Gates are open! Cross into the enemy realm from the Realm War screen.');
    FOR p IN SELECT id FROM players WHERE home_realm_id IN (w.realm_a, w.realm_b) AND NOT is_bot LOOP
      PERFORM cf_system_mail(p.id, 'The Rift Gates are open', format('The Realm War between %s and %s has begun. It ends at %s UTC. Lords of Castle %s+ cross for free from the Realm War screen.',
        (SELECT name FROM realms WHERE id = w.realm_a), (SELECT name FROM realms WHERE id = w.realm_b), to_char(w.ends_at AT TIME ZONE 'UTC', 'Dy DD Mon HH24:MI'), w.min_castle));
    END LOOP;
    n := n + 1;
  END LOOP;

  FOR w IN SELECT * FROM realm_wars WHERE status = 'INVASION' FOR UPDATE SKIP LOCKED LOOP
    IF now() >= w.ends_at THEN PERFORM cf_end_realm_war(w.id, true); n := n + 1; CONTINUE; END IF;
    -- capitals and the Throne held by the other realm's alliances
    mins := extract(epoch FROM now() - coalesce(w.points_at, now())) / 60.0;
    IF mins >= 1 THEN
      UPDATE realm_wars SET points_at = now() WHERE id = w.id;
      FOR c IN SELECT l.realm_id, l.kind, a.realm_id AS holder_realm FROM landmarks l JOIN alliances a ON a.id = l.holder_alliance_id
                WHERE l.realm_id IN (w.realm_a, w.realm_b) AND l.kind IN ('KEEP', 'FORTRESS', 'CITADEL') AND a.realm_id <> l.realm_id
                  AND a.realm_id IN (w.realm_a, w.realm_b) LOOP
        PERFORM cf_war_add_points(w.id, NULL, c.holder_realm, floor(mins * CASE c.kind WHEN 'CITADEL' THEN 200 ELSE 50 END)::bigint, 0, 0);
      END LOOP;
    END IF;
  END LOOP;

  -- invaders whose walls fell go home; RETURNING ones are retried
  FOR i IN SELECT v.player_id FROM realm_war_invaders v JOIN players pl ON pl.id = v.player_id
            WHERE v.status = 'RETURNING' OR cf_wall_now(pl) <= 0 LOOP
    PERFORM cf_war_send_home(i.player_id, 'Your walls fell in the enemy realm.'); n := n + 1;
  END LOOP;
  RETURN n;
END $$;

DO $patch$
DECLARE d text := pg_get_functiondef('cf_district_tick()'::regprocedure);
BEGIN
  IF position('cf_realm_war_tick' IN d) = 0 THEN
    d := replace(d, 'PERFORM cf_pay_district_taxes();', 'PERFORM cf_pay_district_taxes();
  n := n + cf_realm_war_tick();   -- part 173');
    IF position('cf_realm_war_tick' IN d) = 0 THEN RAISE EXCEPTION 'part 173: cf_district_tick pattern not found'; END IF;
    EXECUTE d;
  END IF;
END $patch$;

-- ---------- chat: the Coalition channel (everyone from your realm, wherever their castle stands) ----------
DO $c$
DECLARE n text;
BEGIN
  FOR n IN SELECT conname FROM pg_constraint WHERE conrelid = 'chat_messages'::regclass AND contype = 'c'
             AND pg_get_constraintdef(oid) LIKE '%channel%' LOOP
    EXECUTE format('ALTER TABLE chat_messages DROP CONSTRAINT %I', n);
  END LOOP;
END $c$;
ALTER TABLE chat_messages ADD CONSTRAINT chat_messages_channel_check CHECK (channel IN ('WORLD', 'REALM', 'ROOM', 'DISTRICT', 'COALITION'));

CREATE OR REPLACE FUNCTION cf_chat_district_trg() RETURNS trigger
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
BEGIN
  IF NEW.channel = 'DISTRICT' AND NEW.district_slot IS NULL THEN
    SELECT home_realm_id, cf_district_slot(pos_x / 14, pos_y / 14) INTO NEW.realm_id, NEW.district_slot FROM players WHERE id = NEW.sender_id;
  ELSIF NEW.channel = 'COALITION' AND NEW.sender_id IS NOT NULL THEN
    NEW.realm_id := cf_origin_realm(NEW.sender_id);   -- part 173
  END IF;
  RETURN NEW;
END $$;

DO $patch$
DECLARE d text := pg_get_functiondef('send_chat(text,text,uuid)'::regprocedure);
BEGIN
  IF position('COALITION' IN d) = 0 THEN
    d := replace(d, '''ROOM'',''DISTRICT'')', '''ROOM'',''DISTRICT'',''COALITION'')');
    IF position('COALITION' IN d) = 0 THEN RAISE EXCEPTION 'part 173: send_chat pattern not found'; END IF;
    EXECUTE d;
  END IF;
END $patch$;

DROP POLICY IF EXISTS "chat I can see" ON chat_messages;
CREATE POLICY "chat I can see" ON chat_messages FOR SELECT TO authenticated USING (
  channel = 'WORLD'
  OR (channel = 'REALM' AND realm_id = (SELECT players.home_realm_id FROM players WHERE players.id = (SELECT auth.uid())))
  OR (channel = 'ROOM' AND cf_in_room(room_id))
  OR (channel = 'DISTRICT' AND (realm_id, district_slot) = (SELECT p.home_realm_id, cf_district_slot(p.pos_x / 14, p.pos_y / 14)
                                                              FROM players p WHERE p.id = (SELECT auth.uid())))
  OR (channel = 'COALITION' AND realm_id = (SELECT coalesce(p.war_from_realm, p.home_realm_id) FROM players p WHERE p.id = (SELECT auth.uid()))));

-- ---------- realm browser: the winner's banner ----------
DO $patch$
DECLARE d text := pg_get_functiondef('realm_directory()'::regprocedure);
BEGIN
  IF position('war_banner' IN d) = 0 THEN
    d := replace(d, '''top_lords'',', '''war_banner'', CASE WHEN r.war_banner_until > now() THEN r.war_banner END,   -- part 173
''top_lords'',');
    IF position('war_banner' IN d) = 0 THEN RAISE EXCEPTION 'part 173: realm_directory pattern not found'; END IF;
    EXECUTE d;
  END IF;
END $patch$;

-- ---------- reads ----------
CREATE OR REPLACE FUNCTION realm_war_status() RETURNS jsonb
LANGUAGE plpgsql STABLE SECURITY DEFINER SET search_path = public AS $$
DECLARE me players; w realm_wars; mine text; enemy text;
BEGIN
  SELECT * INTO me FROM players WHERE id = auth.uid();
  IF NOT FOUND THEN RETURN NULL; END IF;
  mine := coalesce(me.war_from_realm, me.home_realm_id);
  w := cf_realm_war_of(mine);
  IF w.id IS NULL THEN
    SELECT * INTO w FROM realm_wars WHERE mine IN (realm_a, realm_b) AND status = 'ENDED' AND ends_at > now() - interval '3 days' ORDER BY ends_at DESC LIMIT 1;
    IF NOT FOUND THEN RETURN NULL; END IF;
  END IF;
  enemy := CASE WHEN w.realm_a = mine THEN w.realm_b ELSE w.realm_a END;
  RETURN jsonb_build_object(
    'now', now(), 'id', w.id, 'status', w.status,
    'starts_at', w.starts_at, 'invasion_starts_at', w.invasion_starts_at, 'ends_at', w.ends_at,
    'my_realm', jsonb_build_object('id', mine, 'name', (SELECT name FROM realms WHERE id = mine),
                                   'score', CASE WHEN w.realm_a = mine THEN w.score_a ELSE w.score_b END),
    'enemy_realm', jsonb_build_object('id', enemy, 'name', (SELECT name FROM realms WHERE id = enemy),
                                      'score', CASE WHEN w.realm_a = enemy THEN w.score_a ELSE w.score_b END),
    'winner', (SELECT name FROM realms WHERE id = w.winner),
    'truce', w.truce, 'min_castle', w.min_castle,
    'my_points', coalesce((SELECT points FROM realm_war_scores WHERE war_id = w.id AND player_id = me.id), 0),
    'invader', me.war_from_realm IS NOT NULL,
    'can_teleport', w.status = 'INVASION' AND me.war_from_realm IS NULL AND me.keep_level >= w.min_castle,
    'rifts', (SELECT coalesce(jsonb_agg(jsonb_build_object('slot', d.slot, 'name', d.name,
                 'invaders', (SELECT count(*) FROM players p WHERE p.home_realm_id = enemy AND p.war_from_realm = mine
                                AND cf_district_slot(p.pos_x / 14, p.pos_y / 14) = d.slot)) ORDER BY d.slot), '[]'::jsonb)
                FROM districts d WHERE d.realm_id = enemy AND d.kind = 'OUTER'),
    'top', (SELECT coalesce(jsonb_agg(jsonb_build_object('name', p.username, 'realm', (SELECT name FROM realms WHERE id = s.realm_id), 'points', s.points)
                 ORDER BY s.points DESC), '[]'::jsonb)
              FROM (SELECT * FROM realm_war_scores WHERE war_id = w.id ORDER BY points DESC LIMIT 10) s JOIN players p ON p.id = s.player_id));
END $$;

-- ---------- admin (testing; later: set dates and cycles) ----------
CREATE OR REPLACE FUNCTION admin_realm_war(p_action text, p_realm_a text DEFAULT NULL, p_realm_b text DEFAULT NULL,
  p_prep_minutes int DEFAULT 60, p_hours int DEFAULT 72, p_min_castle int DEFAULT 12) RETURNS text
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE me players := cf_admin_me(); a text := upper(coalesce(p_action, '')); w realm_wars; v_id uuid; n int := 0; i record;
BEGIN
  IF a = 'START' THEN
    IF p_realm_a IS NULL OR p_realm_b IS NULL OR p_realm_a = p_realm_b THEN RAISE EXCEPTION 'Pick two different realms.'; END IF;
    IF (cf_realm_war_of(p_realm_a)).id IS NOT NULL OR (cf_realm_war_of(p_realm_b)).id IS NOT NULL THEN
      RAISE EXCEPTION 'One of those realms is already in a Realm War.';
    END IF;
    INSERT INTO realm_wars (realm_a, realm_b, invasion_starts_at, ends_at, min_castle, created_by, points_at)
    VALUES (p_realm_a, p_realm_b, now() + make_interval(mins => greatest(0, p_prep_minutes)),
            now() + make_interval(mins => greatest(0, p_prep_minutes)) + make_interval(hours => greatest(1, p_hours)),
            greatest(1, coalesce(p_min_castle, 12)), me.id, now())
    RETURNING id INTO v_id;
    UPDATE realm_war_state SET in_realm_war = true, realm_war_id = v_id WHERE realm_id IN (p_realm_a, p_realm_b);
    PERFORM cf_realm_post(p_realm_a, format('War! %s will invade through the Rift Gates in %s minutes. Realm Passage is closed and a civil truce holds at home.',
      (SELECT name FROM realms WHERE id = p_realm_b), p_prep_minutes));
    PERFORM cf_realm_post(p_realm_b, format('War! %s will invade through the Rift Gates in %s minutes. Realm Passage is closed and a civil truce holds at home.',
      (SELECT name FROM realms WHERE id = p_realm_a), p_prep_minutes));
    PERFORM cf_realm_war_tick();
    RETURN format('Realm War started: %s vs %s. Rifts open in %s min, it lasts %s h, Castle %s+ may cross.',
      (SELECT name FROM realms WHERE id = p_realm_a), (SELECT name FROM realms WHERE id = p_realm_b), p_prep_minutes, p_hours, greatest(1, coalesce(p_min_castle, 12)));
  END IF;

  SELECT * INTO w FROM realm_wars WHERE status IN ('PREP', 'INVASION') ORDER BY starts_at DESC LIMIT 1;
  IF a = 'SEND_HOME' THEN
    FOR i IN SELECT player_id FROM realm_war_invaders LOOP
      IF cf_war_send_home(i.player_id, 'An admin brought every invader home.') THEN n := n + 1; END IF;
    END LOOP;
    RETURN format('%s invader(s) sent home.', n);
  END IF;
  IF w.id IS NULL THEN RAISE EXCEPTION 'No Realm War is running.'; END IF;
  IF a = 'INVASION_NOW' THEN
    UPDATE realm_wars SET invasion_starts_at = now(), ends_at = now() + (ends_at - invasion_starts_at) WHERE id = w.id;
    PERFORM cf_realm_war_tick();
    RETURN 'Rift Gates opened.';
  ELSIF a = 'END_NOW' THEN
    PERFORM cf_end_realm_war(w.id, true);
    RETURN 'Realm War ended; invaders sent home and rewards mailed.';
  ELSIF a = 'CANCEL' THEN
    PERFORM cf_end_realm_war(w.id, false);
    RETURN 'Realm War called off; invaders sent home, no rewards.';
  ELSIF a IN ('TRUCE_ON', 'TRUCE_OFF') THEN
    UPDATE realm_wars SET truce = (a = 'TRUCE_ON') WHERE id = w.id;
    RETURN CASE WHEN a = 'TRUCE_ON' THEN 'Civil truce on.' ELSE 'Civil truce off.' END;
  END IF;
  RAISE EXCEPTION 'Unknown action %.', p_action;
END $$;

CREATE OR REPLACE FUNCTION admin_realm_war_info() RETURNS jsonb
LANGUAGE plpgsql STABLE SECURITY DEFINER SET search_path = public AS $$
DECLARE me players := cf_admin_me();
BEGIN
  RETURN jsonb_build_object(
    'realms', (SELECT coalesce(jsonb_agg(jsonb_build_object('id', r.id, 'name', r.name, 'status', r.status,
                 'lords', (SELECT count(*) FROM players p WHERE coalesce(p.war_from_realm, p.home_realm_id) = r.id AND NOT p.is_bot),
                 'bots', (SELECT count(*) FROM players p WHERE p.home_realm_id = r.id AND p.is_bot)) ORDER BY r.id), '[]'::jsonb) FROM realms r),
    'war', (SELECT jsonb_build_object('id', w.id, 'status', w.status, 'a', (SELECT name FROM realms WHERE id = w.realm_a),
                 'b', (SELECT name FROM realms WHERE id = w.realm_b), 'score_a', w.score_a, 'score_b', w.score_b,
                 'invasion_starts_at', w.invasion_starts_at, 'ends_at', w.ends_at, 'truce', w.truce, 'min_castle', w.min_castle,
                 'invaders', (SELECT count(*) FROM realm_war_invaders WHERE war_id = w.id),
                 'stuck', (SELECT count(*) FROM realm_war_invaders WHERE war_id = w.id AND status = 'RETURNING'))
              FROM realm_wars w WHERE w.status IN ('PREP', 'INVASION') ORDER BY w.starts_at DESC LIMIT 1),
    'last', (SELECT jsonb_build_object('status', w.status, 'a', (SELECT name FROM realms WHERE id = w.realm_a), 'b', (SELECT name FROM realms WHERE id = w.realm_b),
                 'score_a', w.score_a, 'score_b', w.score_b, 'winner', (SELECT name FROM realms WHERE id = w.winner), 'ended', w.ends_at)
              FROM realm_wars w WHERE w.status IN ('ENDED', 'CANCELLED') ORDER BY w.ends_at DESC LIMIT 1));
END $$;

-- ---------- grants ----------
REVOKE ALL ON FUNCTION cf_war_add_points(uuid, uuid, text, bigint, bigint, bigint), cf_realm_war_battle_trg(),
  cf_war_send_home(uuid, text), cf_end_realm_war(uuid, boolean), cf_realm_war_tick() FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION cf_origin_realm(uuid), cf_realm_war_of(text), cf_war_truce(players, players) FROM PUBLIC, anon;
REVOKE ALL ON FUNCTION war_teleport(int), war_return_home(), realm_war_status(), admin_realm_war(text, text, text, int, int, int),
  admin_realm_war_info() FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION war_teleport(int), war_return_home(), realm_war_status(), admin_realm_war(text, text, text, int, int, int),
  admin_realm_war_info() TO authenticated;
