-- 233: in-game bug reports, read in the Oath Command app.
--   Players: submit_bug_report(message, version, device, screen, shot) from Settings → Report a bug.
--     At most 5 a day each; the message is 5-2000 characters. An optional screenshot goes to the private
--     'bug-reports' bucket in the player's own folder (<uid>/<file>), max 3 MB, images only.
--   Admins: admin_bug_reports(status) lists them (newest first, 100 at most); admin_bug_update(id, status, reply)
--     sets NEW / OPEN / FIXED / WONTFIX and, with a reply, mails the player. Admins can read every screenshot.

CREATE TABLE IF NOT EXISTS bug_reports (
  id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  player_id uuid NOT NULL REFERENCES players(id) ON DELETE CASCADE,
  message text NOT NULL,
  app_version text, device text, screen text, shot_path text,
  status text NOT NULL DEFAULT 'NEW' CHECK (status IN ('NEW', 'OPEN', 'FIXED', 'WONTFIX')),
  reply text, replied_at timestamptz,
  created_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS bug_reports_status_idx ON bug_reports (status, created_at DESC);
CREATE INDEX IF NOT EXISTS bug_reports_player_idx ON bug_reports (player_id, created_at DESC);
ALTER TABLE bug_reports ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON bug_reports FROM anon, authenticated;

INSERT INTO storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
VALUES ('bug-reports', 'bug-reports', false, 3145728, ARRAY['image/jpeg', 'image/png', 'image/webp'])
ON CONFLICT (id) DO UPDATE SET public = false, file_size_limit = EXCLUDED.file_size_limit, allowed_mime_types = EXCLUDED.allowed_mime_types;

-- Whether the caller is an admin (only answers about yourself).
CREATE OR REPLACE FUNCTION cf_i_am_admin() RETURNS boolean
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public AS $$ SELECT cf_is_admin(auth.uid()) $$;
REVOKE ALL ON FUNCTION cf_i_am_admin() FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION cf_i_am_admin() TO authenticated;

DROP POLICY IF EXISTS "lords upload own bug shots" ON storage.objects;
CREATE POLICY "lords upload own bug shots" ON storage.objects FOR INSERT TO authenticated
  WITH CHECK (bucket_id = 'bug-reports' AND (storage.foldername(name))[1] = (SELECT auth.uid())::text);
DROP POLICY IF EXISTS "lords and admins read bug shots" ON storage.objects;
CREATE POLICY "lords and admins read bug shots" ON storage.objects FOR SELECT TO authenticated
  USING (bucket_id = 'bug-reports' AND ((storage.foldername(name))[1] = (SELECT auth.uid())::text OR (SELECT public.cf_i_am_admin())));

CREATE OR REPLACE FUNCTION submit_bug_report(p_message text, p_version text DEFAULT NULL, p_device text DEFAULT NULL,
  p_screen text DEFAULT NULL, p_shot text DEFAULT NULL) RETURNS bigint
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE uid uuid := auth.uid(); msg text := trim(coalesce(p_message, '')); shot text := nullif(trim(coalesce(p_shot, '')), ''); rid bigint;
BEGIN
  IF uid IS NULL OR NOT EXISTS (SELECT 1 FROM players WHERE id = uid) THEN RAISE EXCEPTION 'Not signed in'; END IF;
  IF length(msg) < 5 THEN RAISE EXCEPTION 'Tell us a little more about what happened.'; END IF;
  IF length(msg) > 2000 THEN RAISE EXCEPTION 'Please keep it under 2,000 characters.'; END IF;
  IF (SELECT count(*) FROM bug_reports WHERE player_id = uid AND created_at > now() - interval '1 day') >= 5 THEN
    RAISE EXCEPTION 'You''ve sent 5 reports today. Thank you! Try again tomorrow.'; END IF;
  IF shot IS NOT NULL AND (split_part(shot, '/', 1) <> uid::text OR shot LIKE '%..%') THEN RAISE EXCEPTION 'Bad screenshot path.'; END IF;
  INSERT INTO bug_reports (player_id, message, app_version, device, screen, shot_path)
  VALUES (uid, msg, left(p_version, 40), left(p_device, 120), left(p_screen, 60), shot) RETURNING id INTO rid;
  RETURN rid;
END $$;
REVOKE ALL ON FUNCTION submit_bug_report(text, text, text, text, text) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION submit_bug_report(text, text, text, text, text) TO authenticated;

CREATE OR REPLACE FUNCTION admin_bug_reports(p_status text DEFAULT NULL) RETURNS jsonb
LANGUAGE plpgsql VOLATILE SECURITY DEFINER SET search_path = public AS $$
DECLARE me players := cf_admin_me();
BEGIN
  RETURN jsonb_build_object(
    'counts', (SELECT coalesce(jsonb_object_agg(status, n), '{}'::jsonb) FROM (SELECT status, count(*) n FROM bug_reports GROUP BY status) c),
    'reports', coalesce((SELECT jsonb_agg(r ORDER BY r.created_at DESC) FROM (
      SELECT b.id, b.player_id, p.username AS name, b.message, b.app_version, b.device, b.screen, b.shot_path, b.status, b.reply,
             b.replied_at, b.created_at
        FROM bug_reports b LEFT JOIN players p ON p.id = b.player_id
       WHERE p_status IS NULL OR b.status = upper(p_status)
       ORDER BY b.created_at DESC LIMIT 100) r), '[]'::jsonb));
END $$;
REVOKE ALL ON FUNCTION admin_bug_reports(text) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION admin_bug_reports(text) TO authenticated;

CREATE OR REPLACE FUNCTION admin_bug_update(p_id bigint, p_status text, p_reply text DEFAULT NULL) RETURNS void
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE me players := cf_admin_me(); b bug_reports; st text := upper(trim(coalesce(p_status, ''))); rep text := nullif(trim(coalesce(p_reply, '')), '');
BEGIN
  SELECT * INTO b FROM bug_reports WHERE id = p_id FOR UPDATE;
  IF NOT FOUND THEN RAISE EXCEPTION 'No such report.'; END IF;
  IF st NOT IN ('NEW', 'OPEN', 'FIXED', 'WONTFIX') THEN RAISE EXCEPTION 'Unknown status.'; END IF;
  IF length(rep) > 1000 THEN RAISE EXCEPTION 'Keep the reply under 1,000 characters.'; END IF;
  UPDATE bug_reports SET status = st, reply = coalesce(rep, reply), replied_at = CASE WHEN rep IS NOT NULL THEN now() ELSE replied_at END WHERE id = b.id;
  IF rep IS NOT NULL THEN
    PERFORM cf_system_mail(b.player_id, 'About your bug report', rep || E'\n\nYou wrote: "' || left(b.message, 300) || '"');
  END IF;
  PERFORM cf_admin_log(me.id, 'BUG_' || st, b.player_id, jsonb_build_object('label', '#' || b.id || CASE WHEN rep IS NOT NULL THEN ' replied' ELSE '' END));
END $$;
REVOKE ALL ON FUNCTION admin_bug_update(bigint, text, text) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION admin_bug_update(bigint, text, text) TO authenticated;
