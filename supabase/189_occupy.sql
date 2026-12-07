-- 189: Occupy. Send a march to an empty square and hold it.
--   dispatch_march('OCCUPY', 'SPOT', 'x:y', troops): the square must be open land with nothing on it.
--   On arrival the march stays (still MARCHING, so it uses a march slot and Recall brings it home) with
--   marches.occupied_at set; while held nothing can be built, teleported or spawned on that square.
--   Enemies attack it with dispatch_march('RAID', 'SPOT', <occupying march id>, troops): a simple battle
--   (cf_combat, battle bonuses), losses to the hospital; if the attacker wins the occupiers go home.
--   Allies and pact allies can't attack it.

ALTER TABLE marches ADD COLUMN IF NOT EXISTS occupied_at timestamptz;
ALTER TABLE marches DROP CONSTRAINT IF EXISTS marches_march_type_check;
ALTER TABLE marches ADD CONSTRAINT marches_march_type_check
  CHECK (march_type IN ('RAID', 'ATTACK', 'GATHER', 'RALLY', 'REINFORCE', 'FORTIFY', 'VISITOR_CAMP', 'OCCUPY'));
ALTER TABLE marches DROP CONSTRAINT IF EXISTS marches_target_type_check;
ALTER TABLE marches ADD CONSTRAINT marches_target_type_check
  CHECK (target_type IN ('KINGDOM', 'BASTION', 'RESOURCE', 'STRONGHOLD', 'TILE', 'CAMP', 'LANDMARK', 'DRAGON', 'MONSTER',
                         'BOSS', 'RTILE', 'BANNER', 'WYRM', 'SPOT'));
CREATE INDEX IF NOT EXISTS marches_occupied_idx ON marches (realm_id) WHERE march_type = 'OCCUPY' AND status = 'MARCHING';

-- Where a SPOT march goes: an open square to occupy ('x:y'), or an enemy occupation to attack (its march id).
CREATE OR REPLACE FUNCTION cf_occupy_target(p_src players, p_type text, p_id text, OUT x int, OUT y int)
LANGUAGE plpgsql STABLE SECURITY DEFINER SET search_path = public, extensions AS $$
DECLARE sx int; sy int; o marches; owner players;
BEGIN
  IF p_type = 'OCCUPY' THEN
    BEGIN
      sx := split_part(p_id, ':', 1)::int; sy := split_part(p_id, ':', 2)::int;
    EXCEPTION WHEN others THEN RAISE EXCEPTION 'Pick a square on the map to occupy.';
    END;
    IF sx NOT BETWEEN 0 AND 899 OR sy NOT BETWEEN 0 AND 899 THEN RAISE EXCEPTION 'That square is off the map.'; END IF;
    IF NOT cf_is_land(p_src.home_realm_id, sx, sy) THEN RAISE EXCEPTION 'Troops can''t hold that square (water, mountains or a wall).'; END IF;
    IF NOT cf_foot_clear(p_src.home_realm_id, sx, sy, 1) THEN RAISE EXCEPTION 'Something already stands on that square.'; END IF;
    x := sx * 14 + 7; y := sy * 14 + 7; RETURN;
  END IF;
  -- attack an occupation
  SELECT * INTO o FROM marches WHERE id::text = p_id AND march_type = 'OCCUPY' AND status = 'MARCHING' AND occupied_at IS NOT NULL;
  IF NOT FOUND THEN RAISE EXCEPTION 'Nobody holds that square any more.'; END IF;
  IF o.realm_id <> p_src.home_realm_id THEN RAISE EXCEPTION 'That square is in another realm.'; END IF;
  SELECT * INTO owner FROM players WHERE id = o.player_id;
  IF owner.id = p_src.id THEN RAISE EXCEPTION 'Those are your own troops.'; END IF;
  IF p_src.alliance_id IS NOT NULL AND (owner.alliance_id = p_src.alliance_id OR cf_at_peace(p_src.alliance_id, owner.alliance_id)) THEN
    RAISE EXCEPTION 'That square is held by your alliance or a pact ally.';
  END IF;
  x := o.target_x; y := o.target_y;
END $$;

