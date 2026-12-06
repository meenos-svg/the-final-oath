-- Part 172: District War test controls for the Admin panel (until the event runs on set dates and cycles).
-- admin_district_war(realm, action, target, mail):
--   START, BORDER_WARS, CROWNLANDS        start or jump the phase clock (mail = send the phase mail to every lord)
--   OPEN_SIEGES                           open every declared siege's window now (skips the 1-hour notice)
--   WIN_SIEGES / FAIL_SIEGES              end open sieges now: attackers win / defenders hold
--   CLEAR_PEACE                           drop the 24-hour peace on every gate and capital
--   SEAL_GATE / OPEN_GATE (target = gate) seal or open one gate (holders keep it: OPEN of a held gate makes it HELD)
--   RESET                                 back to before launch: sieges cancelled, garrisons home, guardians back, rulers cleared
-- admin_district_war_info() lists every realm's phase, open sieges, rulers and gates.

CREATE OR REPLACE FUNCTION cf_district_phase(p_realm text, p_phase text, p_mail boolean) RETURNS void
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE v_subject text; v_body text; p record; s int;
BEGIN
  UPDATE realm_war_state SET phase = p_phase, phase_started_at = now() WHERE realm_id = p_realm;
  IF p_phase = 'PREVIEW' THEN
    UPDATE border_gates SET state = CASE WHEN holder_alliance_id IS NULL THEN 'OPEN' ELSE 'HELD' END WHERE realm_id = p_realm;
    RETURN;
  ELSIF p_phase = 'SEALED' THEN
    UPDATE border_gates SET state = 'SEALED' WHERE realm_id = p_realm;
    v_subject := 'The District Wars begin';
    v_body := 'Every gate between the districts is sealed for 7 days. Unite your district: an alliance leader or officer can declare a siege on its Capital Keep. The Keep''s holder becomes its Ruling House: +15% production, +5% attack, and a share of the district''s gathering.';
  ELSIF p_phase = 'BORDER_WARS' THEN
    UPDATE border_gates SET state = CASE WHEN holder_alliance_id IS NULL THEN 'OPEN' ELSE 'HELD' END WHERE realm_id = p_realm AND level = 1;
    UPDATE border_gates SET state = 'SEALED' WHERE realm_id = p_realm AND level = 2;
    v_subject := 'The Border Wars begin';
    v_body := 'The four Border Gates have unsealed. Besiege a gate to hold the way between districts, and contest the Grand Fortresses on the inner edges. The Imperial Gates stay sealed until day 22.';
  ELSE
    UPDATE border_gates SET state = CASE WHEN holder_alliance_id IS NULL THEN 'OPEN' ELSE 'HELD' END WHERE realm_id = p_realm;
    v_subject := 'The Crownlands Conquest begins';
    v_body := 'The Imperial Gates have opened. The way to the Realm Throne is through them: take one, then take the Throne.';
  END IF;
  PERFORM cf_realm_post(p_realm, v_subject || '! ' || v_body);
  FOR s IN 1..5 LOOP PERFORM cf_district_post(p_realm, s, v_subject || '!'); END LOOP;
  IF p_mail THEN
    FOR p IN SELECT id FROM players WHERE home_realm_id = p_realm AND NOT is_bot LOOP
      PERFORM cf_system_mail(p.id, v_subject, v_body);
    END LOOP;
  END IF;
END $$;

CREATE OR REPLACE FUNCTION cf_district_phase(p_realm text, p_phase text) RETURNS void
LANGUAGE sql SECURITY DEFINER SET search_path = public AS $$ SELECT cf_district_phase(p_realm, p_phase, true) $$;

CREATE OR REPLACE FUNCTION cf_district_reset(p_realm text) RETURNS void
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE g record;
BEGIN
  UPDATE district_sieges SET status = 'CANCELLED', ended_at = now() WHERE realm_id = p_realm AND status IN ('DECLARED', 'ACTIVE');
  FOR g IN SELECT lg.* FROM landmark_garrisons lg JOIN landmarks l ON l.id = lg.landmark_id
            WHERE l.realm_id = p_realm AND l.kind IN ('GATE', 'KEEP', 'FORTRESS') LOOP
    PERFORM cf_return_troops(g.player_id, g.troops_json);
    DELETE FROM landmark_garrisons WHERE id = g.id;
  END LOOP;
  UPDATE landmarks SET holder_alliance_id = NULL, holder_since = NULL WHERE realm_id = p_realm AND kind IN ('GATE', 'KEEP', 'FORTRESS');
  UPDATE border_gates SET holder_alliance_id = NULL, peace_until = NULL WHERE realm_id = p_realm;
  UPDATE district_capitals SET holder_alliance_id = NULL, peace_until = NULL WHERE realm_id = p_realm AND kind <> 'THRONE';
  UPDATE districts SET ruler_alliance_id = NULL, ruled_since = NULL, tax_pool = '{}'::jsonb, tax_total = 0 WHERE realm_id = p_realm;
  DELETE FROM district_officers WHERE realm_id = p_realm;
  UPDATE realm_war_state SET launched_at = NULL WHERE realm_id = p_realm;
  PERFORM cf_district_phase(p_realm, 'PREVIEW', false);
END $$;

