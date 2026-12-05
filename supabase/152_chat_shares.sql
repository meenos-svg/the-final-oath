-- Part 152: war-game chat shares and slow mode.
--   * chat_messages / alliance_messages get a `payload` (a card): a shared battle report, scout report or map spot.
--     share_to_chat builds the card on the server from the real report (so nobody can forge one), checks the sharer
--     may see that report, and posts it to World, Kingdom, Alliance or a chat room. One share per 10 seconds.
--   * shared_report lets anyone who can see a shared card open that report, read-only.
--   * Slow mode: World chat 3 s between lines, alliance chat 1 s; the same line twice within a minute is refused.

ALTER TABLE chat_messages ADD COLUMN IF NOT EXISTS payload jsonb;
ALTER TABLE alliance_messages ADD COLUMN IF NOT EXISTS payload jsonb;

-- The card for a report the caller may see, or an error.
CREATE OR REPLACE FUNCTION cf_share_card(me players, p_kind text, p_ref text, p_x int, p_y int, p_label text) RETURNS jsonb
LANGUAGE plpgsql STABLE SECURITY DEFINER SET search_path = public AS $$
DECLARE b battle_logs; s scout_reports; xy jsonb; x int; y int;
BEGIN
  IF p_kind = 'REPORT' THEN
    SELECT * INTO b FROM battle_logs WHERE id::text = p_ref;
    IF NOT FOUND OR NOT (b.attacker_id = me.id OR b.defender_id = me.id
        OR (me.alliance_id IS NOT NULL AND me.alliance_id IN (b.attacker_alliance_id, b.defender_alliance_id))) THEN
      RAISE EXCEPTION 'You can only share your own (or your alliance''s) reports.';
    END IF;
    xy := coalesce(b.details -> 'def_tile', b.details -> 'def_xy');
    x := (xy ->> 0)::int; y := (xy ->> 1)::int;
    RETURN jsonb_build_object('kind', 'REPORT', 'ref', b.id, 'type', b.battle_type, 'win', b.victory,
      'att', b.attacker_name, 'att_tag', (SELECT tag FROM alliances WHERE id = b.attacker_alliance_id),
      'def', b.defender_name, 'def_tag', (SELECT tag FROM alliances WHERE id = b.defender_alliance_id),
      'att_lost', b.attacker_losses, 'def_lost', b.defender_losses,
      'loot', b.loot_food + b.loot_timber + b.loot_stone + b.loot_gold, 'at', b.created_at)
      || CASE WHEN x BETWEEN 0 AND 299 AND y BETWEEN 0 AND 299 THEN jsonb_build_object('x', x, 'y', y) ELSE '{}'::jsonb END;
  ELSIF p_kind = 'SCOUT' THEN
    SELECT * INTO s FROM scout_reports WHERE id::text = p_ref;
    IF NOT FOUND OR NOT (s.scout_id = me.id OR s.target_id = me.id) THEN RAISE EXCEPTION 'You can only share your own scout reports.'; END IF;
    x := (s.report ->> 'x')::int; y := (s.report ->> 'y')::int;
    RETURN jsonb_build_object('kind', 'SCOUT', 'ref', s.id, 'scout', s.scout_name, 'target', s.target_name,
      'target_tag', s.report ->> 'tag', 'power', (s.report ->> 'power')::bigint, 'keep', (s.report ->> 'keep')::int,
      'intel', s.intel_level, 'at', s.created_at)
      || CASE WHEN x BETWEEN 0 AND 299 AND y BETWEEN 0 AND 299 THEN jsonb_build_object('x', x, 'y', y) ELSE '{}'::jsonb END;
  ELSIF p_kind = 'COORD' THEN
    IF p_x IS NULL OR p_y IS NULL OR p_x NOT BETWEEN 0 AND 299 OR p_y NOT BETWEEN 0 AND 299 THEN RAISE EXCEPTION 'That spot is off the map.'; END IF;
    RETURN jsonb_build_object('kind', 'COORD', 'x', p_x, 'y', p_y, 'label', left(trim(coalesce(p_label, '')), 60));
  END IF;
  RAISE EXCEPTION 'Unknown share.';
END $$;
REVOKE ALL ON FUNCTION cf_share_card(players, text, text, int, int, text) FROM PUBLIC, anon, authenticated;

