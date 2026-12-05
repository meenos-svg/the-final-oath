-- Part 142: Decorate (castle cosmetics, phase 1).
--
--   Four slots: FRAME (avatar frame), MARCH (march look), CASTLE (castle skin), WINGS.
--   decor_items is the catalog (15 pieces to start, tunable live). Each piece has an own bonus (counts for every
--   piece owned permanently, capped at +5% per stat) and a use bonus (only the piece in use in its slot).
--   Bonuses ride on cf_title_pct, so they reach every stat that titles and VIP already reach:
--   atk, def, hp, march, gather, heal, rally_cap.
--   player_decor holds what each lord owns (permanent, or timed until a date) and the shards toward a piece.
--   players.decor_equipped holds the piece in use per slot; the frame in use is also written to players.frame
--   so chat, mail and profiles can draw it. Chat lines now remember the sender's frame (chat_messages.sender_frame).
--   For testing, every lord is given every piece for free (cf_decor_free_testing); turn it off when the
--   Decorations Store opens (phase 3).
--
-- Run after part 141.

CREATE TABLE IF NOT EXISTS decor_items (
  key       text PRIMARY KEY,
  kind      text NOT NULL CHECK (kind IN ('FRAME','MARCH','CASTLE','WINGS')),
  title     text NOT NULL,
  blurb     text NOT NULL DEFAULT '',
  own_stat  text, own_pct int NOT NULL DEFAULT 0,
  use_stat  text, use_pct int NOT NULL DEFAULT 0,
  use2_stat text, use2_pct int NOT NULL DEFAULT 0,
  score     int NOT NULL DEFAULT 0,
  source    text NOT NULL DEFAULT '',
  is_default boolean NOT NULL DEFAULT false,
  sort      int NOT NULL DEFAULT 0
);
ALTER TABLE decor_items ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS decor_items_read ON decor_items;
CREATE POLICY decor_items_read ON decor_items FOR SELECT USING (true);

CREATE TABLE IF NOT EXISTS player_decor (
  player_id uuid NOT NULL REFERENCES players(id) ON DELETE CASCADE,
  item_key  text NOT NULL REFERENCES decor_items(key) ON DELETE CASCADE,
  permanent boolean NOT NULL DEFAULT false,
  until     timestamptz,
  shards    int NOT NULL DEFAULT 0,
  got_at    timestamptz NOT NULL DEFAULT now(),
  PRIMARY KEY (player_id, item_key)
);
ALTER TABLE player_decor ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS player_decor_own ON player_decor;
CREATE POLICY player_decor_own ON player_decor FOR SELECT USING (player_id = auth.uid());

ALTER TABLE players ADD COLUMN IF NOT EXISTS decor_equipped jsonb NOT NULL DEFAULT '{}'::jsonb;
GRANT SELECT (decor_equipped) ON players TO authenticated;     -- other lords see your castle skin, wings and march look
ALTER TABLE chat_messages ADD COLUMN IF NOT EXISTS sender_frame text;

INSERT INTO decor_items (key, kind, title, blurb, own_stat, own_pct, use_stat, use_pct, use2_stat, use2_pct, score, source, is_default, sort) VALUES
  ('IRON_OATH',        'FRAME',  'Iron Oath',          'The plain gold ring every lord starts with.',            NULL, 0, NULL, 0, NULL, 0, 0, 'Every lord', true, 0),
  ('WYRMSCALE',        'FRAME',  'Wyrmscale',          'Emerald and violet scales from the Ancient Wyrm.',       'hp', 1, 'hp', 2, NULL, 0, 600, 'Slay the Ancient Wyrm', false, 1),
  ('MOONLIT_SILVER',   'FRAME',  'Moonlit Silver',     'Crescent moons and cold blue gems.',                     'march', 1, 'march', 3, NULL, 0, 400, 'Decorations Store', false, 2),
  ('PEARL_CROWN',      'FRAME',  'Pearl Crown',        'Carved stone set with pearls and a small gold crown.',   'gather', 1, 'gather', 3, NULL, 0, 400, 'Pearl Shop (Alliance Citadel)', false, 3),
  ('EMBER_DRAGON',     'FRAME',  'Ember Dragon',       'A red dragon wrapped round blackened iron.',             'atk', 1, 'def', 3, NULL, 0, 600, 'Red Dragon', false, 4),
  ('STANDARD_HOST',    'MARCH',  'Standard Host',      'Your army as it marches today.',                         NULL, 0, NULL, 0, NULL, 0, 0, 'Every lord', true, 10),
  ('PHANTOM_RIDERS',   'MARCH',  'Phantom Riders',     'Spectral knights on pale horses, trailing teal mist.',   'march', 1, 'march', 5, NULL, 0, 800, 'Decorations Store', false, 11),
  ('BANNER_GUARD',     'MARCH',  'Banner Guard',       'Dark steel footmen under tall red and gold banners.',    'atk', 1, 'atk', 3, NULL, 0, 800, 'Pearl Shop (Alliance Citadel)', false, 12),
  ('BONE_LEGION',      'MARCH',  'Bone Legion',        'Skeleton soldiers around a bone dragon.',                'hp', 1, 'hp', 3, 'march', 2, 1000, 'Monster Hunt event', false, 13),
  ('CLASSIC_KEEP',     'CASTLE', 'Classic Keep',       'Your castle as the realm knows it.',                     NULL, 0, NULL, 0, NULL, 0, 0, 'Every lord', true, 20),
  ('RISE_CITADEL',     'CASTLE', 'Rise of the Citadel','The skin from the Rise of the Citadel chapters. Its +2% troop HP stays as before.', NULL, 0, NULL, 0, NULL, 0, 1200, 'Rise of the Citadel, chapter 75', false, 21),
  ('OBSIDIAN_BASTION', 'CASTLE', 'Obsidian Bastion',   'Black obsidian towers with glowing red cracks.',         'heal', 1, 'def', 3, NULL, 0, 1500, 'Decorations Store', false, 22),
  ('FROST_CITADEL',    'CASTLE', 'Frost Citadel',      'Pale blue ice and frosted stone, crystal spires.',       'hp', 1, 'def', 3, NULL, 0, 1500, 'Gem Shop', false, 23),
  ('EMBER_WINGS',      'WINGS',  'Ember Wings',        'Dragon wings with burning edges and drifting sparks.',   'atk', 1, 'rally_cap', 5, NULL, 0, 1800, 'Red Dragon', false, 30),
  ('SILVER_SERAPH',    'WINGS',  'Silver Seraph',      'Layered silver-white feathers with a pale glow.',        'hp', 1, 'hp', 3, NULL, 0, 1800, 'Decorations Store or Gem Shop', false, 31)
