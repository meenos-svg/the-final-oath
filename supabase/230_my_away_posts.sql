-- 230: troops left at a post show in the march log.
--   my_away_posts(): your landmark garrisons and castle reinforcements (troops away from home that aren't a moving
--   march), with the place's name and troop count, so the map's march log can list them with Withdraw / Recall.

CREATE OR REPLACE FUNCTION my_away_posts() RETURNS jsonb
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public AS $$
  SELECT coalesce(jsonb_agg(x ORDER BY x->>'since'), '[]'::jsonb) FROM (
    SELECT jsonb_build_object('kind', 'GARRISON', 'id', g.landmark_id, 'name', coalesce(l.name, 'Landmark'),
             'troops', cf_unit_count(g.troops_json), 'since', g.joined_at) x
      FROM landmark_garrisons g LEFT JOIN landmarks l ON l.id = g.landmark_id WHERE g.player_id = auth.uid()
    UNION ALL
    SELECT jsonb_build_object('kind', 'REINFORCE', 'id', c.host_id, 'name', coalesce(h.username, 'an ally'),
             'troops', cf_unit_count(c.troops_json), 'since', c.arrived_at)
      FROM castle_reinforcements c LEFT JOIN players h ON h.id = c.host_id WHERE c.player_id = auth.uid()
  ) q
$$;
REVOKE ALL ON FUNCTION my_away_posts() FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION my_away_posts() TO authenticated;
