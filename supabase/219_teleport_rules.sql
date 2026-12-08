-- 219: teleport rules.
--   PRECISE (pick the square): no castle-level zone pass any more. Rules left: open ground you can stand on
--     (cf_castle_spot_ok), and into another district only through gates your side holds (part 170's check).
--   TERRITORY (to your alliance): unchanged.
--   RANDOM: always lands in the district you're in now (before, only once realm wars launched, and only in the
--     outer rings, so a castle in the capital district could find nowhere).
-- Safe to re-run.

CREATE OR REPLACE FUNCTION cf_castle_spot_home_district(me players, OUT x int, OUT y int)
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE i int; sx int; sy int; want int := cf_district_slot(me.pos_x / 14, me.pos_y / 14);
BEGIN
  FOR i IN 1..400 LOOP
    IF want = 5 THEN
      sx := 303 + floor(random() * 294)::int; sy := 303 + floor(random() * 294)::int;
    ELSE
      sx := CASE WHEN want IN (1, 3) THEN 18 + floor(random() * 430)::int ELSE 452 + floor(random() * 430)::int END;
      sy := CASE WHEN want IN (1, 2) THEN 18 + floor(random() * 430)::int ELSE 452 + floor(random() * 430)::int END;
    END IF;
    CONTINUE WHEN cf_district_slot(sx, sy) <> want;
    IF cf_castle_spot_ok(me.home_realm_id, me.id, sx * 14 + 7, sy * 14 + 7) THEN
      x := sx * 14 + 7; y := sy * 14 + 7; RETURN;
    END IF;
  END LOOP;
END $$;
REVOKE ALL ON FUNCTION cf_castle_spot_home_district(players) FROM PUBLIC, anon, authenticated;

CREATE OR REPLACE FUNCTION cf_teleport(me players, p_kind text, p_x int, p_y int) RETURNS void
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE s record; x int; y int; sh record; anchor record;
BEGIN
  IF NOT cf_all_home(me.id) THEN RAISE EXCEPTION 'Bring every march, garrison and reinforcement home before you teleport.'; END IF;
  IF p_kind = 'PRECISE' THEN
    IF p_x IS NULL OR p_y IS NULL THEN RAISE EXCEPTION 'Pick the square to land on.'; END IF;
    IF NOT cf_castle_spot_ok(me.home_realm_id, me.id, p_x, p_y) THEN
      RAISE EXCEPTION 'You can''t land there: pick open ground away from water, lava, mountains, other castles and the Black Soil.';
    END IF;
    x := p_x; y := p_y;
  ELSIF p_kind = 'RANDOM' THEN
    s := cf_castle_spot_home_district(me);   -- part 219: always in your district
    x := s.x; y := s.y;
  ELSE   -- TERRITORY: by a stronghold, else by the leader or another member
    IF me.alliance_id IS NULL THEN RAISE EXCEPTION 'Join an alliance first.'; END IF;
    FOR sh IN SELECT pos_x, pos_y FROM strongholds WHERE alliance_id = me.alliance_id AND home_realm_id = me.home_realm_id
              ORDER BY random() LOOP
      s := cf_castle_spot_near(me.home_realm_id, me.id, sh.pos_x / 14, sh.pos_y / 14, 2, 8);
      x := s.x; y := s.y;
      EXIT WHEN x IS NOT NULL;
    END LOOP;
    IF x IS NULL THEN
      FOR anchor IN SELECT pos_x, pos_y FROM players
                    WHERE alliance_id = me.alliance_id AND home_realm_id = me.home_realm_id AND id <> me.id
                    ORDER BY (alliance_role = 'LEADER') DESC, (alliance_role = 'OFFICER') DESC, random() LIMIT 5 LOOP
        s := cf_castle_spot_near(me.home_realm_id, me.id, anchor.pos_x / 14, anchor.pos_y / 14, 2, 8);
        x := s.x; y := s.y;
        EXIT WHEN x IS NOT NULL;
      END LOOP;
    END IF;
    IF x IS NULL AND NOT EXISTS (SELECT 1 FROM players WHERE alliance_id = me.alliance_id AND home_realm_id = me.home_realm_id AND id <> me.id)
       AND NOT EXISTS (SELECT 1 FROM strongholds WHERE alliance_id = me.alliance_id AND home_realm_id = me.home_realm_id) THEN
      RAISE EXCEPTION 'Your alliance has no stronghold or other lords in this realm to teleport to.';
    END IF;
  END IF;
  IF x IS NULL THEN RAISE EXCEPTION 'No open ground found nearby. Try again.'; END IF;
  -- the one rule kept: into another district only through gates your side holds (part 170; off until realm wars launch)
  PERFORM cf_district_teleport_check(me, p_kind, x, y);
  UPDATE players SET pos_x = x, pos_y = y WHERE id = me.id;
END $$;
REVOKE ALL ON FUNCTION cf_teleport(players, text, int, int) FROM PUBLIC, anon, authenticated;