ON CONFLICT (key) DO UPDATE SET kind = EXCLUDED.kind, title = EXCLUDED.title, blurb = EXCLUDED.blurb,
  own_stat = EXCLUDED.own_stat, own_pct = EXCLUDED.own_pct, use_stat = EXCLUDED.use_stat, use_pct = EXCLUDED.use_pct,
  use2_stat = EXCLUDED.use2_stat, use2_pct = EXCLUDED.use2_pct, score = EXCLUDED.score, source = EXCLUDED.source,
  is_default = EXCLUDED.is_default, sort = EXCLUDED.sort;

-- Testing: every lord owns every piece. Flip to false when the store opens.
CREATE OR REPLACE FUNCTION cf_decor_free_testing() RETURNS boolean LANGUAGE sql IMMUTABLE AS $$ SELECT true $$;

-- Give a piece: permanent, or timed for p_days (timed time stacks; a timed copy of a permanent piece becomes 10 shards).
CREATE OR REPLACE FUNCTION cf_decor_grant(p_id uuid, p_key text, p_days int DEFAULT NULL) RETURNS void
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE cur player_decor; v_kind text;
BEGIN
  SELECT kind INTO v_kind FROM decor_items WHERE key = p_key;
  IF v_kind IS NULL THEN RETURN; END IF;
  SELECT * INTO cur FROM player_decor WHERE player_id = p_id AND item_key = p_key FOR UPDATE;
  IF p_days IS NULL THEN
    INSERT INTO player_decor (player_id, item_key, permanent) VALUES (p_id, p_key, true)
    ON CONFLICT (player_id, item_key) DO UPDATE SET permanent = true, until = NULL;
  ELSIF cur.permanent THEN
    UPDATE player_decor SET shards = shards + 10 WHERE player_id = p_id AND item_key = p_key;
  ELSE
    INSERT INTO player_decor (player_id, item_key, until) VALUES (p_id, p_key, now() + make_interval(days => p_days))
    ON CONFLICT (player_id, item_key) DO UPDATE
      SET until = GREATEST(coalesce(player_decor.until, now()), now()) + make_interval(days => p_days);
  END IF;
  IF v_kind = 'FRAME' THEN   -- keep the old frames list (part 115) in step
    UPDATE players SET frames = CASE WHEN p_key = ANY (frames) THEN frames ELSE frames || p_key END WHERE id = p_id;
  END IF;
END $$;

CREATE OR REPLACE FUNCTION cf_decor_has(p_id uuid, p_key text) RETURNS boolean
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public AS $$
  SELECT EXISTS (SELECT 1 FROM decor_items WHERE key = p_key AND is_default)
      OR EXISTS (SELECT 1 FROM player_decor WHERE player_id = p_id AND item_key = p_key AND (permanent OR until > now()))
$$;

-- The bonus (whole percent) decorations give a lord for one stat: own bonuses capped at 5, plus the pieces in use.
CREATE OR REPLACE FUNCTION cf_decor_pct(p_player uuid, p_kind text) RETURNS int
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public AS $$
  SELECT LEAST(coalesce((SELECT sum(i.own_pct) FROM player_decor d JOIN decor_items i ON i.key = d.item_key
                          WHERE d.player_id = p_player AND d.permanent AND i.own_stat = p_kind), 0), 5)::int
       + coalesce((SELECT sum(CASE WHEN i.use_stat = p_kind THEN i.use_pct ELSE 0 END
                            + CASE WHEN i.use2_stat = p_kind THEN i.use2_pct ELSE 0 END)
                     FROM players p
                     CROSS JOIN LATERAL jsonb_each_text(p.decor_equipped) e(slot, item)
                     JOIN decor_items i ON i.key = e.item
                    WHERE p.id = p_player AND cf_decor_has(p_player, i.key)), 0)::int
