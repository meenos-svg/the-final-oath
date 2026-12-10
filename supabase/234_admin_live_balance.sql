-- 234: Oath Command's Live and Balance tabs (admins only, read-only).
--   admin_live(): players online (5 min) / today / this week, sign-ups, newest lords, top power, rallies in progress,
--     marches out, open bug reports, each realm's dragon and wyrm, wars, and "worth a look" lords (near-cap resources,
--     huge gem balances, giant armies).
--   admin_economy(player): the same economy breakdown the player sees (my_economy), for any lord.
--   admin_balance_tables(): troop stats for every class and tier with upkeep per hour, and the level tables
--     (production, storehouse, batch, march, wall, ward, traps, rally and reinforce caps) for levels 1-25.

CREATE OR REPLACE FUNCTION admin_live() RETURNS jsonb
LANGUAGE plpgsql VOLATILE SECURITY DEFINER SET search_path = public AS $$
DECLARE me players := cf_admin_me();
BEGIN
  RETURN jsonb_build_object(
    'online_now', (SELECT count(*) FROM players WHERE NOT is_bot AND last_seen_at > now() - interval '5 minutes'),
    'active_day', (SELECT count(*) FROM players WHERE NOT is_bot AND last_seen_at > now() - interval '1 day'),
    'active_week', (SELECT count(*) FROM players WHERE NOT is_bot AND last_seen_at > now() - interval '7 days'),
    'players', (SELECT count(*) FROM players WHERE NOT is_bot),
    'bots', (SELECT count(*) FROM players WHERE is_bot),
    'new_day', (SELECT count(*) FROM players WHERE NOT is_bot AND created_at > now() - interval '1 day'),
    'new_week', (SELECT count(*) FROM players WHERE NOT is_bot AND created_at > now() - interval '7 days'),
    'online', coalesce((SELECT jsonb_agg(jsonb_build_object('id', id, 'name', username, 'keep', keep_level, 'seen', last_seen_at) ORDER BY last_seen_at DESC)
      FROM (SELECT * FROM players WHERE NOT is_bot AND last_seen_at > now() - interval '15 minutes' ORDER BY last_seen_at DESC LIMIT 30) o), '[]'::jsonb),
    'newest', coalesce((SELECT jsonb_agg(jsonb_build_object('id', id, 'name', username, 'keep', keep_level, 'joined', created_at, 'seen', last_seen_at) ORDER BY created_at DESC)
      FROM (SELECT * FROM players WHERE NOT is_bot ORDER BY created_at DESC LIMIT 10) n), '[]'::jsonb),
    'top', coalesce((SELECT jsonb_agg(jsonb_build_object('id', id, 'name', username, 'keep', keep_level, 'power', power) ORDER BY power DESC)
      FROM (SELECT * FROM players WHERE NOT is_bot ORDER BY power DESC LIMIT 5) t), '[]'::jsonb),
    'rallies', coalesce((SELECT jsonb_agg(jsonb_build_object('target', r.target_name, 'type', r.target_type, 'status', r.status,
        'leader', (SELECT username FROM players WHERE id = r.leader_id), 'at', coalesce(r.arrives_at, r.launch_at)) ORDER BY coalesce(r.arrives_at, r.launch_at))
      FROM rallies r WHERE r.status IN ('GATHERING', 'MARCHING')), '[]'::jsonb),
    'marches_out', (SELECT count(*) FROM marches m JOIN players p ON p.id = m.player_id AND NOT p.is_bot WHERE m.status IN ('MARCHING', 'ARRIVED', 'RETURNING')),
    'bugs_new', (SELECT count(*) FROM bug_reports WHERE status = 'NEW'),
    'realms', coalesce((SELECT jsonb_agg(jsonb_build_object('id', rl.id, 'name', rl.name, 'status', rl.status,
        'players', (SELECT count(*) FROM players WHERE home_realm_id = rl.id AND NOT is_bot),
        'dragon', (SELECT jsonb_build_object('name', d.name, 'status', d.status, 'hp_pct', CASE WHEN d.max_hp > 0 THEN round(d.hp * 100.0 / d.max_hp) END,
            'flees_at', d.flees_at, 'respawn_at', d.respawn_at, 'slain_by', d.slain_by_name) FROM dragons d WHERE d.realm_id = rl.id ORDER BY d.spawned_at DESC NULLS LAST LIMIT 1),
        'wyrm', (SELECT jsonb_build_object('name', w.name, 'status', w.status, 'hp_pct', CASE WHEN w.max_hp > 0 THEN round(w.hp * 100.0 / w.max_hp) END,
            'rises_at', w.rises_at, 'leaves_at', w.leaves_at) FROM wyrms w WHERE w.realm_id = rl.id ORDER BY w.rises_at DESC NULLS LAST LIMIT 1)) ORDER BY rl.id)
      FROM realms rl), '[]'::jsonb),
    'wars', coalesce((SELECT jsonb_agg(jsonb_build_object('a', realm_a, 'b', realm_b, 'status', status, 'ends_at', ends_at, 'score_a', score_a, 'score_b', score_b))
      FROM realm_wars WHERE status NOT IN ('ENDED', 'DONE', 'CANCELLED')), '[]'::jsonb),
    'watch', coalesce((SELECT jsonb_agg(jsonb_build_object('id', id, 'name', username, 'why', why)) FROM (
        SELECT id, username, concat_ws(', ',
          CASE WHEN GREATEST(food, timber, stone, gold) >= 900000000 THEN 'resources near the cap' END,
          CASE WHEN gems >= 500000 THEN to_char(gems, 'FM999,999,999') || ' gems' END,
          CASE WHEN infantry + cavalry + archers + mages + siege >= 5000000 THEN 'over 5M troops' END) AS why
        FROM players WHERE NOT is_bot AND NOT cf_is_admin(id)
          AND (GREATEST(food, timber, stone, gold) >= 900000000 OR gems >= 500000 OR infantry + cavalry + archers + mages + siege >= 5000000)
        ORDER BY power DESC LIMIT 20) w), '[]'::jsonb),
    'at', now());
