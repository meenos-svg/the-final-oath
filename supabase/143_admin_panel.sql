-- Part 143: admin castles, the Admin panel and the admin chat bubble.
--
--   admins: castles with admin powers, by account id (never by name, so a renamed or copied name gains nothing).
--   The owner's account is added live, not in this file.
--   Admin panel functions (all refuse anyone who is not in admins, and all are logged in admin_log):
--     admin_find_players  search lords by name or account id
--     admin_give          gems, resources, any loot item (speed-ups, materials, shards, gear...) or a decoration
--     admin_announce      a highlighted announcement in kingdom chat
--     admin_warn          a warning by mail
--     admin_mute          mute in kingdom and alliance chat for N hours (0 = unmute), told by mail
--   Decorate gets a fifth slot, BUBBLE (chat bubbles). ADMIN_CROWN is an admin-only bubble; new chat lines
--   remember the sender's bubble (chat_messages.sender_bubble). Muted lords can't post (checked on insert).
--
-- Run after part 142.

CREATE TABLE IF NOT EXISTS admins (
  player_id uuid PRIMARY KEY REFERENCES players(id) ON DELETE CASCADE,
  note      text,
  added_at  timestamptz NOT NULL DEFAULT now()
);
ALTER TABLE admins ENABLE ROW LEVEL SECURITY;   -- no policies: only the functions below read it

CREATE TABLE IF NOT EXISTS admin_log (
  id        bigserial PRIMARY KEY,
  admin_id  uuid REFERENCES players(id) ON DELETE SET NULL,
  action    text NOT NULL,
  target_id uuid REFERENCES players(id) ON DELETE SET NULL,
  detail    jsonb NOT NULL DEFAULT '{}'::jsonb,
  at        timestamptz NOT NULL DEFAULT now()
);
ALTER TABLE admin_log ENABLE ROW LEVEL SECURITY;

CREATE TABLE IF NOT EXISTS player_mutes (
  player_id uuid PRIMARY KEY REFERENCES players(id) ON DELETE CASCADE,
  until     timestamptz NOT NULL,
  reason    text,
  by_admin  uuid REFERENCES players(id) ON DELETE SET NULL,
  at        timestamptz NOT NULL DEFAULT now()
);
ALTER TABLE player_mutes ENABLE ROW LEVEL SECURITY;

CREATE OR REPLACE FUNCTION cf_is_admin(p_id uuid) RETURNS boolean
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public AS $$
  SELECT p_id IS NOT NULL AND EXISTS (SELECT 1 FROM admins WHERE player_id = p_id)
$$;

CREATE OR REPLACE FUNCTION cf_admin_me() RETURNS players
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE me players := cf_me_for_update();
BEGIN
  IF NOT cf_is_admin(me.id) THEN RAISE EXCEPTION 'Admins only.'; END IF;
  RETURN me;
END $$;

CREATE OR REPLACE FUNCTION cf_admin_log(p_admin uuid, p_action text, p_target uuid, p_detail jsonb) RETURNS void
LANGUAGE sql SECURITY DEFINER SET search_path = public AS $$
  INSERT INTO admin_log (admin_id, action, target_id, detail) VALUES (p_admin, p_action, p_target, coalesce(p_detail, '{}'::jsonb))
$$;

-- ===== Decorate: chat bubbles =====
ALTER TABLE decor_items DROP CONSTRAINT IF EXISTS decor_items_kind_check;
ALTER TABLE decor_items ADD CONSTRAINT decor_items_kind_check CHECK (kind IN ('FRAME','MARCH','CASTLE','WINGS','BUBBLE'));
ALTER TABLE decor_items ADD COLUMN IF NOT EXISTS admin_only boolean NOT NULL DEFAULT false;

INSERT INTO decor_items (key, kind, title, blurb, score, source, is_default, admin_only, sort) VALUES
  ('PLAIN_BUBBLE', 'BUBBLE', 'Parchment',   'The painted parchment bubble every lord writes in.', 0, 'Every lord', true, false, 40),
  ('ADMIN_CROWN',  'BUBBLE', 'Royal Herald', 'Gold and crimson, with the herald''s crown. Only admin castles can use it.', 0, 'Admin castles only', false, true, 41)
ON CONFLICT (key) DO UPDATE SET kind = EXCLUDED.kind, title = EXCLUDED.title, blurb = EXCLUDED.blurb, source = EXCLUDED.source,
  is_default = EXCLUDED.is_default, admin_only = EXCLUDED.admin_only, sort = EXCLUDED.sort;

