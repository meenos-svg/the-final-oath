-- Part 165: a CLOSED realm status — a realm kept ready for future overflow, hidden from players.
--   CLOSED      not in the realm list or the realm browser (admins still see it), nobody can move in,
--               and new lords don't start there. Open it from the admin panel when it's needed.
--   Also: new lords only start in OPEN / New realm realms (accepting_new_players follows the status),
--   and the Stress Test realm becomes CLOSED.

ALTER TABLE realms DROP CONSTRAINT IF EXISTS realms_status_ck;
ALTER TABLE realms ADD CONSTRAINT realms_status_ck CHECK (status IN ('OPEN', 'PROTECTED_NEW_REALM', 'FULL', 'MAINTENANCE', 'CLOSED'));

CREATE OR REPLACE FUNCTION cf_realm_visible(p_realm text) RETURNS boolean
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public AS $$
  SELECT (p_realm NOT LIKE 'stress-%' AND coalesce((SELECT status FROM realms WHERE id = p_realm), 'OPEN') <> 'CLOSED')
      OR EXISTS (SELECT 1 FROM admins WHERE player_id = auth.uid())
$$;
REVOKE ALL ON FUNCTION cf_realm_visible(text) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION cf_realm_visible(text) TO anon, authenticated;

CREATE OR REPLACE FUNCTION admin_set_realm(p_realm text, p_status text, p_max_population int, p_power_cap bigint) RETURNS text
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE me players := cf_admin_me(); r realms; st text := upper(coalesce(p_status, 'OPEN'));
BEGIN
  SELECT * INTO r FROM realms WHERE id = p_realm FOR UPDATE;
  IF NOT FOUND THEN RAISE EXCEPTION 'No such realm.'; END IF;
  IF st NOT IN ('OPEN', 'PROTECTED_NEW_REALM', 'FULL', 'MAINTENANCE', 'CLOSED') THEN RAISE EXCEPTION 'Unknown status.'; END IF;
  IF p_max_population IS NOT NULL AND p_max_population < 1 THEN RAISE EXCEPTION 'Population cap must be at least 1 (or empty for none).'; END IF;
  IF p_power_cap IS NOT NULL AND p_power_cap < 1 THEN RAISE EXCEPTION 'Power cap must be at least 1 (or empty for none).'; END IF;
  UPDATE realms SET status = st, max_population = p_max_population, migration_power_cap = p_power_cap,
         accepting_new_players = st IN ('OPEN', 'PROTECTED_NEW_REALM')   -- part 165: new lords only start in open realms
   WHERE id = r.id;
  PERFORM cf_admin_log(me.id, 'REALM', NULL, jsonb_build_object('realm', r.id, 'status', st, 'max_population', p_max_population,
    'power_cap', p_power_cap, 'label', r.name || ': ' || st
      || CASE WHEN p_max_population IS NOT NULL THEN ', cap ' || p_max_population || ' lords' ELSE '' END
      || CASE WHEN p_power_cap IS NOT NULL THEN ', power ≤ ' || p_power_cap ELSE '' END));
  RETURN r.name || ' updated.';
END $$;

CREATE OR REPLACE FUNCTION cf_migration_checks(me players, p_realm text) RETURNS jsonb
LANGUAGE plpgsql STABLE SECURITY DEFINER SET search_path = public AS $$
DECLARE
  t realms; adm boolean := cf_is_admin(me.id);
  cost int := cf_cfg('migration_gem_cost', 60000)::int;
  min_castle int := cf_cfg('migration_min_castle', 6)::int;
  cd interval := make_interval(hours => cf_cfg('migration_cooldown_hours', 168)::int);
  passages int := coalesce((me.items->>'REALM_PASSAGE')::int, 0);
  pop int; v_next timestamptz; ff jsonb := cf_migration_forfeit(me); ff_total bigint;
  checks jsonb := '[]'::jsonb; ok boolean; why text; busy text;
