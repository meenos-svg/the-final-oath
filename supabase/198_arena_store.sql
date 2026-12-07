-- Part 198: the Arena Store, paid with Arena Coins, laid out like the Hero Store (part 197).
-- Better Arena tiers unlock better stock (Bronze 0, Silver 1, Gold 2, Diamond 3, Sovereign 4; Sovereign also needs the
-- top 50, as for tier rewards). Daily (midnight UTC), weekly (Monday UTC) and one-time items (the Gladiator cosmetics).
-- Pick items take a choice: a Legendary or Sovereign hero, or a gear family material.
-- arena_shop_buy(item) (the old two buttons) still works through the new limits.

ALTER TABLE players ADD COLUMN IF NOT EXISTS arena_shop jsonb NOT NULL DEFAULT '{}'::jsonb;   -- {"d", "w", "bd", "bw"}

-- key, label, qty, price, limit, period (D / W / O = once), tier needed
CREATE OR REPLACE FUNCTION cf_arena_stock() RETURNS TABLE (key text, label text, qty int, price int, lim int, period text, tier int)
LANGUAGE sql IMMUTABLE AS $$
  VALUES ('MEDALS',    'Skill Medals',                300,  100, 3, 'D', 0),
         ('TOMES',     'XP Tomes',                     30,  100, 3, 'D', 0),
         ('SPEED60',   '60-min Speed-ups',              2,  150, 2, 'D', 0),
         ('MAT_RARE',  'Rare forge materials',          2,  200, 2, 'D', 1),
         ('LEG_SHARD', 'Random Legendary shard',        1,  500, 5, 'W', 1),
         ('PICK_FAM',  'Family materials (your pick)',  3,  300, 3, 'W', 1),
         ('EPIC_MAT',  'Epic forge material',           1,  500, 3, 'W', 2),
         ('PICK_LEG',  'Legendary shard (your pick)',   1,  800, 5, 'W', 2),
         ('MAT_LEG',   'Legendary forge material',      1, 1500, 1, 'W', 3),
         ('PICK_SOV',  'Sovereign shard (your pick)',   1, 2000, 2, 'W', 3),
         ('TITLE_GLADIATOR', 'Gladiator title',         1, 5000, 1, 'O', 2),
         ('FRAME_GLADIATOR', 'Gladiator''s Ring frame', 1, 8000, 1, 'O', 3)
$$;

CREATE OR REPLACE FUNCTION cf_arena_tier_level(p_id uuid) RETURNS int LANGUAGE sql STABLE AS $$
  SELECT coalesce((SELECT CASE cf_arena_tier(t.rating)
            WHEN 'SOVEREIGN' THEN CASE WHEN (SELECT count(*) FROM arena_teams o WHERE o.rating > t.rating) < 50 THEN 4 ELSE 3 END
            WHEN 'DIAMOND' THEN 3 WHEN 'GOLD' THEN 2 WHEN 'SILVER' THEN 1 ELSE 0 END
          FROM arena_teams t WHERE t.player_id = p_id), 0)
$$;

-- What a pick item can be: hero keys (Legendary 3 / Sovereign 4) or family keys
CREATE OR REPLACE FUNCTION cf_arena_options(p_key text) RETURNS text[] LANGUAGE sql STABLE AS $$
  SELECT CASE p_key
    WHEN 'PICK_LEG' THEN (SELECT array_agg(key ORDER BY sort) FROM hero_defs WHERE rarity = 3)
    WHEN 'PICK_SOV' THEN (SELECT array_agg(key ORDER BY sort) FROM hero_defs WHERE rarity = 4)
    WHEN 'PICK_FAM' THEN ARRAY['HIDE', 'SILVER', 'FEATHER', 'ORE', 'RUNE']
  END
$$;