-- Admin-only pieces count as owned for admins and never for anyone else.
CREATE OR REPLACE FUNCTION cf_decor_has(p_id uuid, p_key text) RETURNS boolean
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public AS $$
  SELECT EXISTS (SELECT 1 FROM decor_items WHERE key = p_key AND is_default)
      OR EXISTS (SELECT 1 FROM decor_items WHERE key = p_key AND admin_only AND cf_is_admin(p_id))
      OR EXISTS (SELECT 1 FROM player_decor d JOIN decor_items i ON i.key = d.item_key
                  WHERE d.player_id = p_id AND d.item_key = p_key AND NOT i.admin_only AND (d.permanent OR d.until > now()))
$$;

CREATE OR REPLACE FUNCTION cf_decor_sync(p_id uuid) RETURNS void
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE k text; p players;
BEGIN
  SELECT * INTO p FROM players WHERE id = p_id;
  IF NOT FOUND THEN RETURN; END IF;
  IF 'WYRMSCALE' = ANY (p.frames) AND NOT EXISTS (SELECT 1 FROM player_decor WHERE player_id = p_id AND item_key = 'WYRMSCALE' AND permanent) THEN
    PERFORM cf_decor_grant(p_id, 'WYRMSCALE');
  END IF;
  IF p.starter_skin AND NOT EXISTS (SELECT 1 FROM player_decor WHERE player_id = p_id AND item_key = 'RISE_CITADEL' AND permanent) THEN
    PERFORM cf_decor_grant(p_id, 'RISE_CITADEL');
  END IF;
  IF cf_decor_free_testing() AND NOT p.is_bot THEN
    FOR k IN SELECT key FROM decor_items i WHERE NOT is_default AND NOT admin_only
               AND NOT EXISTS (SELECT 1 FROM player_decor d WHERE d.player_id = p_id AND d.item_key = i.key AND d.permanent) LOOP
      PERFORM cf_decor_grant(p_id, k);
    END LOOP;
  END IF;
END $$;

CREATE OR REPLACE FUNCTION my_decor() RETURNS jsonb
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE me players := cf_me_for_update(); adm boolean;
BEGIN
  PERFORM cf_decor_sync(me.id);
  SELECT * INTO me FROM players WHERE id = me.id;
  adm := cf_is_admin(me.id);
  RETURN jsonb_build_object(
    'equipped', me.decor_equipped,
    'free_testing', cf_decor_free_testing(),
    'is_admin', adm,
    'score', coalesce((SELECT sum(i.score) FROM player_decor d JOIN decor_items i ON i.key = d.item_key
                        WHERE d.player_id = me.id AND d.permanent), 0),
    'items', coalesce((SELECT jsonb_agg(jsonb_build_object(
        'key', i.key, 'kind', i.kind, 'title', i.title, 'blurb', i.blurb,
        'own_stat', i.own_stat, 'own_pct', i.own_pct, 'use_stat', i.use_stat, 'use_pct', i.use_pct,
        'use2_stat', i.use2_stat, 'use2_pct', i.use2_pct, 'score', i.score, 'source', i.source, 'is_default', i.is_default,
        'admin_only', i.admin_only,
        'owned', cf_decor_has(me.id, i.key),
        'permanent', i.is_default OR (i.admin_only AND adm) OR coalesce(d.permanent, false),
        'until', CASE WHEN NOT coalesce(d.permanent, false) AND d.until > now() THEN d.until END,
        'shards', coalesce(d.shards, 0),
        'equipped', coalesce(me.decor_equipped ->> i.kind, (SELECT key FROM decor_items WHERE kind = i.kind AND is_default LIMIT 1)) = i.key)
        ORDER BY i.sort)
      FROM decor_items i LEFT JOIN player_decor d ON d.player_id = me.id AND d.item_key = i.key
      WHERE NOT i.admin_only OR adm), '[]'::jsonb),
    'bonus', (SELECT jsonb_object_agg(s, cf_decor_pct(me.id, s))
                FROM unnest(ARRAY['atk','def','hp','march','gather','heal','rally_cap']) s));
END $$;