$$;

DO $$
DECLARE src text; old text := '+ CASE WHEN p_kind IN (''eco'', ''research'', ''gather'', ''train'') THEN cf_decree_pct(p_kind) ELSE 0 END';
BEGIN
  src := pg_get_functiondef('cf_title_pct(uuid,text)'::regprocedure);
  IF position('cf_decor_pct' IN src) = 0 THEN
    IF position(old IN src) = 0 THEN RAISE EXCEPTION 'part 142: decree line not found in cf_title_pct'; END IF;
    src := replace(src, old, old || E'\n  + coalesce(cf_decor_pct(p_player, p_kind), 0)');
    EXECUTE src;
  END IF;
END $$;

-- Free pieces for testing, the Wyrmscale frame for those who earned it, the Rise skin for those who earned it.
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
    FOR k IN SELECT key FROM decor_items i WHERE NOT is_default
               AND NOT EXISTS (SELECT 1 FROM player_decor d WHERE d.player_id = p_id AND d.item_key = i.key AND d.permanent) LOOP
      PERFORM cf_decor_grant(p_id, k);
    END LOOP;
  END IF;
END $$;

CREATE OR REPLACE FUNCTION my_decor() RETURNS jsonb
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE me players := cf_me_for_update();
BEGIN
  PERFORM cf_decor_sync(me.id);
  SELECT * INTO me FROM players WHERE id = me.id;
  RETURN jsonb_build_object(
    'equipped', me.decor_equipped,
    'free_testing', cf_decor_free_testing(),
    'score', coalesce((SELECT sum(i.score) FROM player_decor d JOIN decor_items i ON i.key = d.item_key
                        WHERE d.player_id = me.id AND d.permanent), 0),
    'items', coalesce((SELECT jsonb_agg(jsonb_build_object(
        'key', i.key, 'kind', i.kind, 'title', i.title, 'blurb', i.blurb,
        'own_stat', i.own_stat, 'own_pct', i.own_pct, 'use_stat', i.use_stat, 'use_pct', i.use_pct,
        'use2_stat', i.use2_stat, 'use2_pct', i.use2_pct, 'score', i.score, 'source', i.source, 'is_default', i.is_default,
        'owned', i.is_default OR d.permanent OR d.until > now(),
        'permanent', i.is_default OR coalesce(d.permanent, false),
        'until', CASE WHEN NOT coalesce(d.permanent, false) AND d.until > now() THEN d.until END,
        'shards', coalesce(d.shards, 0),
        'equipped', coalesce(me.decor_equipped ->> i.kind, (SELECT key FROM decor_items WHERE kind = i.kind AND is_default LIMIT 1)) = i.key)
        ORDER BY i.sort)
      FROM decor_items i LEFT JOIN player_decor d ON d.player_id = me.id AND d.item_key = i.key), '[]'::jsonb),
    'bonus', (SELECT jsonb_object_agg(s, cf_decor_pct(me.id, s))
                FROM unnest(ARRAY['atk','def','hp','march','gather','heal','rally_cap']) s));
END $$;

-- Use a piece (or the slot's default with p_key null).
CREATE OR REPLACE FUNCTION decor_equip(p_kind text, p_key text) RETURNS jsonb
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE me players := cf_me_for_update(); i decor_items;
BEGIN
  IF p_kind NOT IN ('FRAME','MARCH','CASTLE','WINGS') THEN RAISE EXCEPTION 'Unknown decoration slot.'; END IF;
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

-- Chat lines remember the sender's frame.
CREATE OR REPLACE FUNCTION cf_chat_sender_frame() RETURNS trigger
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
BEGIN
  IF NEW.sender_id IS NOT NULL AND NEW.sender_frame IS NULL THEN
    SELECT frame INTO NEW.sender_frame FROM players WHERE id = NEW.sender_id;
  END IF;
  RETURN NEW;
END $$;
DROP TRIGGER IF EXISTS trg_chat_sender_frame ON chat_messages;
CREATE TRIGGER trg_chat_sender_frame BEFORE INSERT ON chat_messages FOR EACH ROW EXECUTE FUNCTION cf_chat_sender_frame();

REVOKE ALL ON FUNCTION cf_decor_grant(uuid, text, int) FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION cf_decor_sync(uuid) FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION my_decor() TO authenticated;
GRANT EXECUTE ON FUNCTION decor_equip(text, text) TO authenticated;

-- Hand out what lords already earned (and the free testing set).
DO $$
DECLARE pid uuid;
BEGIN
  FOR pid IN SELECT id FROM players WHERE NOT is_bot LOOP PERFORM cf_decor_sync(pid); END LOOP;
END $$;
