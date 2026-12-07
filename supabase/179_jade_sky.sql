-- Part 179: Jade Sky, a castle skin that is a jade sky dragon coiled on a bed of clouds (no building).
--   Gift-only like the other animated sets: every lord sees it in Decorate, locked; the Admin panel gives it
--   (admin_give 'DECOR' 'JADE_KEEP', p_qty = days, 0 = permanent).

INSERT INTO decor_items (key, kind, title, blurb, own_stat, own_pct, use_stat, use_pct, use2_stat, use2_pct, score, source, is_default, admin_only, gift_only, sort) VALUES
  ('JADE_KEEP', 'CASTLE', 'Jade Sky', 'A jade sky dragon coiled on a bed of clouds takes the place of your castle.', 'atk', 1, 'def', 3, NULL, 0, 2000, 'Admin gift', false, false, true, 27)
ON CONFLICT (key) DO UPDATE SET kind = EXCLUDED.kind, title = EXCLUDED.title, blurb = EXCLUDED.blurb,
  own_stat = EXCLUDED.own_stat, own_pct = EXCLUDED.own_pct, use_stat = EXCLUDED.use_stat, use_pct = EXCLUDED.use_pct,
  use2_stat = EXCLUDED.use2_stat, use2_pct = EXCLUDED.use2_pct, score = EXCLUDED.score, source = EXCLUDED.source,
  is_default = EXCLUDED.is_default, admin_only = EXCLUDED.admin_only, gift_only = EXCLUDED.gift_only, sort = EXCLUDED.sort;