BEGIN
  SELECT * INTO t FROM realms WHERE id = p_realm;
  IF NOT FOUND THEN RAISE EXCEPTION 'That realm doesn''t exist.'; END IF;
  pop := cf_realm_population(t.id);

  -- 1. price
  checks := checks || jsonb_build_object('key', 'cost', 'ok', me.gems >= cost OR passages > 0,
    'title', CASE WHEN passages > 0 THEN 'Realm Passage ready (or ' || to_char(cost, 'FM999,999') || ' Gems)'
                  ELSE to_char(cost, 'FM999,999') || ' Gems' END,
    'detail', CASE WHEN passages > 0 THEN 'You hold ' || passages || ' Realm Passage' || CASE WHEN passages > 1 THEN 's' ELSE '' END || '.'
                   WHEN me.gems >= cost THEN 'You have ' || to_char(me.gems, 'FM999,999,999') || ' Gems.'
                   ELSE 'You need ' || to_char(cost - me.gems, 'FM999,999,999') || ' more Gems.' END);

  -- 2. the target realm
  ok := true; why := t.name || ' is open to new lords.';
  IF t.id = me.home_realm_id THEN ok := false; why := 'You already live in ' || t.name || '.';
  ELSIF t.status = 'MAINTENANCE' THEN ok := false; why := t.name || ' is closed for maintenance.';
  ELSIF t.status = 'CLOSED' THEN ok := false; why := t.name || ' is not open yet.';   -- part 165
  ELSIF NOT adm AND (t.status = 'FULL' OR (t.max_population IS NOT NULL AND pop >= t.max_population)) THEN
    ok := false; why := t.name || ' is full.';
  ELSIF NOT adm AND t.migration_power_cap IS NOT NULL AND me.power > t.migration_power_cap THEN
    ok := false; why := t.name || ' only takes lords up to ' || to_char(t.migration_power_cap, 'FM999,999,999') || ' power (you have '
      || to_char(me.power, 'FM999,999,999') || ').';
  ELSIF t.migration_power_cap IS NOT NULL THEN why := 'Power cap ' || to_char(t.migration_power_cap, 'FM999,999,999') || ': you qualify.';
  END IF;
  checks := checks || jsonb_build_object('key', 'realm', 'ok', ok, 'title', 'Target realm open', 'detail', why);

  -- 3. castle level
  checks := checks || jsonb_build_object('key', 'castle', 'ok', adm OR me.keep_level >= min_castle,
    'title', 'Castle level ' || min_castle || '+',
    'detail', 'Your castle is level ' || me.keep_level || '.');

  -- 4. alliance
  checks := checks || jsonb_build_object('key', 'alliance', 'ok', me.alliance_id IS NULL,
    'title', 'Not in an alliance',
    'detail', CASE WHEN me.alliance_id IS NULL THEN 'You are free to go.'
                   ELSE 'Leave your alliance first (alliances stay in their realm).' END);

  -- 5. marches, reinforcements, threats
  busy := CASE
    WHEN NOT cf_all_home(me.id) THEN 'Bring every march, rally, garrison and reinforcement home.'
    WHEN EXISTS (SELECT 1 FROM camps WHERE player_id = me.id) THEN 'Bring your camp home.'
    WHEN EXISTS (SELECT 1 FROM castle_reinforcements WHERE host_id = me.id) THEN 'Send home the troops reinforcing your castle.'
    WHEN EXISTS (SELECT 1 FROM marches WHERE target_type = 'KINGDOM' AND target_id = me.id::text AND status = 'MARCHING' AND player_id <> me.id)
      OR EXISTS (SELECT 1 FROM rallies WHERE target_type = 'KINGDOM' AND target_id = me.id::text AND status IN ('GATHERING', 'MARCHING'))
      THEN 'An enemy march is heading for your castle.'
    WHEN me.frenzy_until > now() THEN 'War Frenzy is still burning (' || ceil(extract(epoch FROM me.frenzy_until - now()) / 60)::int || ' min).'
    WHEN EXISTS (SELECT 1 FROM throne_reigns WHERE king_id = me.id AND (until IS NULL OR until > now())) THEN 'A reigning sovereign can''t leave the realm.'
    END;
  checks := checks || jsonb_build_object('key', 'marches', 'ok', busy IS NULL,
    'title', 'All troops home, no threats',
    'detail', coalesce(busy, 'Every march is home and nobody is coming for you.'));

  -- 6. hospital: kept as it is
  checks := checks || jsonb_build_object('key', 'hospital', 'ok', true,
    'title', 'Hospital travels with you', 'detail', 'Wounded troops stay in your hospital, nothing is lost.');

  -- 7. cooldown
  v_next := me.realm_moved_at + cd;
  checks := checks || jsonb_build_object('key', 'cooldown', 'ok', adm OR v_next IS NULL OR v_next <= now(),
    'title', 'Move cooldown clear',
    'detail', CASE WHEN v_next IS NULL OR v_next <= now() OR adm THEN 'Ready.'
                   WHEN v_next - now() > interval '1 day' THEN 'You can move again in ' || extract(day FROM v_next - now())::int || ' days.'
                   ELSE 'You can move again in ' || ceil(extract(epoch FROM v_next - now()) / 3600)::int || ' hours.' END,
    'next_at', v_next);

  -- 8. resources (a warning, not a blocker: confirmed with a checkbox)
  ff_total := (ff->>'food')::bigint + (ff->>'timber')::bigint + (ff->>'stone')::bigint + (ff->>'gold')::bigint;
  checks := checks || jsonb_build_object('key', 'resources', 'ok', true, 'warn', ff_total > 0,
    'title', CASE WHEN ff_total > 0 THEN 'Excess resources will be lost' ELSE 'Resources safe' END,
    'detail', CASE WHEN ff_total > 0 THEN 'Open resources above your Storehouse protection are forfeited on moving. Bag items and Gems travel intact.'
                   ELSE 'Everything is within your Storehouse protection. Bag items and Gems travel intact.' END);

  RETURN jsonb_build_object(
    'realm', t.id, 'realm_name', t.name, 'cost', cost, 'gems', me.gems, 'passages', passages,
    'admin', adm, 'forfeit', ff, 'forfeit_total', ff_total,
    'ready', NOT EXISTS (SELECT 1 FROM jsonb_array_elements(checks) c WHERE NOT (c->>'ok')::boolean),
    'checks', checks);