CREATE OR REPLACE FUNCTION decor_equip(p_kind text, p_key text) RETURNS jsonb
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE me players := cf_me_for_update(); i decor_items;
BEGIN
  IF p_kind NOT IN ('FRAME','MARCH','CASTLE','WINGS','BUBBLE') THEN RAISE EXCEPTION 'Unknown decoration slot.'; END IF;
  PERFORM cf_decor_sync(me.id);
  IF p_key IS NULL THEN
    SELECT * INTO i FROM decor_items WHERE kind = p_kind AND is_default LIMIT 1;
  ELSE
    SELECT * INTO i FROM decor_items WHERE key = p_key;
    IF NOT FOUND OR i.kind <> p_kind THEN RAISE EXCEPTION 'That decoration does not fit there.'; END IF;
    IF NOT cf_decor_has(me.id, i.key) THEN RAISE EXCEPTION 'You do not own %. Get it first.', i.title; END IF;
  END IF;
  UPDATE players SET decor_equipped = CASE WHEN i.is_default THEN decor_equipped - p_kind
                                           ELSE decor_equipped || jsonb_build_object(p_kind, i.key) END,
         frame = CASE WHEN p_kind = 'FRAME' THEN CASE WHEN i.is_default THEN NULL ELSE i.key END ELSE frame END
   WHERE id = me.id;
  RETURN my_decor();
END $$;

-- ===== chat: bubbles, announcements, mutes =====
ALTER TABLE chat_messages ADD COLUMN IF NOT EXISTS sender_bubble text;
ALTER TABLE chat_messages DROP CONSTRAINT IF EXISTS chat_messages_kind_check;
ALTER TABLE chat_messages ADD CONSTRAINT chat_messages_kind_check CHECK (kind IN ('CHAT','SYSTEM','ANNOUNCE'));

CREATE OR REPLACE FUNCTION cf_chat_sender_frame() RETURNS trigger
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE p players; m player_mutes;
BEGIN
  IF NEW.sender_id IS NOT NULL THEN
    SELECT * INTO m FROM player_mutes WHERE player_id = NEW.sender_id AND until > now();
    IF FOUND AND NEW.kind = 'CHAT' THEN
      RAISE EXCEPTION 'You are muted in chat until % UTC%.', to_char(m.until AT TIME ZONE 'utc', 'Mon DD HH24:MI'),
        CASE WHEN coalesce(m.reason, '') <> '' THEN ' (' || m.reason || ')' ELSE '' END;
    END IF;
    SELECT * INTO p FROM players WHERE id = NEW.sender_id;
    IF NEW.sender_frame IS NULL THEN NEW.sender_frame := p.frame; END IF;
    IF NEW.sender_bubble IS NULL AND p.decor_equipped ? 'BUBBLE' AND cf_decor_has(p.id, p.decor_equipped ->> 'BUBBLE') THEN
      NEW.sender_bubble := p.decor_equipped ->> 'BUBBLE';
    END IF;
  END IF;
  RETURN NEW;
END $$;

CREATE OR REPLACE FUNCTION cf_alliance_chat_mute() RETURNS trigger
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE m player_mutes;
BEGIN
  IF NEW.sender_id IS NOT NULL AND coalesce(NEW.message_type, 'CHAT') = 'CHAT' THEN
    SELECT * INTO m FROM player_mutes WHERE player_id = NEW.sender_id AND until > now();
    IF FOUND THEN
      RAISE EXCEPTION 'You are muted in chat until % UTC.', to_char(m.until AT TIME ZONE 'utc', 'Mon DD HH24:MI');
    END IF;
  END IF;
  RETURN NEW;
END $$;
DROP TRIGGER IF EXISTS trg_alliance_chat_mute ON alliance_messages;
CREATE TRIGGER trg_alliance_chat_mute BEFORE INSERT ON alliance_messages FOR EACH ROW EXECUTE FUNCTION cf_alliance_chat_mute();

-- ===== the Admin panel =====
CREATE OR REPLACE FUNCTION my_admin() RETURNS jsonb
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE me players := cf_me_for_update();
BEGIN
  IF NOT cf_is_admin(me.id) THEN RETURN jsonb_build_object('is_admin', false); END IF;
  RETURN jsonb_build_object(
    'is_admin', true,
    'log', coalesce((SELECT jsonb_agg(x ORDER BY x.at DESC) FROM (
        SELECT l.action, l.detail, l.at, a.username AS admin, t.username AS target
          FROM admin_log l LEFT JOIN players a ON a.id = l.admin_id LEFT JOIN players t ON t.id = l.target_id
         ORDER BY l.at DESC LIMIT 40) x), '[]'::jsonb),
    'mutes', coalesce((SELECT jsonb_agg(jsonb_build_object('id', m.player_id, 'name', p.username, 'until', m.until, 'reason', m.reason))
        FROM player_mutes m JOIN players p ON p.id = m.player_id WHERE m.until > now()), '[]'::jsonb));