CREATE OR REPLACE FUNCTION share_to_chat(p_target text, p_kind text, p_ref text DEFAULT NULL, p_x int DEFAULT NULL, p_y int DEFAULT NULL,
                                         p_label text DEFAULT NULL, p_note text DEFAULT NULL, p_room uuid DEFAULT NULL) RETURNS text
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE me players := cf_me_for_update(); card jsonb; note text := left(trim(coalesce(p_note, '')), 120); body text; tag text;
BEGIN
  IF p_target NOT IN ('WORLD', 'REALM', 'ALLIANCE', 'ROOM') THEN RAISE EXCEPTION 'Pick a chat to share to.'; END IF;
  IF EXISTS (SELECT 1 FROM chat_messages WHERE sender_id = me.id AND payload IS NOT NULL AND created_at > now() - interval '10 seconds')
     OR EXISTS (SELECT 1 FROM alliance_messages WHERE sender_id = me.id AND payload IS NOT NULL AND created_at > now() - interval '10 seconds') THEN
    RAISE EXCEPTION 'Wait a few seconds between shares.';
  END IF;
  card := cf_share_card(me, p_kind, p_ref, p_x, p_y, p_label);
  -- what older apps and the HUD ticker show
  body := CASE card ->> 'kind'
    WHEN 'REPORT' THEN '⚔ Battle report: ' || coalesce(card ->> 'att', '?') || ' vs ' || coalesce(card ->> 'def', '?')
    WHEN 'SCOUT' THEN '🔭 Scout report: ' || coalesce(card ->> 'target', '?')
    ELSE '📍 ' || coalesce(nullif(card ->> 'label', ''), 'A spot') END
    || CASE WHEN card ? 'x' THEN ' X:' || (card ->> 'x') || ' Y:' || (card ->> 'y') ELSE '' END;
  IF note <> '' THEN body := note || ' — ' || body; END IF;
  body := left(body, 300);
  IF p_target = 'ALLIANCE' THEN
    IF me.alliance_id IS NULL THEN RAISE EXCEPTION 'You are not in an alliance.'; END IF;
    INSERT INTO alliance_messages (alliance_id, sender_id, sender_name, sender_role, body, message_type, payload)
    VALUES (me.alliance_id, me.id, me.username, me.alliance_role, body, 'CHAT', card || jsonb_build_object('note', note));
    RETURN 'Shared to Alliance chat.';
  END IF;
  IF p_target = 'ROOM' AND NOT cf_in_room(p_room) THEN RAISE EXCEPTION 'You are not in that chat room.'; END IF;
  SELECT a.tag INTO tag FROM alliances a WHERE a.id = me.alliance_id;
  INSERT INTO chat_messages (channel, realm_id, room_id, sender_id, sender_name, sender_tag, sender_avatar, sender_vip, body, payload)
  VALUES (p_target, CASE WHEN p_target = 'REALM' THEN me.home_realm_id END, CASE WHEN p_target = 'ROOM' THEN p_room END,
          me.id, me.username, tag, me.avatar, cf_vip_level(me.vip_points), body, card || jsonb_build_object('note', note));
  RETURN CASE p_target WHEN 'WORLD' THEN 'Shared to World chat.' WHEN 'REALM' THEN 'Shared to Kingdom chat.' ELSE 'Shared to the chat.' END;
END $$;
REVOKE ALL ON FUNCTION share_to_chat(text, text, text, int, int, text, text, uuid) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION share_to_chat(text, text, text, int, int, text, text, uuid) TO authenticated;

