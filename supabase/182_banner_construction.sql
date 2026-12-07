-- Part 182: alliance territory, part 2 (construction marches).
--   A new banner is a building site (state CONSTRUCTING): it holds no land and anchors nothing until it's built.
--   Any member sends builders: a REINFORCE march to the BANNER. On arrival the troops work the site; the build
--   rate is the total troop power working (a ~50k tier-1 march takes about an hour; more troops, faster; never
--   under 10 minutes). Progress is settled from timestamps (no per-second updates). When done the banner turns
--   ACTIVE (its land appears, supply lines recompute) and every builder's troops return home. Builders can be
--   called back early (leave_banner_build); if the site is burned they return too.

ALTER TABLE alliance_banners ADD COLUMN IF NOT EXISTS build_points numeric NOT NULL DEFAULT 0;
ALTER TABLE alliance_banners ADD COLUMN IF NOT EXISTS build_rate numeric NOT NULL DEFAULT 0;
ALTER TABLE alliance_banners ADD COLUMN IF NOT EXISTS build_at timestamptz NOT NULL DEFAULT now();
ALTER TABLE alliance_banners ADD COLUMN IF NOT EXISTS build_required numeric NOT NULL DEFAULT 3420000000;   -- ~950k power for an hour

CREATE TABLE IF NOT EXISTS banner_builders (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  banner_id uuid NOT NULL REFERENCES alliance_banners(id) ON DELETE CASCADE,
  player_id uuid NOT NULL REFERENCES players(id) ON DELETE CASCADE,
  march_id uuid,
  troops_json jsonb NOT NULL,
  rate numeric NOT NULL,
  joined_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS banner_builders_banner ON banner_builders (banner_id);
ALTER TABLE banner_builders ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON banner_builders FROM anon, authenticated;

-- fold the time since build_at into build_points
CREATE OR REPLACE FUNCTION cf_build_settle(p_banner uuid) RETURNS alliance_banners
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE b alliance_banners;
BEGIN
  UPDATE alliance_banners SET build_points = least(build_required,
           build_points + least(build_rate, build_required / 600.0) * greatest(0, extract(epoch FROM now() - build_at))),
         build_at = now()
   WHERE id = p_banner AND state = 'CONSTRUCTING' RETURNING * INTO b;
  RETURN b;
END $$;

-- send every builder of a site home (troops back to the city at once)
CREATE OR REPLACE FUNCTION cf_build_release(p_banner uuid) RETURNS void
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE r banner_builders;
BEGIN
  FOR r IN SELECT * FROM banner_builders WHERE banner_id = p_banner LOOP
    PERFORM cf_return_troops(r.player_id, r.troops_json);
  END LOOP;
  DELETE FROM banner_builders WHERE banner_id = p_banner;
END $$;

-- finish the site if its work is done
CREATE OR REPLACE FUNCTION cf_build_check(p_banner uuid) RETURNS boolean
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE b alliance_banners := cf_build_settle(p_banner);
BEGIN
  IF b.id IS NULL OR b.build_points < b.build_required THEN RETURN false; END IF;
  PERFORM cf_build_release(b.id);
  UPDATE alliance_banners SET state = 'ACTIVE', build_rate = 0, build_points = build_required WHERE id = b.id;   -- trigger recomputes supply lines
  PERFORM cf_system_message(b.alliance_id, format('A banner at (%s, %s) is built: its land is ours. The builders are heading home.',
    floor(b.gx / 6.0), floor(b.gy / 6.0)));
  RETURN true;
END $$;

-- a build march arrived (called from cf_resolve_banner_march for REINFORCE marches)
CREATE OR REPLACE FUNCTION cf_build_arrive(p_march marches) RETURNS void
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE b alliance_banners; who players;
BEGIN
  UPDATE marches SET status = 'COMPLETED', returns_at = now() WHERE id = p_march.id;
  SELECT * INTO who FROM players WHERE id = p_march.player_id;
  SELECT * INTO b FROM alliance_banners WHERE id::text = p_march.target_id FOR UPDATE;
  IF NOT FOUND OR b.state <> 'CONSTRUCTING' OR b.alliance_id IS DISTINCT FROM who.alliance_id THEN
    PERFORM cf_march_home(p_march, p_march.troops_json);   -- built, burned or no longer ours: turn back
    RETURN;
  END IF;
  PERFORM cf_build_settle(b.id);
  INSERT INTO banner_builders (banner_id, player_id, march_id, troops_json, rate)
    VALUES (b.id, p_march.player_id, p_march.id, p_march.troops_json, greatest(1, coalesce(p_march.troop_power, 0)));
  UPDATE alliance_banners SET build_rate = (SELECT sum(rate) FROM banner_builders WHERE banner_id = b.id) WHERE id = b.id;
  PERFORM cf_build_check(b.id);
END $$;

-- the site a build march heads for (same shape as cf_banner_target)
CREATE OR REPLACE FUNCTION cf_build_target(p_src players, p_id text, OUT x integer, OUT y integer, OUT tname text, OUT defense bigint)
LANGUAGE plpgsql STABLE SECURITY DEFINER SET search_path = public AS $$
DECLARE b alliance_banners;
BEGIN
  SELECT * INTO b FROM alliance_banners WHERE id::text = p_id;
  IF NOT FOUND THEN RAISE EXCEPTION 'That banner site is already gone.'; END IF;
  IF b.realm_id <> p_src.home_realm_id THEN RAISE EXCEPTION 'That banner site is in another realm.'; END IF;
  IF p_src.alliance_id IS NULL OR b.alliance_id <> p_src.alliance_id THEN RAISE EXCEPTION 'Only members of its alliance can build a banner.'; END IF;
  IF b.state <> 'CONSTRUCTING' THEN RAISE EXCEPTION 'That banner is already built.'; END IF;
  x := cf_units_of(b.gx); y := cf_units_of(b.gy); tname := 'Banner site'; defense := 0;
END $$;

-- call your builders back early
CREATE OR REPLACE FUNCTION leave_banner_build(p_banner uuid) RETURNS jsonb
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE me players := cf_me_for_update(); r banner_builders; n int := 0;
BEGIN
  PERFORM cf_build_settle(p_banner);
  FOR r IN SELECT * FROM banner_builders WHERE banner_id = p_banner AND player_id = me.id LOOP
    PERFORM cf_return_troops(me.id, r.troops_json);
    DELETE FROM banner_builders WHERE id = r.id;
    n := n + 1;
  END LOOP;
  IF n = 0 THEN RAISE EXCEPTION 'You have no builders at that site.'; END IF;
  UPDATE alliance_banners SET build_rate = coalesce((SELECT sum(rate) FROM banner_builders WHERE banner_id = p_banner), 0) WHERE id = p_banner;
  RETURN jsonb_build_object('returned', n);
END $$;
REVOKE ALL ON FUNCTION leave_banner_build(uuid) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION leave_banner_build(uuid) TO authenticated;

-- every minute: finish sites whose work is done
CREATE OR REPLACE FUNCTION cf_build_tick() RETURNS int
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE v uuid; n int := 0;
BEGIN
  FOR v IN SELECT id FROM alliance_banners WHERE state = 'CONSTRUCTING' AND build_rate > 0
            AND build_points + least(build_rate, build_required / 600.0) * extract(epoch FROM now() - build_at) >= build_required LOOP
    IF cf_build_check(v) THEN n := n + 1; END IF;
  END LOOP;
  RETURN n;
END $$;

-- a site burned or taken down: its builders go home first
CREATE OR REPLACE FUNCTION cf_build_release_trg() RETURNS trigger LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
BEGIN
  PERFORM cf_build_release(OLD.id);
  RETURN OLD;
END $$;
DROP TRIGGER IF EXISTS cf_build_release ON alliance_banners;
CREATE TRIGGER cf_build_release BEFORE DELETE ON alliance_banners FOR EACH ROW EXECUTE FUNCTION cf_build_release_trg();

-- new banners start as sites
DO $$
DECLARE src text := pg_get_functiondef('plant_banner(integer,integer)'::regprocedure);
  ins_old text := 'INSERT INTO alliance_banners (alliance_id, realm_id, gx, gy, placed_by) VALUES (me.alliance_id, me.home_realm_id, sx * 6 + 3, sy * 6 + 3, me.id);';
  ins_new text := 'INSERT INTO alliance_banners (alliance_id, realm_id, gx, gy, placed_by, state) VALUES (me.alliance_id, me.home_realm_id, sx * 6 + 3, sy * 6 + 3, me.id, ''CONSTRUCTING'');   -- part 182';
  msg_old text := $o$format('%s planted a banner at (%s, %s) for %s Stone and %s Wood from the Treasury.',$o$;
  msg_new text := $o$format('%s placed a banner site at (%s, %s) for %s Stone and %s Wood from the Treasury. Send troops to build it!',$o$;
BEGIN
  IF position('part 182' IN src) > 0 THEN RETURN; END IF;
  IF position(ins_old IN src) = 0 OR position(msg_old IN src) = 0 THEN RAISE EXCEPTION 'part 182: plant_banner text not as expected'; END IF;
  EXECUTE replace(replace(src, ins_old, ins_new), msg_old, msg_new);
END $$;

-- dispatch_march: REINFORCE a BANNER = builders for one of your alliance's sites
DO $$
DECLARE src text := pg_get_functiondef('dispatch_march(text,text,text,bigint,bigint,bigint,bigint,boolean)'::regprocedure);
  a_old text := $o$IF p_type = 'REINFORCE' AND p_target_type NOT IN ('STRONGHOLD','LANDMARK','KINGDOM') THEN$o$;
  a_new text := $o$IF p_type = 'REINFORCE' AND p_target_type NOT IN ('STRONGHOLD','LANDMARK','KINGDOM','BANNER') THEN   -- part 182: BANNER = builders$o$;
  b_old text := $o$ELSIF p_target_type = 'BANNER' THEN$o$;
  b_new text := $o$ELSIF p_target_type = 'BANNER' AND p_type = 'REINFORCE' THEN   -- part 182
      t := cf_build_target(src, p_target_id);
    ELSIF p_target_type = 'BANNER' THEN$o$;
BEGIN
  IF position('part 182' IN src) > 0 THEN RETURN; END IF;
  IF position(a_old IN src) = 0 OR position(b_old IN src) = 0 THEN RAISE EXCEPTION 'part 182: dispatch_march text not as expected'; END IF;
  EXECUTE replace(replace(src, a_old, a_new), b_old, b_new);
END $$;

-- cf_resolve_banner_march: a REINFORCE march is a build march
DO $$
DECLARE src text := pg_get_functiondef('cf_resolve_banner_march'::regproc);
BEGIN
  IF position('part 182' IN src) > 0 THEN RETURN; END IF;
  IF position('IF NOT FOUND THEN RETURN; END IF;' IN src) = 0 THEN RAISE EXCEPTION 'part 182: cf_resolve_banner_march text not as expected'; END IF;
  src := regexp_replace(src, 'IF NOT FOUND THEN RETURN; END IF;',
    E'IF NOT FOUND THEN RETURN; END IF;\n  IF m.march_type = ''REINFORCE'' THEN PERFORM cf_build_arrive(m); RETURN; END IF;   -- part 182: builders');
  EXECUTE src;
END $$;

-- the district clock (every minute) finishes built sites
DO $$
DECLARE src text := pg_get_functiondef('cf_district_tick'::regproc);
BEGIN
  IF position('part 182' IN src) > 0 THEN RETURN; END IF;
  src := replace(src, 'PERFORM cf_treasury_income();   -- part 181', E'PERFORM cf_treasury_income();   -- part 181\n  PERFORM cf_build_tick();   -- part 182');
  IF position('part 182' IN src) = 0 THEN RAISE EXCEPTION 'part 182: cf_district_tick anchor not found'; END IF;
  EXECUTE src;
END $$;

REVOKE ALL ON FUNCTION cf_build_settle(uuid), cf_build_release(uuid), cf_build_check(uuid), cf_build_arrive(marches),
  cf_build_target(players, text), cf_build_tick() FROM PUBLIC, anon, authenticated;