END $$;

-- my_economy for any lord: made from my_economy's own text so the numbers always match what the player sees.
DO $patch$
DECLARE d text := pg_get_functiondef('public.my_economy()'::regprocedure);
        a text := 'SELECT * INTO p FROM players WHERE id = auth.uid();';
BEGIN
  IF position(a IN d) = 0 THEN RAISE EXCEPTION '234: my_economy anchor not found'; END IF;
  d := replace(d, a, 'PERFORM cf_admin_me(); SELECT * INTO p FROM players WHERE id = p_player;');
  d := replace(d, 'FUNCTION public.my_economy()', 'FUNCTION public.admin_economy(p_player uuid)');
  d := replace(d, ' STABLE ', ' VOLATILE ');
  EXECUTE d;
END $patch$;

CREATE OR REPLACE FUNCTION admin_balance_tables() RETURNS jsonb
LANGUAGE plpgsql VOLATILE SECURITY DEFINER SET search_path = public AS $$
DECLARE me players := cf_admin_me();
BEGIN
  RETURN jsonb_build_object(
    'troops', (SELECT jsonb_agg(jsonb_build_object('class', k, 'tier', t, 'name', s.name, 'atk', s.atk, 'def', s.def, 'hp', s.hp, 'speed', s.speed,
        'load', s.load, 'secs', s.secs, 'food', s.food, 'timber', s.timber, 'stone', s.stone, 'gold', s.gold, 'power', s.power,
        'upkeep', cf_upkeep_rate(t)) ORDER BY k, t)
      FROM unnest(ARRAY['infantry', 'cavalry', 'archers', 'mages', 'siege']) k, generate_series(1, 4) t, LATERAL cf_troop_stats(k, t) s),
    'levels', (SELECT jsonb_object_agg(tb, (SELECT jsonb_agg(cf_lvl_value(tb, l) ORDER BY l) FROM generate_series(1, 25) l))
      FROM unnest(ARRAY['plot_out', 'vault_fw', 'batch_cap', 'march_base', 'wall_hp', 'ward_cap', 'trap_cap', 'rally_cap', 'reinforce_cap']) tb));
END $$;

REVOKE ALL ON FUNCTION admin_live() FROM PUBLIC, anon;
REVOKE ALL ON FUNCTION admin_economy(uuid) FROM PUBLIC, anon;
REVOKE ALL ON FUNCTION admin_balance_tables() FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION admin_live() TO authenticated;
GRANT EXECUTE ON FUNCTION admin_economy(uuid) TO authenticated;
GRANT EXECUTE ON FUNCTION admin_balance_tables() TO authenticated;
