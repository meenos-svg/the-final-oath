-- Part 147: private chats between two lords (opened from a letter in Mail). A direct chat is a chat room with a
--   direct_key (the two ids, smaller first): opening it again finds the same room, and no one else can be added.
--   Blocks are respected. my_chat_rooms names a direct chat after the other lord and flags it 'direct'.

ALTER TABLE chat_rooms ADD COLUMN IF NOT EXISTS direct_key text;
CREATE UNIQUE INDEX IF NOT EXISTS chat_rooms_direct_key ON chat_rooms (direct_key) WHERE direct_key IS NOT NULL;

CREATE OR REPLACE FUNCTION open_direct_chat(p_other uuid, p_subject text DEFAULT NULL) RETURNS uuid
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE me players := cf_me_for_update(); t players; k text; r uuid;
BEGIN
  SELECT * INTO t FROM players WHERE id = p_other;
  IF NOT FOUND OR t.is_bot THEN RAISE EXCEPTION 'That lord can''t chat.'; END IF;
  IF t.id = me.id THEN RAISE EXCEPTION 'You can''t open a chat with yourself.'; END IF;
  IF EXISTS (SELECT 1 FROM chat_blocks WHERE (player_id = t.id AND blocked_id = me.id) OR (player_id = me.id AND blocked_id = t.id)) THEN
    RAISE EXCEPTION 'You can''t chat with %.', t.username;
  END IF;
  k := least(me.id::text, t.id::text) || ':' || greatest(me.id::text, t.id::text);
  SELECT id INTO r FROM chat_rooms WHERE direct_key = k;
  IF r IS NULL THEN
    INSERT INTO chat_rooms (name, owner_id, direct_key) VALUES (left(me.username || ' & ' || t.username, 40), me.id, k) RETURNING id INTO r;
    PERFORM cf_room_note(r, me.username || ' opened a private chat' ||
      CASE WHEN coalesce(trim(p_subject), '') <> '' THEN ' about "' || left(trim(p_subject), 60) || '"' ELSE '' END || '.');
  END IF;
  -- both lords are (back) in it, even if one had left
  INSERT INTO chat_room_members (room_id, player_id) VALUES (r, me.id), (r, t.id) ON CONFLICT DO NOTHING;
  RETURN r;
END $$;
GRANT EXECUTE ON FUNCTION open_direct_chat(uuid, text) TO authenticated;

-- Nobody else can be added to a direct chat.
DO $$
DECLARE src text; old text := 'CONTINUE WHEN NOT FOUND OR t.id = me.id;';
BEGIN
  src := pg_get_functiondef('cf_room_add(uuid,players,text[])'::regprocedure);
  IF position('direct_key' IN src) = 0 THEN
    IF position(old IN src) = 0 THEN RAISE EXCEPTION 'part 147: cf_room_add line not found'; END IF;
    src := replace(src, old, old || ' CONTINUE WHEN EXISTS (SELECT 1 FROM chat_rooms WHERE id = p_room AND direct_key IS NOT NULL);');
    EXECUTE src;
  END IF;
END $$;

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
      'members', (SELECT jsonb_agg(jsonb_build_object('id', p.id, 'username', p.username, 'avatar', p.avatar) ORDER BY p.username)
                    FROM chat_room_members mm JOIN players p ON p.id = mm.player_id WHERE mm.room_id = r.id),
      'last_body', (SELECT sender_name || ': ' || body FROM chat_messages WHERE room_id = r.id ORDER BY created_at DESC LIMIT 1),
      'last_at',   (SELECT max(created_at) FROM chat_messages WHERE room_id = r.id),
      'unread',    (SELECT count(*) FROM chat_messages c WHERE c.room_id = r.id AND c.created_at > m.last_read_at
                      AND c.sender_id IS DISTINCT FROM auth.uid())) AS x
    FROM chat_room_members m JOIN chat_rooms r ON r.id = m.room_id
    WHERE m.player_id = auth.uid()) q
$$;
