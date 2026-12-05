-- Part 148: chat shows each lord's current portrait (their chosen photo, portrait or crest). The app asks for the
--   portraits of the lords on screen in one call and keeps them for a few minutes.

CREATE OR REPLACE FUNCTION chat_avatars(p_ids uuid[]) RETURNS jsonb
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public AS $$
  SELECT coalesce(jsonb_object_agg(p.id, jsonb_build_object('avatar', coalesce(p.avatar, 'crest:1'), 'avatar_url', p.avatar_url)), '{}'::jsonb)
    FROM players p
   WHERE p.id = ANY (p_ids[1:200])
$$;
REVOKE ALL ON FUNCTION chat_avatars(uuid[]) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION chat_avatars(uuid[]) TO authenticated;
