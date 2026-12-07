-- Part 197: the Hero Store, paid with Hero Badges.
-- Badges: every Tavern pull (Silver 1, Gold 10, Sovereign Ember 25) and spare shards traded in (shards past what a hero
-- needs for 5 stars: Rare 2, Epic 5, Legendary 15, Sovereign 40 a shard).
-- Stock: daily (medals, tomes, Silver keys), weekly (Gold and Ember keys), and 3 daily deals (a Rare, an Epic and a
-- Legendary hero's shards, picked per lord per day). Days are UTC (cf_today); weeks start Monday UTC.

ALTER TABLE players ADD COLUMN IF NOT EXISTS hero_badges int NOT NULL DEFAULT 0;
ALTER TABLE players ADD COLUMN IF NOT EXISTS hero_shop jsonb NOT NULL DEFAULT '{}'::jsonb;   -- {"d": day, "w": week, "bd": {key: n}, "bw": {key: n}}

CREATE OR REPLACE FUNCTION cf_hero_shop_week() RETURNS text LANGUAGE sql STABLE AS $$
  SELECT to_char(date_trunc('week', now() AT TIME ZONE 'UTC'), 'YYYY-MM-DD')
$$;

-- The fixed stock: key, what, how many, price in badges, limit, period (D or W)
CREATE OR REPLACE FUNCTION cf_hero_shop_stock() RETURNS TABLE (key text, label text, qty int, price int, lim int, period text)
LANGUAGE sql IMMUTABLE AS $$
  VALUES ('MEDALS',     'Skill Medals',  200, 20,  5, 'D'),
         ('TOMES',      'XP Tomes',       20, 15,  5, 'D'),
         ('SILVER_KEY', 'Silver Key',      1,  8,  5, 'D'),
         ('GOLD_KEY',   'Gold Key',        1, 100, 3, 'W'),
         ('EMBER_KEY',  'Ember Key',       1, 250, 1, 'W')
$$;

-- Today's deal in a slot (1 Rare, 2 Epic, 3 Legendary): the same hero all day for one lord, different for each lord
CREATE OR REPLACE FUNCTION cf_hero_shop_deal(p_id uuid, p_slot int) RETURNS TABLE (key text, hero text, rarity int, shards int, price int)
LANGUAGE sql STABLE AS $$
  SELECT 'DEAL' || p_slot, d.key, d.rarity,
         (ARRAY[10, 5, 2])[p_slot], (ARRAY[30, 60, 150])[p_slot]
    FROM hero_defs d
   WHERE d.rarity = p_slot
   ORDER BY md5(p_id::text || cf_today()::text || p_slot::text || d.key)
   LIMIT 1
$$;

-- Shards past what each hero needs to reach 5 stars, and what they trade for
CREATE OR REPLACE FUNCTION cf_hero_spare(p_id uuid) RETURNS TABLE (hero text, spare int, badges int)
LANGUAGE sql STABLE AS $$
  SELECT h.hero_key, s.spare, s.spare * (ARRAY[2, 5, 15, 40])[LEAST(GREATEST(d.rarity, 1), 4)]
    FROM player_heroes h JOIN hero_defs d ON d.key = h.hero_key
    CROSS JOIN LATERAL (SELECT GREATEST(h.shards - coalesce((SELECT sum(cf_hero_star_cost(d.rarity, st))
                                         FROM generate_series(h.stars + 1, 5) st), 0), 0)::int AS spare) s
   WHERE h.player_id = p_id AND s.spare > 0
$$;

-- This lord's counters, reset when the day / week has turned
CREATE OR REPLACE FUNCTION cf_hero_shop_counts(p players) RETURNS jsonb LANGUAGE sql STABLE AS $$
  SELECT jsonb_build_object(
    'd', cf_today()::text, 'w', cf_hero_shop_week(),
    'bd', CASE WHEN p.hero_shop->>'d' = cf_today()::text THEN coalesce(p.hero_shop->'bd', '{}'::jsonb) ELSE '{}'::jsonb END,
    'bw', CASE WHEN p.hero_shop->>'w' = cf_hero_shop_week() THEN coalesce(p.hero_shop->'bw', '{}'::jsonb) ELSE '{}'::jsonb END)
$$;

CREATE OR REPLACE FUNCTION hero_shop() RETURNS jsonb
LANGUAGE plpgsql STABLE SECURITY DEFINER SET search_path = public AS $$
DECLARE p players; c jsonb; items jsonb; deals jsonb; spare jsonb;
BEGIN
  SELECT * INTO p FROM players WHERE id = auth.uid();
  IF NOT FOUND THEN RAISE EXCEPTION 'Not signed in.'; END IF;
  c := cf_hero_shop_counts(p);
  SELECT coalesce(jsonb_agg(jsonb_build_object('key', s.key, 'label', s.label, 'qty', s.qty, 'price', s.price,
           'limit', s.lim, 'period', s.period,
           'left', s.lim - coalesce((c -> CASE s.period WHEN 'D' THEN 'bd' ELSE 'bw' END ->> s.key)::int, 0),
           'locked', CASE WHEN s.key = 'EMBER_KEY' AND NOT cf_ember_open(p) THEN 'Opens with the Sovereign Ember banner' END)), '[]')
    INTO items FROM cf_hero_shop_stock() s;
  SELECT coalesce(jsonb_agg(jsonb_build_object('key', d.key, 'hero', d.hero, 'rarity', d.rarity, 'shards', d.shards,
           'price', d.price, 'left', 1 - coalesce((c -> 'bd' ->> d.key)::int, 0)) ORDER BY d.key), '[]')
    INTO deals FROM generate_series(1, 3) sl CROSS JOIN LATERAL cf_hero_shop_deal(p.id, sl) d;
  SELECT coalesce(jsonb_agg(jsonb_build_object('hero', x.hero, 'spare', x.spare, 'badges', x.badges) ORDER BY x.badges DESC), '[]')
    INTO spare FROM cf_hero_spare(p.id) x;
  RETURN jsonb_build_object('badges', p.hero_badges, 'items', items, 'deals', deals, 'spare', spare,
    'day_resets_in', extract(epoch FROM (date_trunc('day', now() AT TIME ZONE 'UTC') + interval '1 day') - now() AT TIME ZONE 'UTC')::int,
    'week_resets_in', extract(epoch FROM (date_trunc('week', now() AT TIME ZONE 'UTC') + interval '7 days') - now() AT TIME ZONE 'UTC')::int);
END $$;

CREATE OR REPLACE FUNCTION buy_hero_shop(p_key text, p_qty int DEFAULT 1) RETURNS jsonb
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE p players := cf_me_for_update(); k text := upper(coalesce(p_key, '')); q int := LEAST(GREATEST(coalesce(p_qty, 1), 1), 50);
        c jsonb; s record; d record; bucket text; done int; cost int;
BEGIN
  c := cf_hero_shop_counts(p);
  IF k LIKE 'DEAL_' THEN
    SELECT * INTO d FROM cf_hero_shop_deal(p.id, substr(k, 5)::int);
    IF NOT FOUND THEN RAISE EXCEPTION 'That deal isn''t in the store today.'; END IF;
    q := 1; bucket := 'bd'; cost := d.price;
    done := coalesce((c -> 'bd' ->> k)::int, 0);
    IF done >= 1 THEN RAISE EXCEPTION 'You already bought today''s deal. New deals at midnight UTC.'; END IF;
  ELSE
    SELECT * INTO s FROM cf_hero_shop_stock() x WHERE x.key = k;
    IF NOT FOUND THEN RAISE EXCEPTION 'That isn''t sold in the Hero Store.'; END IF;
    IF k = 'EMBER_KEY' AND NOT cf_ember_open(p) THEN RAISE EXCEPTION 'Ember Keys open with the Sovereign Ember banner (realm day 21, Castle 20).'; END IF;
    bucket := CASE s.period WHEN 'D' THEN 'bd' ELSE 'bw' END;
    done := coalesce((c -> bucket ->> k)::int, 0);
    IF done + q > s.lim THEN
      RAISE EXCEPTION 'Only % left this %.', GREATEST(s.lim - done, 0), CASE s.period WHEN 'D' THEN 'day' ELSE 'week' END;
    END IF;
    cost := s.price * q;
  END IF;
  IF p.hero_badges < cost THEN RAISE EXCEPTION 'That costs % Hero Badges (you have %).', cost, p.hero_badges; END IF;

  c := jsonb_set(c, ARRAY[bucket, k], to_jsonb(done + q));
  UPDATE players SET hero_badges = hero_badges - cost, hero_shop = c WHERE id = p.id;
  IF k LIKE 'DEAL_' THEN
    PERFORM cf_give_hero_items(p.id, jsonb_build_object(d.hero, d.shards), 0, 0);
  ELSIF k = 'MEDALS' THEN PERFORM cf_give_hero_items(p.id, '{}'::jsonb, s.qty * q, 0);
  ELSIF k = 'TOMES' THEN PERFORM cf_give_hero_items(p.id, '{}'::jsonb, 0, s.qty * q);
  ELSIF k = 'SILVER_KEY' THEN UPDATE players SET silver_keys = silver_keys + q WHERE id = p.id;
  ELSIF k = 'GOLD_KEY' THEN UPDATE players SET gold_keys = gold_keys + q WHERE id = p.id;
  ELSIF k = 'EMBER_KEY' THEN UPDATE players SET ember_keys = ember_keys + q WHERE id = p.id;
  END IF;
  RETURN hero_shop();
END $$;

-- Trade every spare shard (past 5 stars' worth) for badges
CREATE OR REPLACE FUNCTION trade_spare_shards() RETURNS jsonb
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE p players := cf_me_for_update(); x record; total int := 0;
BEGIN
  FOR x IN SELECT * FROM cf_hero_spare(p.id) LOOP
    UPDATE player_heroes SET shards = shards - x.spare WHERE player_id = p.id AND hero_key = x.hero;
    total := total + x.badges;
  END LOOP;
  IF total = 0 THEN RAISE EXCEPTION 'No spare shards yet: a hero''s shards count as spare once it has enough for 5 stars.'; END IF;
  UPDATE players SET hero_badges = hero_badges + total WHERE id = p.id;
  RETURN hero_shop() || jsonb_build_object('traded', total);
END $$;

-- Tavern pulls earn badges (patches the live tavern_summon)
DO $patch$
DECLARE src text := pg_get_functiondef('tavern_summon(text, int)'::regprocedure); out text;
BEGIN
  IF src LIKE '%hero_badges%' THEN RETURN; END IF;
  out := replace(src, 'PERFORM cf_emit(me.id, ''SUMMON'', n);',
    'UPDATE players SET hero_badges = hero_badges + n * CASE bn WHEN ''SILVER'' THEN 1 WHEN ''GOLD'' THEN 10 ELSE 25 END WHERE id = me.id;  -- part 197
  PERFORM cf_emit(me.id, ''SUMMON'', n);');
  out := replace(out, 'RETURN jsonb_build_object(''paid'', paid,',
    'RETURN jsonb_build_object(''badges'', n * CASE bn WHEN ''SILVER'' THEN 1 WHEN ''GOLD'' THEN 10 ELSE 25 END, ''paid'', paid,');
  IF out = src OR out NOT LIKE '%hero_badges%' OR out NOT LIKE '%''badges''%' THEN
    RAISE EXCEPTION 'tavern_summon has changed; patch it by hand';
  END IF;
  EXECUTE out;
END $patch$;

REVOKE ALL ON FUNCTION cf_hero_shop_week(), cf_hero_shop_stock(), cf_hero_shop_deal(uuid, int), cf_hero_spare(uuid),
  cf_hero_shop_counts(players) FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION hero_shop(), buy_hero_shop(text, int), trade_spare_shards() FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION hero_shop(), buy_hero_shop(text, int), trade_spare_shards() TO authenticated;
