-- Part 151: private chats as Mail threads.
--   * open_direct_chat_by_name: start a private chat from Mail's "New private chat" by a lord's name.
--   * A line in a private chat brings both lords back into it (one who hid the chat sees the new message), and is
--     refused if either lord has blocked the other.
--   * my_chat_rooms also returns each member's Decorate frame, for the thread rows in Mail.

CREATE OR REPLACE FUNCTION open_direct_chat_by_name(p_name text) RETURNS uuid
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE t uuid;
BEGIN
  SELECT id INTO t FROM players WHERE lower(username) = lower(trim(p_name)) AND NOT is_bot LIMIT 1;
  IF t IS NULL THEN RAISE EXCEPTION 'No lord named "%".', trim(p_name); END IF;
  RETURN open_direct_chat(t, NULL);
END $$;
REVOKE ALL ON FUNCTION open_direct_chat_by_name(text) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION open_direct_chat_by_name(text) TO authenticated;
REVOKE ALL ON FUNCTION open_direct_chat(uuid, text) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION open_direct_chat(uuid, text) TO authenticated;

CREATE OR REPLACE FUNCTION cf_direct_chat_line() RETURNS trigger
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE k text; a uuid; b uuid;
BEGIN
  IF NEW.channel <> 'ROOM' OR NEW.room_id IS NULL OR NEW.sender_id IS NULL THEN RETURN NEW; END IF;
  SELECT direct_key INTO k FROM chat_rooms WHERE id = NEW.room_id;
  IF k IS NULL THEN RETURN NEW; END IF;
  a := split_part(k, ':', 1)::uuid; b := split_part(k, ':', 2)::uuid;
  IF EXISTS (SELECT 1 FROM chat_blocks WHERE (player_id = a AND blocked_id = b) OR (player_id = b AND blocked_id = a)) THEN
    RAISE EXCEPTION 'You can''t message this lord.';
  END IF;
  -- a lord brought back sees this line as unread
  INSERT INTO chat_room_members (room_id, player_id, last_read_at)
  VALUES (NEW.room_id, a, now() - interval '1 second'), (NEW.room_id, b, now() - interval '1 second') ON CONFLICT DO NOTHING;
  RETURN NEW;
END $$;
REVOKE ALL ON FUNCTION cf_direct_chat_line() FROM PUBLIC, anon;
DROP TRIGGER IF EXISTS cf_direct_chat_line ON chat_messages;
CREATE TRIGGER cf_direct_chat_line BEFORE INSERT ON chat_messages FOR EACH ROW EXECUTE FUNCTION cf_direct_chat_line();

CREATE OR REPLACE FUNCTION my_chat_rooms() RETURNS jsonb
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public AS $$
  SELECT coalesce(jsonb_agg(x ORDER BY x->>'last_at' DESC NULLS LAST), '[]'::jsonb) FROM (
    SELECT jsonb_build_object(
      'id', r.id,
      'name', CASE WHEN r.direct_key IS NOT NULL
                   THEN coalesce((SELECT p.username FROM chat_room_members mm JOIN players p ON p.id = mm.player_id
                                   WHERE mm.room_id = r.id AND mm.player_id <> auth.uid() LIMIT 1), r.name)
                   ELSE r.name END,
      'owner_id', r.owner_id,
      'direct', r.direct_key IS NOT NULL,
      'members', (SELECT jsonb_agg(jsonb_build_object('id', p.id, 'username', p.username, 'avatar', p.avatar, 'frame', p.frame,
                                                      'tag', (SELECT a.tag FROM alliances a WHERE a.id = p.alliance_id)) ORDER BY p.username)
                    FROM chat_room_members mm JOIN players p ON p.id = mm.player_id WHERE mm.room_id = r.id),
      'last_body', (SELECT sender_name || ': ' || body FROM chat_messages WHERE room_id = r.id ORDER BY created_at DESC LIMIT 1),
      'last_at',   (SELECT max(created_at) FROM chat_messages WHERE room_id = r.id),
      'unread',    (SELECT count(*) FROM chat_messages c WHERE c.room_id = r.id AND c.created_at > m.last_read_at
                      AND c.sender_id IS DISTINCT FROM auth.uid())) AS x
    FROM chat_room_members m JOIN chat_rooms r ON r.id = m.room_id
    WHERE m.player_id = auth.uid()) q
$$;
REVOKE ALL ON FUNCTION my_chat_rooms() FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION my_chat_rooms() TO authenticated;