CREATE OR REPLACE FUNCTION admin_district_war(p_realm text, p_action text, p_target text DEFAULT NULL, p_mail boolean DEFAULT false)
RETURNS text LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE me players := cf_admin_me(); a text := upper(coalesce(p_action, '')); n int := 0; s record; v_name text;
BEGIN
  IF NOT EXISTS (SELECT 1 FROM realm_war_state WHERE realm_id = p_realm) THEN RAISE EXCEPTION 'Unknown realm.'; END IF;
  SELECT name INTO v_name FROM realms WHERE id = p_realm;
  IF a = 'START' THEN
    UPDATE realm_war_state SET launched_at = now() WHERE realm_id = p_realm;
    PERFORM cf_district_phase(p_realm, 'SEALED', p_mail);
    RETURN format('%s: District Wars started, every gate sealed.', v_name);
  ELSIF a = 'BORDER_WARS' THEN
    UPDATE realm_war_state SET launched_at = now() - interval '7 days' WHERE realm_id = p_realm;
    PERFORM cf_district_phase(p_realm, 'BORDER_WARS', p_mail);
    RETURN format('%s: jumped to the Border Wars (day 8).', v_name);
  ELSIF a = 'CROWNLANDS' THEN
    UPDATE realm_war_state SET launched_at = now() - interval '21 days' WHERE realm_id = p_realm;
    PERFORM cf_district_phase(p_realm, 'CROWNLANDS', p_mail);
    RETURN format('%s: jumped to the Crownlands Conquest (day 22).', v_name);
  ELSIF a = 'OPEN_SIEGES' THEN
    UPDATE district_sieges SET window_start = now(), window_end = now() + interval '2 hours' WHERE realm_id = p_realm AND status = 'DECLARED';
    GET DIAGNOSTICS n = ROW_COUNT;
    PERFORM cf_district_tick();
    RETURN format('%s siege window(s) opened.', n);
  ELSIF a IN ('WIN_SIEGES', 'FAIL_SIEGES') THEN
    FOR s IN SELECT id FROM district_sieges WHERE realm_id = p_realm AND status IN ('DECLARED', 'ACTIVE') LOOP
      PERFORM cf_end_siege(s.id, a = 'WIN_SIEGES'); n := n + 1;
    END LOOP;
    RETURN format('%s siege(s) ended: %s.', n, CASE WHEN a = 'WIN_SIEGES' THEN 'attackers won' ELSE 'defenders held' END);
  ELSIF a = 'CLEAR_PEACE' THEN
    UPDATE border_gates SET peace_until = NULL WHERE realm_id = p_realm;
    UPDATE district_capitals SET peace_until = NULL WHERE realm_id = p_realm;
    RETURN 'Peace cleared: every gate and capital can be besieged again.';
  ELSIF a IN ('SEAL_GATE', 'OPEN_GATE') THEN
    UPDATE border_gates SET state = CASE WHEN a = 'SEAL_GATE' THEN 'SEALED' WHEN holder_alliance_id IS NULL THEN 'OPEN' ELSE 'HELD' END
     WHERE realm_id = p_realm AND (id = p_target OR code = p_target);
    GET DIAGNOSTICS n = ROW_COUNT;
    IF n = 0 THEN RAISE EXCEPTION 'No such gate.'; END IF;
    RETURN format('Gate %s.', CASE WHEN a = 'SEAL_GATE' THEN 'sealed' ELSE 'opened' END);
  ELSIF a = 'RESET' THEN
    PERFORM cf_district_reset(p_realm);
    RETURN format('%s: District Wars reset to before launch.', v_name);
  END IF;
  RAISE EXCEPTION 'Unknown action %.', p_action;
END $$;

CREATE OR REPLACE FUNCTION admin_district_war_info() RETURNS jsonb
LANGUAGE plpgsql STABLE SECURITY DEFINER SET search_path = public AS $$
DECLARE me players := cf_admin_me();
BEGIN
  RETURN (SELECT coalesce(jsonb_agg(jsonb_build_object(
      'id', r.id, 'name', r.name, 'status', r.status, 'phase', w.phase, 'launched_at', w.launched_at,
      'lords', (SELECT count(*) FROM players p WHERE p.home_realm_id = r.id AND NOT p.is_bot),
      'sieges', (SELECT coalesce(jsonb_agg(jsonb_build_object('name', s.structure_name, 'status', s.status,
                    'attacker', (SELECT tag FROM alliances WHERE id = s.attacker_alliance_id),
                    'window_start', s.window_start, 'window_end', s.window_end, 'held', s.att_hold_secs) ORDER BY s.window_start), '[]'::jsonb)
                   FROM district_sieges s WHERE s.realm_id = r.id AND s.status IN ('DECLARED', 'ACTIVE')),
      'rulers', (SELECT coalesce(jsonb_agg(jsonb_build_object('name', d.name, 'ruler', (SELECT tag FROM alliances WHERE id = d.ruler_alliance_id)) ORDER BY d.slot), '[]'::jsonb)
                   FROM districts d WHERE d.realm_id = r.id),
      'gates', (SELECT coalesce(jsonb_agg(jsonb_build_object('id', g.id, 'code', g.code, 'name', g.name, 'state', g.state,
                    'holder', (SELECT tag FROM alliances WHERE id = g.holder_alliance_id)) ORDER BY g.code), '[]'::jsonb)
                   FROM border_gates g WHERE g.realm_id = r.id)) ORDER BY r.id), '[]'::jsonb)
    FROM realms r JOIN realm_war_state w ON w.realm_id = r.id);
END $$;

REVOKE ALL ON FUNCTION cf_district_phase(text, text, boolean), cf_district_reset(text) FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION cf_district_phase(text, text) FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION admin_district_war(text, text, text, boolean), admin_district_war_info() FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION admin_district_war(text, text, text, boolean), admin_district_war_info() TO authenticated;
