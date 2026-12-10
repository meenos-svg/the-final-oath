-- 229: "Bring everything home" messages now say what's still out and where.
--   cf_away_list(player) lists every march, rally, landmark garrison and castle reinforcement that keeps
--   cf_all_home false, e.g. "garrison at Frostcrag Storehouse; reinforcing Lord Aldric".
--   Teleport, teleport invites, district moves, the war rift and realm migration checks all add it.

CREATE OR REPLACE FUNCTION cf_away_list(p_id uuid) RETURNS text
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public AS $$
  SELECT coalesce(string_agg(t, '; '), 'nothing') FROM (
    SELECT CASE m.status WHEN 'RETURNING' THEN 'a march on its way home'
             ELSE 'a march ' || CASE WHEN m.status = 'ARRIVED' THEN 'at ' ELSE 'heading to ' END ||
               coalesce((SELECT l.name FROM landmarks l WHERE l.id = m.target_id),
                        (SELECT 'Lord ' || p.username FROM players p WHERE p.id::text = m.target_id),
                        CASE upper(m.target_type) WHEN 'RTILE' THEN 'a resource tile' WHEN 'RESOURCE' THEN 'a resource tile'
                          WHEN 'MONSTER' THEN 'a monster' WHEN 'BOSS' THEN 'a rally boss' WHEN 'DRAGON' THEN 'the dragon' WHEN 'WYRM' THEN 'the wyrm'
                          WHEN 'STRONGHOLD' THEN 'a stronghold' WHEN 'BASTION' THEN 'the Bastion' WHEN 'LANDMARK' THEN 'a landmark'
                          ELSE 'a spot on the map' END) END AS t
      FROM marches m WHERE m.player_id = p_id AND m.status IN ('MARCHING', 'ARRIVED', 'RETURNING') AND m.rally_id IS NULL
    UNION ALL
    SELECT 'in a rally led by ' || coalesce((SELECT username FROM players WHERE id = r.leader_id), 'an ally')
      FROM rally_participants rp JOIN rallies r ON r.id = rp.rally_id WHERE rp.player_id = p_id AND r.status IN ('GATHERING', 'MARCHING')
    UNION ALL
    SELECT 'garrison at ' || coalesce(l.name, 'a landmark') || ' (withdraw it there)'
      FROM landmark_garrisons g LEFT JOIN landmarks l ON l.id = g.landmark_id WHERE g.player_id = p_id
    UNION ALL
    SELECT 'reinforcing Lord ' || coalesce(h.username, '?') || ' (recall from your Embassy)'
      FROM castle_reinforcements c LEFT JOIN players h ON h.id = c.host_id WHERE c.player_id = p_id
  ) x
$$;
REVOKE ALL ON FUNCTION cf_away_list(uuid) FROM PUBLIC, anon, authenticated;

DO $patch$
DECLARE f text; d text; n text;
BEGIN
  FOREACH f IN ARRAY ARRAY['public.cf_teleport(players,text,integer,integer)', 'public.answer_teleport_invite(uuid,boolean)',
                           'public.choose_district(integer)', 'public.war_teleport(integer)'] LOOP
    d := pg_get_functiondef(f::regprocedure);
    IF position('cf_away_list' IN d) > 0 THEN CONTINUE; END IF;
    n := regexp_replace(d, 'RAISE EXCEPTION ''(Bring every march[^'']*)\.''', 'RAISE EXCEPTION ''\1. Still out: %.'', cf_away_list(me.id)');
    IF n = d THEN RAISE EXCEPTION '229: anchor not found in %', f; END IF;
    EXECUTE n;
  END LOOP;
  d := pg_get_functiondef('public.cf_migration_checks(players,text)'::regprocedure);
  IF position('cf_away_list' IN d) = 0 THEN
    n := replace(d, '''Bring every march, rally, garrison and reinforcement home.''',
                 '''Bring every march, rally, garrison and reinforcement home. Still out: '' || cf_away_list(me.id) || ''.''');
    IF n = d THEN RAISE EXCEPTION '229: anchor not found in cf_migration_checks'; END IF;
    EXECUTE n;
  END IF;
END $patch$;
