-- Part 144: the Bullishness set (animated castle skin, wings, chat frame and chat bubble).
--   Gift-only pieces: they show in Decorate for every lord, locked, and are given from the Admin panel
--   (admin_give 'DECOR', timed or permanent). Free testing (part 142) skips them.

ALTER TABLE decor_items ADD COLUMN IF NOT EXISTS gift_only boolean NOT NULL DEFAULT false;

INSERT INTO decor_items (key, kind, title, blurb, own_stat, own_pct, use_stat, use_pct, use2_stat, use2_pct, score, source, is_default, admin_only, gift_only, sort) VALUES
  ('BULL_KEEP',   'CASTLE', 'Bullishness',       'A black-iron fortress behind a great bull''s head that breathes fire over the gate.', 'atk', 1, 'atk', 3, NULL, 0, 2000, 'Admin gift', false, false, true, 24),
  ('BULL_WINGS',  'WINGS',  'Bullishness Wings', 'Horned, chained demon wings with molten cracks, beating slowly.',                       'hp', 1, 'rally_cap', 5, NULL, 0, 2000, 'Admin gift', false, false, true, 32),
  ('BULL_FRAME',  'FRAME',  'Bullishness',       'A ring of chains under a bull''s skull, licked by flames.',                               NULL, 0, NULL, 0, NULL, 0, 800, 'Admin gift', false, false, true, 5),
  ('BULL_BUBBLE', 'BUBBLE', 'Bullishness',       'Lava-cracked iron with burning corners and hanging chains.',                              NULL, 0, NULL, 0, NULL, 0, 800, 'Admin gift', false, false, true, 42)
ON CONFLICT (key) DO UPDATE SET kind = EXCLUDED.kind, title = EXCLUDED.title, blurb = EXCLUDED.blurb,
  own_stat = EXCLUDED.own_stat, own_pct = EXCLUDED.own_pct, use_stat = EXCLUDED.use_stat, use_pct = EXCLUDED.use_pct,
  use2_stat = EXCLUDED.use2_stat, use2_pct = EXCLUDED.use2_pct, score = EXCLUDED.score, source = EXCLUDED.source,
  is_default = EXCLUDED.is_default, admin_only = EXCLUDED.admin_only, gift_only = EXCLUDED.gift_only, sort = EXCLUDED.sort;

-- Free testing hands out everything except admin-only and gift-only pieces.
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
    FOR k IN SELECT key FROM decor_items i WHERE NOT is_default AND NOT admin_only AND NOT gift_only
               AND NOT EXISTS (SELECT 1 FROM player_decor d WHERE d.player_id = p_id AND d.item_key = i.key AND d.permanent) LOOP
      PERFORM cf_decor_grant(p_id, k);
    END LOOP;
  END IF;
END $$;

-- my_decor tells the app which pieces are gift-only.
DO $$
DECLARE src text; old text := '''admin_only'', i.admin_only,';
BEGIN
  src := pg_get_functiondef('my_decor()'::regprocedure);
  IF position('gift_only' IN src) = 0 THEN
    IF position(old IN src) = 0 THEN RAISE EXCEPTION 'part 144: admin_only line not found in my_decor'; END IF;
    src := replace(src, old, old || ' ''gift_only'', i.gift_only,');
    EXECUTE src;
  END IF;
END $$;
