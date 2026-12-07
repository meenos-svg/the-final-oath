-- Part 184: alliance territory, part 4 (map). realm_layout tells the app which alliance a gate bridges for
-- (bridge_id / bridge tag) and whether the gate can bridge now, so the map draws the 19 x 19 bridge as that
-- alliance's land and the placement preview can name the right gate blocker.

DO $$
DECLARE src text := pg_get_functiondef('realm_layout(text)'::regprocedure);
  old text := $o$'x', g.gx, 'y', g.gy, 'state', g.state,$o$;
  new text := $o$'x', g.gx, 'y', g.gy, 'state', g.state,
                    'bridge_id', g.bridge_alliance_id, 'bridge', (SELECT a.tag FROM alliances a WHERE a.id = g.bridge_alliance_id),
                    'bridging', cf_gate_bridging(g),   -- part 184$o$;
BEGIN
  IF position('part 184' IN src) > 0 THEN RETURN; END IF;
  IF position(old IN src) = 0 THEN RAISE EXCEPTION 'part 184: realm_layout text not as expected'; END IF;
  EXECUTE replace(src, old, new);
END $$;