END $$;

CREATE OR REPLACE FUNCTION admin_find_players(p_query text) RETURNS jsonb
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE me players := cf_admin_me(); q text := trim(coalesce(p_query, ''));
BEGIN
  IF length(q) < 2 THEN RETURN '[]'::jsonb; END IF;
  RETURN coalesce((SELECT jsonb_agg(jsonb_build_object(
      'id', p.id, 'name', p.username, 'realm', p.home_realm_id, 'tag', a.tag, 'power', p.power, 'keep', p.keep_level,
      'bot', p.is_bot, 'muted_until', (SELECT until FROM player_mutes WHERE player_id = p.id AND until > now()),
      'admin', cf_is_admin(p.id)) ORDER BY p.power DESC)
    FROM players p LEFT JOIN alliances a ON a.id = p.alliance_id
    WHERE p.id::text = q OR p.username ILIKE '%' || replace(replace(q, '%', ''), '_', '\_') || '%'
    LIMIT 20), '[]'::jsonb);
END $$;

-- p_what: GEMS, FOOD, TIMBER, STONE, GOLD (p_qty), ITEM (p_key a loot item such as SPEEDUP_60, MAT_4, SHARD_3, GEAR_5,
-- FAM_ANY, MEDALS, TOMES, SIGIL; p_qty), DECOR (p_key a decoration; p_qty days, 0 = permanent).
CREATE OR REPLACE FUNCTION admin_give(p_player uuid, p_what text, p_qty bigint, p_key text DEFAULT NULL, p_note text DEFAULT NULL)
RETURNS text LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE me players := cf_admin_me(); t players; v_label text; v_note text := left(trim(coalesce(p_note, '')), 200);
BEGIN
  SELECT * INTO t FROM players WHERE id = p_player FOR UPDATE;
  IF NOT FOUND THEN RAISE EXCEPTION 'No such lord.'; END IF;
  IF p_what IN ('GEMS','FOOD','TIMBER','STONE','GOLD','ITEM') AND (p_qty IS NULL OR p_qty < 1) THEN RAISE EXCEPTION 'Give at least 1.'; END IF;
  CASE p_what
    WHEN 'GEMS' THEN
      IF p_qty > 100000 THEN RAISE EXCEPTION 'At most 100,000 gems at a time.'; END IF;
      UPDATE players SET gems = gems + p_qty WHERE id = t.id; v_label := to_char(p_qty, 'FM999,999,999') || ' Gems';
    WHEN 'FOOD', 'TIMBER', 'STONE', 'GOLD' THEN
      IF p_qty > 100000000 THEN RAISE EXCEPTION 'At most 100M at a time.'; END IF;
      EXECUTE format('UPDATE players SET %I = %I + $1 WHERE id = $2', lower(p_what), lower(p_what)) USING p_qty, t.id;
      v_label := to_char(p_qty, 'FM999,999,999') || ' ' || CASE p_what WHEN 'TIMBER' THEN 'Wood' ELSE initcap(p_what) END;
    WHEN 'ITEM' THEN
      IF p_key IS NULL OR p_key !~ '^[A-Z_0-9]{2,24}$' THEN RAISE EXCEPTION 'Pick an item.'; END IF;
      IF p_qty > 10000 THEN RAISE EXCEPTION 'At most 10,000 items at a time.'; END IF;
      PERFORM cf_loot_grant(t.id, p_key, p_qty::int, NULL, '{"res":{},"speedups":{},"materials":{},"hero":{"shards":{}}}'::jsonb);
      v_label := to_char(p_qty, 'FM999,999') || ' × ' || cf_loot_label(p_key);
    WHEN 'DECOR' THEN
      IF NOT EXISTS (SELECT 1 FROM decor_items WHERE key = p_key AND NOT is_default AND NOT admin_only) THEN
        RAISE EXCEPTION 'Pick a decoration (admin-only pieces cannot be given).';
      END IF;
      PERFORM cf_decor_grant(t.id, p_key, CASE WHEN coalesce(p_qty, 0) > 0 THEN p_qty::int END);
      v_label := (SELECT title FROM decor_items WHERE key = p_key) || CASE WHEN coalesce(p_qty, 0) > 0 THEN ' (' || p_qty || ' days)' ELSE ' (permanent)' END;
    ELSE RAISE EXCEPTION 'Unknown gift.';
  END CASE;
  PERFORM cf_system_mail(t.id, 'A gift from the realm''s stewards',
    'You received ' || v_label || '.' || CASE WHEN v_note <> '' THEN E'\n\n' || v_note ELSE '' END);
  PERFORM cf_admin_log(me.id, 'GIVE', t.id, jsonb_build_object('what', p_what, 'key', p_key, 'qty', p_qty, 'label', v_label, 'note', v_note));
  RETURN v_label || ' sent to ' || t.username || '.';