-- Open a shared report (read-only): allowed if you can see it anyway, or can see a chat line that shares it.
CREATE OR REPLACE FUNCTION shared_report(p_kind text, p_ref text) RETURNS jsonb
LANGUAGE plpgsql STABLE SECURITY DEFINER SET search_path = public AS $$
DECLARE me players; ok boolean; v_out jsonb;
BEGIN
  SELECT * INTO me FROM players WHERE id = auth.uid();
  IF NOT FOUND THEN RAISE EXCEPTION 'Sign in first.'; END IF;
  ok := EXISTS (SELECT 1 FROM chat_messages c WHERE c.payload ->> 'ref' = p_ref AND c.payload ->> 'kind' = p_kind
                  AND (c.channel = 'WORLD' OR (c.channel = 'REALM' AND c.realm_id = me.home_realm_id)
                       OR (c.channel = 'ROOM' AND EXISTS (SELECT 1 FROM chat_room_members m WHERE m.room_id = c.room_id AND m.player_id = me.id))))
     OR EXISTS (SELECT 1 FROM alliance_messages a WHERE a.payload ->> 'ref' = p_ref AND a.payload ->> 'kind' = p_kind AND a.alliance_id = me.alliance_id);
  IF p_kind = 'REPORT' THEN
    SELECT to_jsonb(b) || jsonb_build_object(
             'att', CASE WHEN b.attacker_alliance_id IS NULL THEN NULL ELSE jsonb_build_object('tag', (SELECT tag FROM alliances WHERE id = b.attacker_alliance_id)) END,
             'def', CASE WHEN b.defender_alliance_id IS NULL THEN NULL ELSE jsonb_build_object('tag', (SELECT tag FROM alliances WHERE id = b.defender_alliance_id)) END)
      INTO v_out FROM battle_logs b
     WHERE b.id::text = p_ref AND (ok OR b.attacker_id = me.id OR b.defender_id = me.id
       OR (me.alliance_id IS NOT NULL AND me.alliance_id IN (b.attacker_alliance_id, b.defender_alliance_id)));
  ELSIF p_kind = 'SCOUT' THEN
    SELECT to_jsonb(s) INTO v_out FROM scout_reports s WHERE s.id::text = p_ref AND (ok OR s.scout_id = me.id OR s.target_id = me.id);
  END IF;
  IF v_out IS NULL THEN RAISE EXCEPTION 'That report isn''t shared with you.'; END IF;
  RETURN v_out;
END $$;
REVOKE ALL ON FUNCTION shared_report(text, text) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION shared_report(text, text) TO authenticated;

-- Slow mode in World / Kingdom / rooms: 3 s between World lines; no repeating the same line within a minute.
DO $$
DECLARE src text; old text := 'IF b = '''' THEN RAISE EXCEPTION ''Write something first.''; END IF;';
BEGIN
  src := pg_get_functiondef('send_chat(text,text,uuid)'::regprocedure);
  IF position('part 152' IN src) = 0 THEN
    IF position(old IN src) = 0 THEN RAISE EXCEPTION 'part 152: send_chat line not found'; END IF;
    src := replace(src, old, old || ' -- part 152: slow mode
      IF p_channel = ''WORLD'' AND EXISTS (SELECT 1 FROM chat_messages WHERE sender_id = me.id AND channel = ''WORLD'' AND created_at > now() - interval ''3 seconds'') THEN
        RAISE EXCEPTION ''World chat is in slow mode: wait a moment.''; END IF;
      IF EXISTS (SELECT 1 FROM chat_messages WHERE sender_id = me.id AND channel = p_channel AND body = b AND created_at > now() - interval ''1 minute''
                  AND (p_channel <> ''ROOM'' OR room_id = p_room)) THEN
        RAISE EXCEPTION ''You just said that.''; END IF;');
    EXECUTE src;
  END IF;
END $$;

-- Alliance chat: 1 s between lines, no repeats within a minute.
DO $$
DECLARE src text; old text := 'IF char_length(v_body) NOT BETWEEN 1 AND 300 THEN RAISE EXCEPTION ''Message must be 1-300 characters.''; END IF;';
BEGIN
  src := pg_get_functiondef('send_alliance_message(text,text)'::regprocedure);
  IF position('part 152' IN src) = 0 THEN
    IF position(old IN src) = 0 THEN RAISE EXCEPTION 'part 152: send_alliance_message line not found'; END IF;
    src := replace(src, old, old || ' -- part 152: slow mode
      IF EXISTS (SELECT 1 FROM alliance_messages WHERE sender_id = p.id AND created_at > now() - interval ''1 second'') THEN
        RAISE EXCEPTION ''Slow down a moment.''; END IF;
      IF EXISTS (SELECT 1 FROM alliance_messages WHERE sender_id = p.id AND body = v_body AND created_at > now() - interval ''1 minute'') THEN
        RAISE EXCEPTION ''You just said that.''; END IF;');
    EXECUTE src;
  END IF;
END $$;
