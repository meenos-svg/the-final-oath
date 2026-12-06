-- Part 177: the Crowned Heart set (animated castle skin, wings, chat frame and chat bubble).
--   Gift-only, like Bullishness (part 144): every lord sees the pieces in Decorate, locked, and the Admin panel
--   gives them (admin_give 'DECOR' with a piece's key, or 'CROWNED_HEART' for all four; p_qty = days, 0 = permanent).

INSERT INTO decor_items (key, kind, title, blurb, own_stat, own_pct, use_stat, use_pct, use2_stat, use2_pct, score, source, is_default, admin_only, gift_only, sort) VALUES
  ('HEART_KEEP',   'CASTLE', 'Crowned Heart',       'A white-and-gold palace whose gate holds a glowing ruby heart under a crown.', 'hp', 1, 'hp', 3, NULL, 0, 2000, 'Admin gift', false, false, true, 25),
  ('HEART_WINGS',  'WINGS',  'Crowned Heart Wings', 'Pearl-white angel wings with ruby hearts, shedding golden sparks.',            'heal', 1, 'rally_cap', 5, NULL, 0, 2000, 'Admin gift', false, false, true, 33),
  ('HEART_FRAME',  'FRAME',  'Crowned Heart',       'A gold, ruby and pearl ring glittering with golden embers.',                   NULL, 0, NULL, 0, NULL, 0, 800, 'Admin gift', false, false, true, 6),
  ('HEART_BUBBLE', 'BUBBLE', 'Crowned Heart',       'Gold filigree and rubies under a winged, crowned heart.',                      NULL, 0, NULL, 0, NULL, 0, 800, 'Admin gift', false, false, true, 43)
ON CONFLICT (key) DO UPDATE SET kind = EXCLUDED.kind, title = EXCLUDED.title, blurb = EXCLUDED.blurb,
  own_stat = EXCLUDED.own_stat, own_pct = EXCLUDED.own_pct, use_stat = EXCLUDED.use_stat, use_pct = EXCLUDED.use_pct,
  use2_stat = EXCLUDED.use2_stat, use2_pct = EXCLUDED.use2_pct, score = EXCLUDED.score, source = EXCLUDED.source,
  is_default = EXCLUDED.is_default, admin_only = EXCLUDED.admin_only, gift_only = EXCLUDED.gift_only, sort = EXCLUDED.sort;

-- admin_give 'DECOR' 'CROWNED_HEART' gives the whole set in one go and one mail.
DO $$
DECLARE src text;
  old text := E'      ELSE\n        IF NOT EXISTS (SELECT 1 FROM decor_items WHERE key = p_key AND NOT is_default AND NOT admin_only)';
  new text := E'      ELSIF p_key = ''CROWNED_HEART'' THEN   -- part 177: the whole set\n'
    || E'        PERFORM cf_decor_grant(t.id, k, CASE WHEN coalesce(p_qty, 0) > 0 THEN p_qty::int END)\n'
    || E'          FROM unnest(ARRAY[''HEART_KEEP'',''HEART_WINGS'',''HEART_FRAME'',''HEART_BUBBLE'']) k;\n'
    || E'        v_label := ''the Crowned Heart set (castle, wings, frame and chat bubble)''\n'
    || E'          || CASE WHEN coalesce(p_qty, 0) > 0 THEN '' ('' || p_qty || '' days)'' ELSE '' (permanent)'' END;\n'
    || old;
BEGIN
  src := pg_get_functiondef('admin_give(uuid,text,bigint,text,text)'::regprocedure);
  IF position('CROWNED_HEART' IN src) = 0 THEN
    IF position(old IN src) = 0 THEN RAISE EXCEPTION 'part 177: DECOR branch not found in admin_give'; END IF;
    src := replace(src, old, new);
    EXECUTE src;
  END IF;
END $$;
