-- Part 204: march skins get armies. Each march remembers its owner's equipped march skin when it sets out (marches.skin,
--   sent with every march in marches_since), and the realm map draws that army walking at the head of the march.
--   Standard Host stays the default for everyone; three new skins are gift-only (Admin panel).

ALTER TABLE marches ADD COLUMN IF NOT EXISTS skin text;

CREATE OR REPLACE FUNCTION cf_march_skin() RETURNS trigger LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
BEGIN
  IF NEW.skin IS NULL THEN SELECT decor_equipped->>'MARCH' INTO NEW.skin FROM players WHERE id = NEW.player_id; END IF;
  RETURN NEW;
END $$;
REVOKE ALL ON FUNCTION cf_march_skin() FROM PUBLIC, anon, authenticated;

DROP TRIGGER IF EXISTS trg_march_skin ON marches;
CREATE TRIGGER trg_march_skin BEFORE INSERT ON marches FOR EACH ROW EXECUTE FUNCTION cf_march_skin();

INSERT INTO decor_items (key, kind, title, blurb, own_stat, own_pct, use_stat, use_pct, use2_stat, use2_pct, score, source, is_default, admin_only, gift_only, sort) VALUES
  ('ZOMBIE_HORDE',    'MARCH', 'Zombie Horde',    'A shambling horde of the dead behind a hulking green-eyed brute.', 'hp', 1, 'hp', 3, 'atk', 2, 1800, 'Admin gift', false, false, true, 14),
  ('INFERNAL_LEGION', 'MARCH', 'Infernal Legion', 'Demon riders in molten obsidian armour, trailing embers.',          'atk', 1, 'atk', 3, 'march', 2, 1800, 'Admin gift', false, false, true, 15),
  ('ROYAL_VANGUARD',  'MARCH', 'Royal Vanguard',  'A long column of steel-clad footmen under the royal blue banner.',   'def', 1, 'def', 3, NULL, 0, 1500, 'Admin gift', false, false, true, 16)
ON CONFLICT (key) DO UPDATE SET kind = EXCLUDED.kind, title = EXCLUDED.title, blurb = EXCLUDED.blurb,
  own_stat = EXCLUDED.own_stat, own_pct = EXCLUDED.own_pct, use_stat = EXCLUDED.use_stat, use_pct = EXCLUDED.use_pct,
  use2_stat = EXCLUDED.use2_stat, use2_pct = EXCLUDED.use2_pct, score = EXCLUDED.score, source = EXCLUDED.source,
  is_default = EXCLUDED.is_default, admin_only = EXCLUDED.admin_only, gift_only = EXCLUDED.gift_only, sort = EXCLUDED.sort;

UPDATE decor_items SET blurb = 'Knights and spearmen under the blue and gold banner.' WHERE key = 'STANDARD_HOST';