CREATE OR REPLACE FUNCTION cf_arena_shop_counts(p players) RETURNS jsonb LANGUAGE sql STABLE AS $$
  SELECT jsonb_build_object(
    'd', cf_today()::text, 'w', cf_hero_shop_week(),
    'bd', CASE WHEN p.arena_shop->>'d' = cf_today()::text THEN coalesce(p.arena_shop->'bd', '{}'::jsonb) ELSE '{}'::jsonb END,
    'bw', CASE WHEN p.arena_shop->>'w' = cf_hero_shop_week() THEN coalesce(p.arena_shop->'bw', '{}'::jsonb) ELSE '{}'::jsonb END)
$$;

CREATE OR REPLACE FUNCTION cf_arena_bought(p players, c jsonb, p_key text, p_period text) RETURNS int LANGUAGE sql STABLE AS $$
  SELECT CASE p_period
    WHEN 'D' THEN coalesce((c->'bd'->>p_key)::int, 0)
    WHEN 'W' THEN coalesce((c->'bw'->>p_key)::int, 0)
    ELSE CASE p_key WHEN 'TITLE_GLADIATOR' THEN (CASE WHEN 'GLADIATOR' = ANY (coalesce(p.titles, '{}')) THEN 1 ELSE 0 END)
                    WHEN 'FRAME_GLADIATOR' THEN (CASE WHEN 'GLADIATOR_RING' = ANY (coalesce(p.frames, '{}')) THEN 1 ELSE 0 END)
                    ELSE 0 END
  END
$$;

CREATE OR REPLACE FUNCTION arena_store() RETURNS jsonb
LANGUAGE plpgsql STABLE SECURITY DEFINER SET search_path = public AS $$
DECLARE p players; c jsonb; lvl int; items jsonb;
BEGIN
  SELECT * INTO p FROM players WHERE id = auth.uid();
  IF NOT FOUND THEN RAISE EXCEPTION 'Not signed in.'; END IF;
  c := cf_arena_shop_counts(p); lvl := cf_arena_tier_level(p.id);
  SELECT coalesce(jsonb_agg(jsonb_build_object('key', s.key, 'label', s.label, 'qty', s.qty, 'price', s.price, 'limit', s.lim,
           'period', s.period, 'tier', s.tier, 'left', s.lim - cf_arena_bought(p, c, s.key, s.period),
           'locked', CASE WHEN lvl < s.tier THEN 'Needs ' || (ARRAY['Bronze', 'Silver', 'Gold', 'Diamond', 'Sovereign'])[s.tier + 1] || ' tier' END,
           'options', to_jsonb(cf_arena_options(s.key)))), '[]')
    INTO items FROM cf_arena_stock() s;
  RETURN jsonb_build_object('coins', p.arena_coins, 'tier_level', lvl, 'items', items,
    'day_resets_in', extract(epoch FROM (date_trunc('day', now() AT TIME ZONE 'UTC') + interval '1 day') - now() AT TIME ZONE 'UTC')::int,
    'week_resets_in', extract(epoch FROM (date_trunc('week', now() AT TIME ZONE 'UTC') + interval '7 days') - now() AT TIME ZONE 'UTC')::int);
END $$;

CREATE OR REPLACE FUNCTION arena_store_buy(p_key text, p_qty int DEFAULT 1, p_pick text DEFAULT NULL) RETURNS jsonb
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE p players := cf_me_for_update(); k text := upper(coalesce(p_key, '')); q int := LEAST(GREATEST(coalesce(p_qty, 1), 1), 10);
        pick text := upper(nullif(trim(coalesce(p_pick, '')), '')); c jsonb; s record; done int; cost int; bucket text;
