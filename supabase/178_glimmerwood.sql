-- Part 178: the Glimmerwood set (animated castle skin, wings, chat frame and chat bubble).
--   The castle skin is the fairy queen herself standing on her pool.
--   Gift-only, like Bullishness (part 144): every lord sees the pieces in Decorate, locked, and the Admin panel
--   gives them (admin_give 'DECOR' with a piece's key, or 'FAIRY_QUEEN' for all four; p_qty = days, 0 = permanent).

INSERT INTO decor_items (key, kind, title, blurb, own_stat, own_pct, use_stat, use_pct, use2_stat, use2_pct, score, source, is_default, admin_only, gift_only, sort) VALUES
  ('FAIRY_KEEP',   'CASTLE', 'Glimmerwood',       'The Glimmerwood fairy queen stands on a glowing pool, lantern staff raised, in place of your castle.', 'heal', 1, 'heal', 3, NULL, 0, 2000, 'Admin gift', false, false, true, 26),
  ('FAIRY_WINGS',  'WINGS',  'Glimmerwood Wings', 'Great pearl-and-gold dragonfly wings wreathed in leaves, shedding sparkles.',                  'march', 1, 'rally_cap', 5, NULL, 0, 2000, 'Admin gift', false, false, true, 34),
  ('FAIRY_FRAME',  'FRAME',  'Glimmerwood',       'A ring of leaves and golden vines with a lantern hanging over your portrait.',                  NULL, 0, NULL, 0, NULL, 0, 800, 'Admin gift', false, false, true, 7),
  ('FAIRY_BUBBLE', 'BUBBLE', 'Glimmerwood',       'Golden vines and leaves under a little winged lantern.',                                       NULL, 0, NULL, 0, NULL, 0, 800, 'Admin gift', false, false, true, 44)
ON CONFLICT (key) DO UPDATE SET kind = EXCLUDED.kind, title = EXCLUDED.title, blurb = EXCLUDED.blurb,
  own_stat = EXCLUDED.own_stat, own_pct = EXCLUDED.own_pct, use_stat = EXCLUDED.use_stat, use_pct = EXCLUDED.use_pct,
  use2_stat = EXCLUDED.use2_stat, use2_pct = EXCLUDED.use2_pct, score = EXCLUDED.score, source = EXCLUDED.source,
  is_default = EXCLUDED.is_default, admin_only = EXCLUDED.admin_only, gift_only = EXCLUDED.gift_only, sort = EXCLUDED.sort;

-- admin_give 'DECOR' 'FAIRY_QUEEN' gives the whole set in one go and one mail.
DO $$
DECLARE src text;
  old text := E'      ELSE\n        IF NOT EXISTS (SELECT 1 FROM decor_items WHERE key = p_key AND NOT is_default AND NOT admin_only)';
  new text := E'      ELSIF p_key = ''FAIRY_QUEEN'' THEN   -- part 178: the whole set\n'
    || E'        PERFORM cf_decor_grant(t.id, k, CASE WHEN coalesce(p_qty, 0) > 0 THEN p_qty::int END)\n'
    || E'          FROM unnest(ARRAY[''FAIRY_KEEP'',''FAIRY_WINGS'',''FAIRY_FRAME'',''FAIRY_BUBBLE'']) k;\n'
    || E'        v_label := ''the Glimmerwood set (castle, wings, frame and chat bubble)''\n'
    || E'          || CASE WHEN coalesce(p_qty, 0) > 0 THEN '' ('' || p_qty || '' days)'' ELSE '' (permanent)'' END;\n'
    || old;
BEGIN
  src := pg_get_functiondef('admin_give(uuid,text,bigint,text,text)'::regprocedure);
  IF position('FAIRY_QUEEN' IN src) = 0 THEN
    IF position(old IN src) = 0 THEN RAISE EXCEPTION 'part 178: DECOR branch not found in admin_give'; END IF;
    src := replace(src, old, new);
    EXECUTE src;
  END IF;
END $$;