END $$;

CREATE OR REPLACE FUNCTION realm_directory() RETURNS jsonb
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public AS $$
  SELECT coalesce(jsonb_agg(x ORDER BY (x->>'number')::int), '[]'::jsonb) FROM (
    SELECT jsonb_build_object(
      'id', r.id, 'name', r.name, 'theme', r.biome_theme,
      'number', row_number() OVER (ORDER BY r.opened_at, r.id),
      'age_days', GREATEST(0, extract(day FROM now() - r.opened_at))::int,
      'status', CASE WHEN r.status = 'OPEN' AND r.max_population IS NOT NULL AND cf_realm_population(r.id) >= r.max_population THEN 'FULL' ELSE r.status END,
      'population', cf_realm_population(r.id), 'max_population', r.max_population, 'power_cap', r.migration_power_cap,
      'home', r.id = (SELECT home_realm_id FROM players WHERE id = auth.uid()),
      'king', (SELECT username FROM players WHERE id = cf_realm_king(r.id)),
      'king_tag', (SELECT a.tag FROM players p JOIN alliances a ON a.id = p.alliance_id WHERE p.id = cf_realm_king(r.id)),
      'top_lords', (SELECT coalesce(jsonb_agg(jsonb_build_object('name', p.username, 'tag', a.tag, 'power', p.power, 'castle', p.keep_level) ORDER BY p.power DESC), '[]'::jsonb)
                      FROM (SELECT * FROM players WHERE home_realm_id = r.id AND NOT is_bot ORDER BY power DESC LIMIT 5) p
                      LEFT JOIN alliances a ON a.id = p.alliance_id),
      'top_alliances', (SELECT coalesce(jsonb_agg(jsonb_build_object('name', s.name, 'tag', s.tag, 'power', s.pw, 'members', s.n) ORDER BY s.pw DESC), '[]'::jsonb)
                      FROM (SELECT a.name, a.tag, sum(p.power) pw, count(*) n FROM alliances a JOIN players p ON p.alliance_id = a.id
                             WHERE a.realm_id = r.id GROUP BY a.id ORDER BY sum(p.power) DESC LIMIT 3) s)
    ) x FROM realms r
    WHERE cf_realm_visible(r.id)   -- part 165: CLOSED and test realms are admins-only
  ) q
$$;

UPDATE realms SET accepting_new_players = status IN ('OPEN', 'PROTECTED_NEW_REALM');
UPDATE realms SET status = 'CLOSED', accepting_new_players = false WHERE id LIKE 'stress-%';
