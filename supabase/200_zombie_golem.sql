-- Part 200: Zombie Golem, an animated castle skin: an undead golem rises in a green-lit fortress and flings zombies.
--   The strongest castle skin so far: +2% Troop attack owned, +4% Troop attack and +3% Troop defense equipped.
--   Gift-only like the other animated sets: every lord sees it in Decorate, locked; the Admin panel gives it
--   (admin_give 'DECOR' 'ZOMBIE_KEEP', p_qty = days, 0 = permanent).

INSERT INTO decor_items (key, kind, title, blurb, own_stat, own_pct, use_stat, use_pct, use2_stat, use2_pct, score, source, is_default, admin_only, gift_only, sort) VALUES
  ('ZOMBIE_KEEP', 'CASTLE', 'Zombie Golem', 'A rotting stone golem rises inside a green-lit fortress and hurls zombies over the walls.',
   'atk', 2, 'atk', 4, 'def', 3, 3000, 'Admin gift', false, false, true, 28)
ON CONFLICT (key) DO UPDATE SET kind = EXCLUDED.kind, title = EXCLUDED.title, blurb = EXCLUDED.blurb,
  own_stat = EXCLUDED.own_stat, own_pct = EXCLUDED.own_pct, use_stat = EXCLUDED.use_stat, use_pct = EXCLUDED.use_pct,
  use2_stat = EXCLUDED.use2_stat, use2_pct = EXCLUDED.use2_pct, score = EXCLUDED.score, source = EXCLUDED.source,
  is_default = EXCLUDED.is_default, admin_only = EXCLUDED.admin_only, gift_only = EXCLUDED.gift_only, sort = EXCLUDED.sort;