-- A SPOT march arrives: occupiers take the square (or go home if someone beat them to it); attackers fight.
CREATE OR REPLACE FUNCTION cf_resolve_spot_march(p_march uuid) RETURNS void
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public, extensions AS $$
DECLARE m marches; o marches; att players; def players; c record; a_left jsonb; d_left jsonb; ap numeric; dp numeric;
BEGIN
  SELECT * INTO m FROM marches WHERE id = p_march AND status = 'MARCHING' AND occupied_at IS NULL FOR UPDATE SKIP LOCKED;
  IF NOT FOUND THEN RETURN; END IF;
  IF m.march_type = 'OCCUPY' THEN
    IF EXISTS (SELECT 1 FROM marches WHERE realm_id = m.realm_id AND march_type = 'OCCUPY' AND status = 'MARCHING'
                 AND occupied_at IS NOT NULL AND target_x / 14 = m.target_x / 14 AND target_y / 14 = m.target_y / 14 AND id <> m.id)
       OR NOT cf_foot_clear(m.realm_id, m.target_x / 14, m.target_y / 14, 1, 0, m.id::text) THEN
      UPDATE marches SET status = 'COMPLETED', returns_at = now() WHERE id = m.id;
      PERFORM cf_march_home(m, m.troops_json);
      RETURN;
    END IF;
    UPDATE marches SET occupied_at = now() WHERE id = m.id;
    RETURN;
  END IF;
  -- an attack on an occupation
  UPDATE marches SET status = 'COMPLETED', returns_at = now() WHERE id = m.id;
  SELECT * INTO att FROM players WHERE id = m.player_id;
  SELECT * INTO o FROM marches WHERE id::text = m.target_id AND march_type = 'OCCUPY' AND status = 'MARCHING' AND occupied_at IS NOT NULL FOR UPDATE;
  IF NOT FOUND THEN PERFORM cf_march_home(m, m.troops_json); RETURN; END IF;
  SELECT * INTO def FROM players WHERE id = o.player_id;
  ap := m.troop_power * (1 + coalesce((cf_stat_snapshot(att)->'battle'->>'atk')::numeric, 0) / 100);
  dp := o.troop_power * (1 + coalesce((cf_stat_snapshot(def)->'battle'->>'def')::numeric, 0) / 100);
  c := cf_combat(ap, dp);
  a_left := cf_scale_troops(m.troops_json, 1 - c.att_loss);
  d_left := cf_scale_troops(o.troops_json, 1 - c.def_loss);
  PERFORM cf_hospitalize(att.id, m.troops_json, a_left, 0.6);
  PERFORM cf_hospitalize(def.id, o.troops_json, d_left, 0.6);
  PERFORM cf_march_home(m, a_left);
  IF c.victory THEN
    UPDATE marches SET status = 'COMPLETED', returns_at = now(), troops_json = d_left WHERE id = o.id;
    PERFORM cf_march_home(o, d_left);
  ELSE
    UPDATE marches SET troops_json = d_left, troop_power = cf_troop_power(d_left) WHERE id = o.id;
  END IF;
  INSERT INTO battle_logs (realm_id, battle_type, attacker_id, attacker_name, attacker_alliance_id, defender_id, defender_name,
                           defender_alliance_id, defender_kind, victory, attacker_power, defender_power, attacker_losses, defender_losses, march_id, details)
  VALUES (m.realm_id, 'RAID', att.id, att.username, att.alliance_id, def.id, def.username, def.alliance_id, 'OCCUPY', c.victory,
          m.troop_power, o.troop_power, cf_unit_count(m.troops_json) - cf_unit_count(a_left),
          cf_unit_count(o.troops_json) - cf_unit_count(d_left), m.id,
          jsonb_build_object('spot_x', o.target_x / 14, 'spot_y', o.target_y / 14));
END $$;

-- dispatch_march: OCCUPY marches and SPOT targets
DO $patch$
DECLARE d text := pg_get_functiondef('public.dispatch_march(text,text,text,bigint,bigint,bigint,bigint,boolean)'::regprocedure);
        a1 text := 'IF p_type NOT IN (''RAID'',''GATHER'',''REINFORCE'')';
        a2 text := '''BANNER'',''WYRM'') THEN';
        a3 text := 'ELSIF p_target_type = ''WYRM'' THEN';
BEGIN
  IF position('cf_occupy_target' IN d) > 0 THEN RETURN; END IF;
  IF position(a1 IN d) = 0 OR position(a2 IN d) = 0 OR position(a3 IN d) = 0 THEN RAISE EXCEPTION '189: dispatch_march anchors not found'; END IF;
  d := replace(d, a1, 'IF p_type = ''OCCUPY'' AND p_target_type <> ''SPOT'' THEN RAISE EXCEPTION ''Occupy an open square.''; END IF; ' ||
                      'IF p_type NOT IN (''RAID'',''GATHER'',''REINFORCE'',''OCCUPY'')');
  d := replace(d, a2, '''BANNER'',''WYRM'',''SPOT'') THEN');
  d := replace(d, a3, 'ELSIF p_target_type = ''SPOT'' THEN   -- part 189
      t := cf_occupy_target(src, p_type, p_target_id);
    ' || a3);
  EXECUTE d;
END $patch$;

-- the march loop: SPOT marches resolve on arrival; held squares wait for a recall or an attack
DO $patch$
DECLARE d text := pg_get_functiondef('public.cf_resolve_due_battles_work()'::regprocedure);
        a1 text := 'AND march_type <> ''RALLY'' AND arrives_at <= now()';
        a2 text := 'IF v_tt = ''MONSTER'' THEN';
BEGIN
  IF position('cf_resolve_spot_march' IN d) > 0 THEN RETURN; END IF;
  IF position(a1 IN d) = 0 OR position(a2 IN d) = 0 THEN RAISE EXCEPTION '189: march loop anchors not found'; END IF;
  d := replace(d, a1, a1 || ' AND occupied_at IS NULL');
  d := replace(d, a2, 'IF v_tt = ''SPOT'' THEN PERFORM cf_resolve_spot_march(v_id);   -- part 189
      ELSIF v_tt = ''MONSTER'' THEN');
  EXECUTE d;
END $patch$;

-- a held square blocks building, teleporting and spawning
DO $patch$
DECLARE d text := pg_get_functiondef('public.cf_foot_clear(text,integer,integer,integer,integer,text,boolean)'::regprocedure);
        a text := 'AND NOT EXISTS (SELECT 1 FROM world_nodes WHERE';
BEGIN
  IF position('OCCUPY' IN d) > 0 THEN RETURN; END IF;
  IF position(a IN d) = 0 THEN RAISE EXCEPTION '189: cf_foot_clear anchor not found'; END IF;
  EXECUTE replace(d, a, 'AND NOT EXISTS (SELECT 1 FROM marches o WHERE o.realm_id = p_realm AND o.march_type = ''OCCUPY'' AND o.status = ''MARCHING''
                         AND o.occupied_at IS NOT NULL AND o.id::text IS DISTINCT FROM p_skip
                         AND cf_rect_hit(p_x, p_y, p_n, o.target_x / 14, o.target_y / 14, 1, p_ring))   -- part 189: held squares
    ' || a);
END $patch$;

REVOKE ALL ON FUNCTION cf_occupy_target(players, text, text) FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION cf_resolve_spot_march(uuid) FROM PUBLIC, anon, authenticated;
