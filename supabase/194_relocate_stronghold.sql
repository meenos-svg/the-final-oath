-- 194: Move the alliance stronghold.
--   relocate_stronghold(x, y): the leader (R5) moves the alliance's stronghold to open ground in any outer
--   district, with the same placement rules as founding it. Costs 50k Food, 50k Wood, 50k Stone and 25k Gold
--   from the Alliance Treasury; then 7 days before it can move again (strongholds.moved_at). Not while under
--   attack (siege, or hit in the last 30 minutes). Its garrison goes home; banners, turrets and outposts stay
--   and the supply lines are worked out again from the new spot (cut off where they no longer connect).
--   Strongholds stay open to attack at any time (no siege windows).

ALTER TABLE strongholds ADD COLUMN IF NOT EXISTS moved_at timestamptz;

CREATE OR REPLACE FUNCTION relocate_stronghold(p_x int, p_y int) RETURNS void
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public, extensions AS $$
DECLARE me players := cf_me_for_update(); sh strongholds; g stronghold_garrisons; v_near text; v_sent int := 0;
BEGIN
  IF me.alliance_id IS NULL THEN RAISE EXCEPTION 'Join an alliance first.'; END IF;
  IF me.alliance_role <> 'LEADER' THEN RAISE EXCEPTION 'Only the alliance leader (R5) can move the stronghold.'; END IF;
  SELECT * INTO sh FROM strongholds WHERE alliance_id = me.alliance_id FOR UPDATE;
  IF NOT FOUND THEN RAISE EXCEPTION 'Your alliance has no stronghold yet: raise one first.'; END IF;
  IF sh.home_realm_id <> me.home_realm_id THEN RAISE EXCEPTION 'Your stronghold is in another realm.'; END IF;
  IF sh.is_under_siege OR sh.last_attacked_at > now() - interval '30 minutes' THEN
    RAISE EXCEPTION 'The stronghold is under attack: it can move 30 minutes after the last assault.'; END IF;
  IF sh.moved_at > now() - interval '7 days' THEN
    RAISE EXCEPTION 'The stronghold moved recently: it can move again in %.',
      format('%sd %sh', extract(day FROM sh.moved_at + interval '7 days' - now())::int, extract(hour FROM sh.moved_at + interval '7 days' - now())::int); END IF;
  IF sh.pos_x / 14 = p_x AND sh.pos_y / 14 = p_y THEN RAISE EXCEPTION 'The stronghold is already there.'; END IF;
  -- the same rules as found_stronghold
  IF p_x NOT BETWEEN 18 AND 881 OR p_y NOT BETWEEN 18 AND 881 THEN RAISE EXCEPTION 'Too close to the edge of the realm.'; END IF;
  IF NOT cf_spot_ok(sh.home_realm_id, p_x, p_y) THEN RAISE EXCEPTION 'You can''t build there: pick open ground away from water, lava and mountains.'; END IF;
  IF cf_district_slot(p_x, p_y) = 5 THEN RAISE EXCEPTION 'The home stronghold isn''t allowed in the Crownlands.'; END IF;
  IF cf_on_district_wall(p_x, p_y) THEN RAISE EXCEPTION 'A stronghold can''t stand on a district wall.'; END IF;
  IF EXISTS (SELECT 1 FROM border_gates bg WHERE bg.realm_id = sh.home_realm_id AND abs(bg.gx - p_x) <= 19 AND abs(bg.gy - p_y) <= 19) THEN
    RAISE EXCEPTION 'Too close to a border gate: its approach must stay open.'; END IF;
  IF EXISTS (SELECT 1 FROM landmarks l WHERE l.realm_id = sh.home_realm_id AND l.kind IN ('KEEP', 'FORTRESS', 'CITADEL')
              AND abs(l.map_x - p_x) <= 15 AND abs(l.map_y - p_y) <= 15) THEN
    RAISE EXCEPTION 'Too close to a Capital Keep or the Citadel.'; END IF;
  IF EXISTS (SELECT 1 FROM landmarks l WHERE l.realm_id = sh.home_realm_id AND abs(l.map_x - p_x) <= 3 AND abs(l.map_y - p_y) <= 3) THEN
    RAISE EXCEPTION 'Too close to a landmark.'; END IF;
  SELECT name INTO v_near FROM world_nodes WHERE sqrt(power(map_x - p_x, 2) + power(map_y - p_y, 2)) < 4 LIMIT 1;
  IF v_near IS NOT NULL THEN RAISE EXCEPTION 'Too close to %.', v_near; END IF;
  SELECT username INTO v_near FROM players WHERE home_realm_id = sh.home_realm_id
     AND sqrt(power(pos_x / 14.0 - p_x, 2) + power(pos_y / 14.0 - p_y, 2)) < 3 LIMIT 1;
  IF v_near IS NOT NULL THEN RAISE EXCEPTION 'Too close to the castle of %.', v_near; END IF;
  IF EXISTS (SELECT 1 FROM strongholds WHERE home_realm_id = sh.home_realm_id AND id <> sh.id
              AND sqrt(power(pos_x / 14.0 - p_x, 2) + power(pos_y / 14.0 - p_y, 2)) < 13) THEN
    RAISE EXCEPTION 'Too close to another stronghold.'; END IF;

  PERFORM cf_treasury_spend(me.alliance_id, '{"food": 50000, "timber": 50000, "stone": 50000, "gold": 25000}'::jsonb);

  -- the garrison marches home
  FOR g IN SELECT * FROM stronghold_garrisons WHERE stronghold_id = sh.id LOOP
    PERFORM cf_return_troops(g.player_id, g.troops_json);
    DELETE FROM stronghold_garrisons WHERE id = g.id;
    v_sent := v_sent + 1;
  END LOOP;

  UPDATE strongholds SET pos_x = p_x * 14, pos_y = p_y * 14, moved_at = now(), call_for_aid_active = false, aid_message = NULL
   WHERE id = sh.id;
  PERFORM cf_turf_recompute(me.alliance_id);
  PERFORM cf_system_message(me.alliance_id, format('%s moved the alliance stronghold to (%s, %s).%s', me.username, p_x, p_y,
    CASE WHEN v_sent > 0 THEN ' Its garrison went home: send troops to the new spot.' ELSE '' END));
END $$;

REVOKE ALL ON FUNCTION relocate_stronghold(int, int) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION relocate_stronghold(int, int) TO authenticated;