END $$;

CREATE OR REPLACE FUNCTION admin_announce(p_body text) RETURNS void
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE me players := cf_admin_me(); b text := left(trim(coalesce(p_body, '')), 300);
BEGIN
  IF b = '' THEN RAISE EXCEPTION 'Write the announcement first.'; END IF;
  INSERT INTO chat_messages (channel, sender_id, sender_name, sender_avatar, sender_vip, kind, body)
  VALUES ('WORLD', me.id, me.username, me.avatar, cf_vip_level(me.vip_points), 'ANNOUNCE', b);
  PERFORM cf_admin_log(me.id, 'ANNOUNCE', NULL, jsonb_build_object('body', b));
END $$;

CREATE OR REPLACE FUNCTION admin_warn(p_player uuid, p_reason text) RETURNS void
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE me players := cf_admin_me(); r text := left(trim(coalesce(p_reason, '')), 300);
BEGIN
  IF r = '' THEN RAISE EXCEPTION 'Say what the warning is for.'; END IF;
  IF NOT EXISTS (SELECT 1 FROM players WHERE id = p_player) THEN RAISE EXCEPTION 'No such lord.'; END IF;
  PERFORM cf_system_mail(p_player, 'A warning from the realm''s stewards', r || E'\n\nPlease keep the realm friendly. Repeated trouble can lead to a chat mute.');
  PERFORM cf_admin_log(me.id, 'WARN', p_player, jsonb_build_object('reason', r));
END $$;

CREATE OR REPLACE FUNCTION admin_mute(p_player uuid, p_hours int, p_reason text) RETURNS void
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE me players := cf_admin_me(); r text := left(trim(coalesce(p_reason, '')), 200);
BEGIN
  IF NOT EXISTS (SELECT 1 FROM players WHERE id = p_player) THEN RAISE EXCEPTION 'No such lord.'; END IF;
  IF cf_is_admin(p_player) THEN RAISE EXCEPTION 'Admins cannot be muted.'; END IF;
  IF coalesce(p_hours, 0) <= 0 THEN
    DELETE FROM player_mutes WHERE player_id = p_player;
    PERFORM cf_system_mail(p_player, 'You can chat again', 'Your chat mute has been lifted.');
    PERFORM cf_admin_log(me.id, 'UNMUTE', p_player, '{}'::jsonb);
    RETURN;
  END IF;
  IF p_hours > 24 * 30 THEN RAISE EXCEPTION 'At most 30 days.'; END IF;
  INSERT INTO player_mutes (player_id, until, reason, by_admin) VALUES (p_player, now() + make_interval(hours => p_hours), r, me.id)
  ON CONFLICT (player_id) DO UPDATE SET until = EXCLUDED.until, reason = EXCLUDED.reason, by_admin = EXCLUDED.by_admin, at = now();
  PERFORM cf_system_mail(p_player, 'You have been muted in chat',
    format('You can''t post in kingdom or alliance chat for %s hours.%s', p_hours, CASE WHEN r <> '' THEN ' Reason: ' || r ELSE '' END));
  PERFORM cf_admin_log(me.id, 'MUTE', p_player, jsonb_build_object('hours', p_hours, 'reason', r));
END $$;

REVOKE ALL ON FUNCTION cf_is_admin(uuid), cf_admin_me(), cf_admin_log(uuid, text, uuid, jsonb) FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION my_admin(), admin_find_players(text), admin_give(uuid, text, bigint, text, text),
  admin_announce(text), admin_warn(uuid, text), admin_mute(uuid, int, text) TO authenticated;
