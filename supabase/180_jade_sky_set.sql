-- Part 180: the rest of the Jade Sky set (wings, chat frame, chat bubble) and the whole-set gift.
--   Gift-only, like Bullishness (part 144): every lord sees the pieces in Decorate, locked, and the Admin panel
--   gives them (admin_give 'DECOR' with a piece's key, or 'JADE_SKY' for all four (the dragon castle skin is part 179); p_qty = days, 0 = permanent).

INSERT INTO decor_items (key, kind, title, blurb, own_stat, own_pct, use_stat, use_pct, use2_stat, use2_pct, score, source, is_default, admin_only, gift_only, sort) VALUES
  ('JADE_WINGS',  'WINGS',  'Jade Sky Wings', 'Wings of jade cloud and mist trailing dragon whiskers.',            'def', 1, 'rally_cap', 5, NULL, 0, 2000, 'Admin gift', false, false, true, 35),
  ('JADE_FRAME',  'FRAME',  'Jade Sky',       'A jade dragon curled into a ring on a bed of clouds.',              NULL, 0, NULL, 0, NULL, 0, 800, 'Admin gift', false, false, true, 8),
  ('JADE_BUBBLE', 'BUBBLE', 'Jade Sky',       'Jade and cloud under a dragon holding a glowing pearl.',            NULL, 0, NULL, 0, NULL, 0, 800, 'Admin gift', false, false, true, 45)
ON CONFLICT (key) DO UPDATE SET kind = EXCLUDED.kind, title = EXCLUDED.title, blurb = EXCLUDED.blurb,
  own_stat = EXCLUDED.own_stat, own_pct = EXCLUDED.own_pct, use_stat = EXCLUDED.use_stat, use_pct = EXCLUDED.use_pct,
  use2_stat = EXCLUDED.use2_stat, use2_pct = EXCLUDED.use2_pct, score = EXCLUDED.score, source = EXCLUDED.source,
  is_default = EXCLUDED.is_default, admin_only = EXCLUDED.admin_only, gift_only = EXCLUDED.gift_only, sort = EXCLUDED.sort;

-- admin_give 'DECOR' 'JADE_SKY' gives the whole set in one go and one mail.
DO $$
DECLARE src text;
  old text := E'      ELSE\n        IF NOT EXISTS (SELECT 1 FROM decor_items WHERE key = p_key AND NOT is_default AND NOT admin_only)';
  new text := E'      ELSIF p_key = ''JADE_SKY'' THEN   -- part 180: the whole set\n'
    || E'        PERFORM cf_decor_grant(t.id, k, CASE WHEN coalesce(p_qty, 0) > 0 THEN p_qty::int END)\n'
    || E'          FROM unnest(ARRAY[''JADE_KEEP'',''JADE_WINGS'',''JADE_FRAME'',''JADE_BUBBLE'']) k;\n'
    || E'        v_label := ''the Jade Sky set (dragon, wings, frame and chat bubble)''\n'
    || E'          || CASE WHEN coalesce(p_qty, 0) > 0 THEN '' ('' || p_qty || '' days)'' ELSE '' (permanent)'' END;\n'
    || old;
BEGIN
  src := pg_get_functiondef('admin_give(uuid,text,bigint,text,text)'::regprocedure);
  IF position('JADE_SKY' IN src) = 0 THEN
    IF position(old IN src) = 0 THEN RAISE EXCEPTION 'part 180: DECOR branch not found in admin_give'; END IF;
    src := replace(src, old, new);
    EXECUTE src;
  END IF;
END $$;
