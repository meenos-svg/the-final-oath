-- Part 145: admin_give 'DECOR' with p_key 'BULLISHNESS' gives the whole Bullishness set (castle, wings, frame,
--   bubble) in one go and one mail. p_qty is days for each piece, 0 = permanent.

DO $$
DECLARE src text;
  old text := E'    WHEN ''DECOR'' THEN\n      IF NOT EXISTS';
  new text := E'    WHEN ''DECOR'' THEN\n'
    || E'      IF p_key = ''BULLISHNESS'' THEN   -- part 145: the whole set\n'
    || E'        PERFORM cf_decor_grant(t.id, k, CASE WHEN coalesce(p_qty, 0) > 0 THEN p_qty::int END)\n'
    || E'          FROM unnest(ARRAY[''BULL_KEEP'',''BULL_WINGS'',''BULL_FRAME'',''BULL_BUBBLE'']) k;\n'
    || E'        v_label := ''the Bullishness set (castle, wings, frame and chat bubble)'' || CASE WHEN coalesce(p_qty, 0) > 0 THEN '' ('' || p_qty || '' days)'' ELSE '' (permanent)'' END;\n'
    || E'      ELSE\n'
    || E'      IF NOT EXISTS';
  tail_old text := E'      v_label := (SELECT title FROM decor_items WHERE key = p_key) || CASE WHEN coalesce(p_qty, 0) > 0 THEN '' ('' || p_qty || '' days)'' ELSE '' (permanent)'' END;\n';
BEGIN
  src := pg_get_functiondef('admin_give(uuid,text,bigint,text,text)'::regprocedure);
  IF position('BULLISHNESS' IN src) = 0 THEN
    IF position(old IN src) = 0 OR position(tail_old IN src) = 0 THEN RAISE EXCEPTION 'part 145: DECOR branch not found in admin_give'; END IF;
    src := replace(src, old, new);
    src := replace(src, tail_old, tail_old || E'      END IF;\n');
    EXECUTE src;
  END IF;
END $$;