BEGIN
  SELECT * INTO s FROM cf_arena_stock() x WHERE x.key = k;
  IF NOT FOUND THEN RAISE EXCEPTION 'That isn''t sold in the Arena Store.'; END IF;
  IF cf_arena_tier_level(p.id) < s.tier THEN
    RAISE EXCEPTION 'That needs % tier in the Arena.', (ARRAY['Bronze', 'Silver', 'Gold', 'Diamond', 'Sovereign'])[s.tier + 1];
  END IF;
  IF cf_arena_options(k) IS NOT NULL AND (pick IS NULL OR NOT (pick = ANY (cf_arena_options(k)))) THEN
    RAISE EXCEPTION 'Pick which one you want first.';
  END IF;
  IF s.period = 'O' THEN q := 1; END IF;
  c := cf_arena_shop_counts(p);
  done := cf_arena_bought(p, c, k, s.period);
  IF done + q > s.lim THEN
    RAISE EXCEPTION '%', CASE s.period WHEN 'O' THEN 'You already own that.'
      ELSE format('Only %s left this %s.', GREATEST(s.lim - done, 0), CASE s.period WHEN 'D' THEN 'day' ELSE 'week' END) END;
  END IF;
  cost := s.price * q;
  IF p.arena_coins < cost THEN RAISE EXCEPTION 'That costs % Arena Coins (you have %).', cost, p.arena_coins; END IF;

  IF s.period <> 'O' THEN
    bucket := CASE s.period WHEN 'D' THEN 'bd' ELSE 'bw' END;
    c := jsonb_set(c, ARRAY[bucket, k], to_jsonb(done + q));
  END IF;
  UPDATE players SET arena_coins = arena_coins - cost, arena_shop = c WHERE id = p.id;
  CASE k
    WHEN 'MEDALS'    THEN PERFORM cf_give_hero_items(p.id, '{}'::jsonb, s.qty * q, 0);
    WHEN 'TOMES'     THEN PERFORM cf_give_hero_items(p.id, '{}'::jsonb, 0, s.qty * q);
    WHEN 'SPEED60'   THEN PERFORM cf_give_speedups(p.id, jsonb_build_object('60', s.qty * q));
    WHEN 'MAT_RARE'  THEN PERFORM cf_give_materials(p.id, jsonb_build_object('2', s.qty * q));
    WHEN 'EPIC_MAT'  THEN PERFORM cf_give_materials(p.id, jsonb_build_object('3', s.qty * q));
    WHEN 'MAT_LEG'   THEN PERFORM cf_give_materials(p.id, jsonb_build_object('4', s.qty * q));
    WHEN 'PICK_FAM'  THEN PERFORM cf_give_materials(p.id, jsonb_build_object(pick, s.qty * q));
    WHEN 'LEG_SHARD' THEN FOR i IN 1..q LOOP PERFORM cf_give_hero_items(p.id, jsonb_build_object(cf_random_hero(3), 1), 0, 0); END LOOP;
    WHEN 'PICK_LEG', 'PICK_SOV' THEN PERFORM cf_give_hero_items(p.id, jsonb_build_object(pick, s.qty * q), 0, 0);
    WHEN 'TITLE_GLADIATOR' THEN UPDATE players SET titles = array_append(coalesce(titles, '{}'), 'GLADIATOR') WHERE id = p.id;
    WHEN 'FRAME_GLADIATOR' THEN UPDATE players SET frames = array_append(coalesce(frames, '{}'), 'GLADIATOR_RING') WHERE id = p.id;
  END CASE;
  RETURN arena_store();
END $$;

-- The old two buttons (older app builds): same items, same limits
CREATE OR REPLACE FUNCTION arena_shop_buy(p_item text) RETURNS jsonb
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
BEGIN
  IF upper(coalesce(p_item, '')) NOT IN ('LEG_SHARD', 'EPIC_MAT') THEN RAISE EXCEPTION 'Pick LEG_SHARD or EPIC_MAT.'; END IF;
  PERFORM arena_store_buy(p_item, 1, NULL);
  RETURN my_arena();
END $$;

REVOKE ALL ON FUNCTION cf_arena_stock(), cf_arena_tier_level(uuid), cf_arena_options(text), cf_arena_shop_counts(players),
  cf_arena_bought(players, jsonb, text, text) FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION arena_store(), arena_store_buy(text, int, text), arena_shop_buy(text) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION arena_store(), arena_store_buy(text, int, text), arena_shop_buy(text) TO authenticated;
