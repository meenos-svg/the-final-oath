-- Part 203: Meteor Strike, a teleport landing skin: a blazing meteor slams down, a shockwave of fire spreads, and the
--   castle stands in the burning crater. Gift-only like the animated sets (admin_give 'DECOR' 'METEOR_LANDING').

INSERT INTO decor_items (key, kind, title, blurb, own_stat, own_pct, use_stat, use_pct, use2_stat, use2_pct, score, source, is_default, admin_only, gift_only, sort) VALUES
  ('METEOR_LANDING', 'TELEPORT', 'Meteor Strike', 'Your castle crashes down as a blazing meteor, ringed by a shockwave of fire.',
   'march', 1, NULL, 0, NULL, 0, 1500, 'Admin gift', false, false, true, 61)
ON CONFLICT (key) DO UPDATE SET kind = EXCLUDED.kind, title = EXCLUDED.title, blurb = EXCLUDED.blurb,
  own_stat = EXCLUDED.own_stat, own_pct = EXCLUDED.own_pct, use_stat = EXCLUDED.use_stat, use_pct = EXCLUDED.use_pct,
  use2_stat = EXCLUDED.use2_stat, use2_pct = EXCLUDED.use2_pct, score = EXCLUDED.score, source = EXCLUDED.source,
  is_default = EXCLUDED.is_default, admin_only = EXCLUDED.admin_only, gift_only = EXCLUDED.gift_only, sort = EXCLUDED.sort;
