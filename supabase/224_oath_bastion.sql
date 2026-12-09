-- Part 224: Oathsworn Bastion, an animated castle skin: a black fortress with a stone knight raising a golden sword on a
--   rune pedestal, braziers burning, banners streaming. As strong as the Zombie Golem: +2% Troop attack owned,
--   +4% Troop attack and +3% Troop defense equipped. Gift-only: every lord sees it in Decorate, locked; the Admin
--   panel gives it (admin_give 'DECOR' 'OATH_KEEP', p_qty = days, 0 = permanent). Safe to re-run.

INSERT INTO decor_items (key, kind, title, blurb, own_stat, own_pct, use_stat, use_pct, use2_stat, use2_pct, score, source, is_default, admin_only, gift_only, sort) VALUES
  ('OATH_KEEP', 'CASTLE', 'Oathsworn Bastion', 'A black fortress where a stone knight raises his golden sword over burning braziers, sworn to the last oath.',
   'atk', 2, 'atk', 4, 'def', 3, 3000, 'Admin gift', false, false, true, 29)
ON CONFLICT (key) DO UPDATE SET kind = EXCLUDED.kind, title = EXCLUDED.title, blurb = EXCLUDED.blurb,
  own_stat = EXCLUDED.own_stat, own_pct = EXCLUDED.own_pct, use_stat = EXCLUDED.use_stat, use_pct = EXCLUDED.use_pct,
  use2_stat = EXCLUDED.use2_stat, use2_pct = EXCLUDED.use2_pct, score = EXCLUDED.score, source = EXCLUDED.source,
  is_default = EXCLUDED.is_default, admin_only = EXCLUDED.admin_only, gift_only = EXCLUDED.gift_only, sort = EXCLUDED.sort;
