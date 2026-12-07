-- Part 196: shared report cards carry map squares, so their 📍 badge shows and jumps to the right spot.
-- Battle reports keep tiles (def_tile, 6 a square) and squares (def_xy); scout reports keep server units (14 a square).
-- Before this the card used tiles/units, which never fit the 0..899 check, so shared report cards had no 📍.

CREATE OR REPLACE FUNCTION public.cf_share_card(me players, p_kind text, p_ref text, p_x integer, p_y integer, p_label text)
 RETURNS jsonb
 LANGUAGE plpgsql
 STABLE SECURITY DEFINER
 SET search_path TO 'public'
AS $function$
DECLARE b battle_logs; s scout_reports; xy jsonb; x int; y int;
BEGIN
  IF p_kind = 'REPORT' THEN
    SELECT * INTO b FROM battle_logs WHERE id::text = p_ref;
    IF NOT FOUND OR NOT (b.attacker_id = me.id OR b.defender_id = me.id
        OR (me.alliance_id IS NOT NULL AND me.alliance_id IN (b.attacker_alliance_id, b.defender_alliance_id))) THEN
      RAISE EXCEPTION 'You can only share your own (or your alliance''s) reports.';
    END IF;
    xy := b.details -> 'def_xy';                                  -- squares
    IF xy IS NOT NULL THEN x := (xy ->> 0)::int; y := (xy ->> 1)::int;
    ELSE xy := b.details -> 'def_tile'; x := (xy ->> 0)::int / 6; y := (xy ->> 1)::int / 6; END IF;
    RETURN jsonb_build_object('kind', 'REPORT', 'ref', b.id, 'type', b.battle_type, 'win', b.victory,
      'att', b.attacker_name, 'att_tag', (SELECT tag FROM alliances WHERE id = b.attacker_alliance_id),
      'def', b.defender_name, 'def_tag', (SELECT tag FROM alliances WHERE id = b.defender_alliance_id),
      'att_lost', b.attacker_losses, 'def_lost', b.defender_losses,
      'loot', b.loot_food + b.loot_timber + b.loot_stone + b.loot_gold, 'at', b.created_at)
      || CASE WHEN x BETWEEN 0 AND 899 AND y BETWEEN 0 AND 899 THEN jsonb_build_object('x', x, 'y', y) ELSE '{}'::jsonb END;
  ELSIF p_kind = 'SCOUT' THEN
    SELECT * INTO s FROM scout_reports WHERE id::text = p_ref;
    IF NOT FOUND OR NOT (s.scout_id = me.id OR s.target_id = me.id) THEN RAISE EXCEPTION 'You can only share your own scout reports.'; END IF;
    x := (s.report ->> 'x')::int / 14; y := (s.report ->> 'y')::int / 14;   -- server units → squares
    RETURN jsonb_build_object('kind', 'SCOUT', 'ref', s.id, 'scout', s.scout_name, 'target', s.target_name,
      'target_tag', s.report ->> 'tag', 'power', (s.report ->> 'power')::bigint, 'keep', (s.report ->> 'keep')::int,
      'intel', s.intel_level, 'at', s.created_at)
      || CASE WHEN x BETWEEN 0 AND 899 AND y BETWEEN 0 AND 899 THEN jsonb_build_object('x', x, 'y', y) ELSE '{}'::jsonb END;
  ELSIF p_kind = 'COORD' THEN
    IF p_x IS NULL OR p_y IS NULL OR p_x NOT BETWEEN 0 AND 899 OR p_y NOT BETWEEN 0 AND 899 THEN RAISE EXCEPTION 'That spot is off the map.'; END IF;
    RETURN jsonb_build_object('kind', 'COORD', 'x', p_x, 'y', p_y, 'label', left(trim(coalesce(p_label, '')), 60));
  END IF;
  RAISE EXCEPTION 'Unknown share.';
END $function$;

REVOKE ALL ON FUNCTION public.cf_share_card(players, text, text, integer, integer, text) FROM PUBLIC, anon, authenticated;
