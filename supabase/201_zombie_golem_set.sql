-- Part 201: the rest of the Zombie Golem set (wings, chat frame, chat bubble) and the whole-set gift.
--   Gift-only like the other animated sets: every lord sees the pieces in Decorate, locked, and the Admin panel gives
--   them (admin_give 'DECOR' with a piece's key, or 'ZOMBIE_GOLEM' for all four; the castle is part 200; p_qty = days, 0 = permanent).

INSERT INTO decor_items (key, kind, title, blurb, own_stat, own_pct, use_stat, use_pct, use2_stat, use2_pct, score, source, is_default, admin_only, gift_only, sort) VALUES
  ('ZOMBIE_WINGS',  'WINGS',  'Zombie Golem Wings', 'Torn wings of rotting hide and bone, dripping toxic green.', 'atk', 1, 'rally_cap', 5, NULL, 0, 2000, 'Admin gift', false, false, true, 36),
  ('ZOMBIE_FRAME',  'FRAME',  'Zombie Golem',       'A ring of cracked stone and skulls under a crowned green-eyed skull.', NULL, 0, NULL, 0, NULL, 0, 800, 'Admin gift', false, false, true, 9),
  ('ZOMBIE_BUBBLE', 'BUBBLE', 'Zombie Golem',       'Cracked grave-stone wrapped in rot, a skull glowing in the corner.', NULL, 0, NULL, 0, NULL, 0, 800, 'Admin gift', false, false, true, 46)
ON CONFLICT (key) DO UPDATE SET kind = EXCLUDED.kind, title = EXCLUDED.title, blurb = EXCLUDED.blurb,
  own_stat = EXCLUDED.own_stat, own_pct = EXCLUDED.own_pct, use_stat = EXCLUDED.use_stat, use_pct = EXCLUDED.use_pct,
  use2_stat = EXCLUDED.use2_stat, use2_pct = EXCLUDED.use2_pct, score = EXCLUDED.score, source = EXCLUDED.source,
  is_default = EXCLUDED.is_default, admin_only = EXCLUDED.admin_only, gift_only = EXCLUDED.gift_only, sort = EXCLUDED.sort;

-- admin_give 'DECOR' 'ZOMBIE_GOLEM' gives the whole set in one go and one mail.
DO $$
DECLARE src text;
  old text := E'      ELSE\n        IF NOT EXISTS (SELECT 1 FROM decor_items WHERE key = p_key AND NOT is_default AND NOT admin_only)';
  new text := E'      ELSIF p_key = ''ZOMBIE_GOLEM'' THEN   -- part 201: the whole set\n'
    || E'        PERFORM cf_decor_grant(t.id, k, CASE WHEN coalesce(p_qty, 0) > 0 THEN p_qty::int END)\n'
    || E'          FROM unnest(ARRAY[''ZOMBIE_KEEP'',''ZOMBIE_WINGS'',''ZOMBIE_FRAME'',''ZOMBIE_BUBBLE'']) k;\n'
    || E'        v_label := ''the Zombie Golem set (golem castle, wings, frame and chat bubble)''\n'
    || E'          || CASE WHEN coalesce(p_qty, 0) > 0 THEN '' ('' || p_qty || '' days)'' ELSE '' (permanent)'' END;\n'
    || old;
BEGIN
  src := pg_get_functiondef('admin_give(uuid,text,bigint,text,text)'::regprocedure);
  IF position('ZOMBIE_GOLEM' IN src) = 0 THEN
    IF position(old IN src) = 0 THEN RAISE EXCEPTION 'part 201: DECOR branch not found in admin_give'; END IF;
    src := replace(src, old, new);
    EXECUTE src;
  END IF;
END $$;
