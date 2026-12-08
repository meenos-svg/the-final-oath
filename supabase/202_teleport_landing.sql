-- Part 202: teleport landing effects, a new Decorate slot.
--   players.teleported_at is stamped whenever a castle moves (teleports, invites, war rifts, going home), and anyone may
--   read it (like pos_x), so every map that sees a castle that has just landed plays its landing effect once.
--   The TELEPORT slot holds the effect; everyone has Arcane Landing (the default). Skins such as the Meteor come next.

ALTER TABLE players ADD COLUMN IF NOT EXISTS teleported_at timestamptz;
GRANT SELECT (teleported_at) ON players TO authenticated;

CREATE OR REPLACE FUNCTION cf_mark_teleport() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
  NEW.teleported_at := now();
  RETURN NEW;
END $$;
REVOKE ALL ON FUNCTION cf_mark_teleport() FROM PUBLIC, anon, authenticated;

DROP TRIGGER IF EXISTS trg_mark_teleport ON players;
CREATE TRIGGER trg_mark_teleport BEFORE UPDATE OF pos_x, pos_y ON players
  FOR EACH ROW WHEN (OLD.pos_x IS DISTINCT FROM NEW.pos_x OR OLD.pos_y IS DISTINCT FROM NEW.pos_y)
  EXECUTE FUNCTION cf_mark_teleport();

-- the new slot
ALTER TABLE decor_items DROP CONSTRAINT IF EXISTS decor_items_kind_check;
ALTER TABLE decor_items ADD CONSTRAINT decor_items_kind_check
  CHECK (kind = ANY (ARRAY['FRAME', 'MARCH', 'CASTLE', 'WINGS', 'BUBBLE', 'TELEPORT']));

INSERT INTO decor_items (key, kind, title, blurb, own_stat, own_pct, use_stat, use_pct, use2_stat, use2_pct, score, source, is_default, admin_only, gift_only, sort) VALUES
  ('ARCANE_LANDING', 'TELEPORT', 'Arcane Landing', 'A ring of blue light flares as your castle appears.', NULL, 0, NULL, 0, NULL, 0, 0, 'Every lord', true, false, false, 60)
ON CONFLICT (key) DO UPDATE SET kind = EXCLUDED.kind, title = EXCLUDED.title, blurb = EXCLUDED.blurb, score = EXCLUDED.score,
  source = EXCLUDED.source, is_default = EXCLUDED.is_default, sort = EXCLUDED.sort;

DO $patch$
DECLARE src text := pg_get_functiondef('decor_equip(text, text)'::regprocedure); out text;
BEGIN
  IF src LIKE '%''TELEPORT''%' THEN RETURN; END IF;
  out := replace(src, '''BUBBLE'')', '''BUBBLE'',''TELEPORT'')');
  IF out = src THEN RAISE EXCEPTION 'decor_equip has changed; patch it by hand'; END IF;
  EXECUTE out;
END $patch$;
