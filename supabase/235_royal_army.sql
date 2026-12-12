-- Part 242: the Royal Army march skin. Until now only the admin preview could walk as the Royal Knight army;
--   this makes it a march skin every lord can equip (Decorate → March). On the realm map it walks as the full
--   squad: the hero in front, rows of soldiers by the troops sent (knights, archers, horsemen, catapults)
--   and a war rhino at the back. Not gift-only, so while cf_decor_free_testing() is true every lord owns it.

INSERT INTO decor_items (key, kind, title, blurb, own_stat, own_pct, use_stat, use_pct, use2_stat, use2_pct, score, source, is_default, admin_only, gift_only, sort) VALUES
  ('ROYAL_ARMY', 'MARCH', 'Royal Army', 'Royal knights, archers, horsemen and catapults, with a war rhino at the rear.', 'def', 1, 'def', 3, 'atk', 2, 1800, 'Decorations Store', false, false, false, 17)
ON CONFLICT (key) DO UPDATE SET kind = EXCLUDED.kind, title = EXCLUDED.title, blurb = EXCLUDED.blurb,
  own_stat = EXCLUDED.own_stat, own_pct = EXCLUDED.own_pct, use_stat = EXCLUDED.use_stat, use_pct = EXCLUDED.use_pct,
  use2_stat = EXCLUDED.use2_stat, use2_pct = EXCLUDED.use2_pct, score = EXCLUDED.score, source = EXCLUDED.source,
  is_default = EXCLUDED.is_default, admin_only = EXCLUDED.admin_only, gift_only = EXCLUDED.gift_only, sort = EXCLUDED.sort;
