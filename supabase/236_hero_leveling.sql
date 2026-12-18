-- Part 251: heroes level on their own, grow stronger with every level, and get bigger XP items.
--   1. Hero levels no longer stop at the Lord's level. A hero levels up to its rarity's max (Rare 40, others 50) from
--      the XP its battles give and from XP items, whatever the Lord's level is.
--   2. Every level adds ATK / DEF / HP for the hero's classes (its skill classes), on top of what level already did
--      to the skill 2 stat and passives: Rare +0.10%, Epic +0.12%, Legendary +0.16%, Sovereign +0.20% a level
--      (Rare +4% at Lv 40, Epic +6%, Legendary +8%, Sovereign +10% at Lv 50). It counts from Lv 1, needs no skill
--      or star, and flows through cf_hero_stats' passive, so battles, the Arena and the Expedition all see it.
--   3. Two new hero XP items beside the XP Tome (1,000 XP): the Greater XP Tome (10,000 XP) and the Royal XP Tome
--      (100,000 XP). They drop from monsters Lv 11+ and rally bosses, and sell in the Hero Store and Arena Store.
--      use_hero_xp_item(hero, item, count) feeds any of the three; use_hero_tomes stays for older app builds.
-- Run after part 235.

ALTER TABLE players ADD COLUMN IF NOT EXISTS hero_tomes_g int NOT NULL DEFAULT 0;
ALTER TABLE players ADD COLUMN IF NOT EXISTS hero_tomes_r int NOT NULL DEFAULT 0;

-- ---------------------------------------------------------------- XP items
CREATE OR REPLACE FUNCTION cf_hero_tome_xp(p_item text) RETURNS bigint LANGUAGE sql IMMUTABLE AS $$
  SELECT CASE upper(coalesce(p_item, '')) WHEN 'TOMES' THEN 1000 WHEN 'TOMES_G' THEN 10000 WHEN 'TOMES_R' THEN 100000 END::bigint
$$;

CREATE OR REPLACE FUNCTION cf_give_hero_tomes(p_id uuid, p_item text, p_qty int) RETURNS void
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
BEGIN
  IF coalesce(p_qty, 0) <= 0 THEN RETURN; END IF;
  CASE upper(p_item)
    WHEN 'TOMES'   THEN UPDATE players SET hero_tomes   = hero_tomes   + p_qty WHERE id = p_id;
    WHEN 'TOMES_G' THEN UPDATE players SET hero_tomes_g = hero_tomes_g + p_qty WHERE id = p_id;
    WHEN 'TOMES_R' THEN UPDATE players SET hero_tomes_r = hero_tomes_r + p_qty WHERE id = p_id;
  END CASE;
END $$;

-- ---------------------------------------------------------------- 1. hero levels without the Lord cap
CREATE OR REPLACE FUNCTION cf_give_hero_xp(p_id uuid, p_xp bigint) RETURNS void
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE p players; rec record; cap int; nx bigint; nl int;
BEGIN
  IF coalesce(p_xp, 0) <= 0 THEN RETURN; END IF;
  SELECT * INTO p FROM players WHERE id = p_id;
  IF NOT FOUND THEN RETURN; END IF;
  FOR rec IN SELECT h.hero_key, h.xp, d.rarity FROM player_heroes h JOIN hero_defs d ON d.key = h.hero_key
              WHERE h.player_id = p_id AND h.stars >= 1 AND h.hero_key = ANY (p.march_heroes[1:cf_hero_slots(p.keep_level)]) LOOP
    cap := cf_hero_max_level(rec.rarity);   -- part 251: the Lord's level no longer caps heroes
    nx := LEAST(rec.xp + p_xp, cf_hero_xp_for(cap));
    SELECT max(l) INTO nl FROM generate_series(1, cap) l WHERE cf_hero_xp_for(l) <= nx;
    UPDATE player_heroes SET xp = nx, level = GREATEST(nl, 1) WHERE player_id = p_id AND hero_key = rec.hero_key;
  END LOOP;
END $$;

-- Feed [p_count] of one XP item to a hero (stops at the hero's max level, never wastes a whole item)
CREATE OR REPLACE FUNCTION use_hero_xp_item(p_hero text, p_item text, p_count int) RETURNS jsonb
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE me players := cf_me_for_update(); it text := upper(coalesce(p_item, 'TOMES')); each bigint := cf_hero_tome_xp(p_item);
        h player_heroes; d hero_defs; cap int; need bigint; have int; n int; nx bigint; nl int;
BEGIN
  IF each IS NULL THEN RAISE EXCEPTION 'That isn''t a hero XP item.'; END IF;
  SELECT * INTO d FROM hero_defs WHERE key = p_hero;
  SELECT * INTO h FROM player_heroes WHERE player_id = me.id AND hero_key = p_hero FOR UPDATE;
  IF NOT FOUND OR h.stars < 1 THEN RAISE EXCEPTION 'Summon the hero first.'; END IF;
  cap := cf_hero_max_level(d.rarity);
  need := cf_hero_xp_for(cap) - h.xp;
  IF need <= 0 THEN RAISE EXCEPTION '% is already at max level (%).', d.name, cap; END IF;
  have := CASE it WHEN 'TOMES' THEN me.hero_tomes WHEN 'TOMES_G' THEN me.hero_tomes_g ELSE me.hero_tomes_r END;
  n := LEAST(GREATEST(coalesce(p_count, 1), 1), have, ceil(need::numeric / each)::int);
  IF n <= 0 THEN RAISE EXCEPTION 'None of those left. Hunt monsters, rally bosses or visit the Hero Store for more.'; END IF;
  nx := LEAST(h.xp + n * each, cf_hero_xp_for(cap));
  SELECT max(l) INTO nl FROM generate_series(1, cap) l WHERE cf_hero_xp_for(l) <= nx;
  UPDATE player_heroes SET xp = nx, level = nl WHERE player_id = me.id AND hero_key = p_hero;
  CASE it
    WHEN 'TOMES'   THEN UPDATE players SET hero_tomes   = hero_tomes   - n WHERE id = me.id;
    WHEN 'TOMES_G' THEN UPDATE players SET hero_tomes_g = hero_tomes_g - n WHERE id = me.id;
    ELSE                UPDATE players SET hero_tomes_r = hero_tomes_r - n WHERE id = me.id;
  END CASE;
  PERFORM cf_duel_add(me.id, 'TOMES', n * each / 1000);   -- Duel counts XP Tome worth
  UPDATE players SET power = power WHERE id = me.id;
  RETURN my_heroes();
END $$;

CREATE OR REPLACE FUNCTION use_hero_tomes(p_hero text, p_count int) RETURNS jsonb
LANGUAGE sql SECURITY DEFINER SET search_path = public AS $$
  SELECT use_hero_xp_item(p_hero, 'TOMES', p_count)
$$;

-- ---------------------------------------------------------------- 2. stronger every level
CREATE OR REPLACE FUNCTION cf_hero_level_bonus(h player_heroes, d hero_defs) RETURNS jsonb LANGUAGE sql IMMUTABLE AS $$
  SELECT CASE WHEN h.stars < 1 THEN '{}'::jsonb ELSE coalesce((
    SELECT jsonb_object_agg(s || '_' || c, round(LEAST(h.level, cf_hero_max_level(d.rarity)) * (ARRAY[0.10, 0.12, 0.16, 0.20])[d.rarity], 2))
      FROM unnest(CASE WHEN cardinality(d.skill_classes) > 0 THEN d.skill_classes ELSE ARRAY[d.class] END) c, unnest(ARRAY['atk', 'def', 'hp']) s
     WHERE c IN ('infantry', 'cavalry', 'archers', 'mages', 'siege')), '{}'::jsonb) END
$$;

DO $patch$
DECLARE src text := pg_get_functiondef('cf_hero_stats(player_heroes, hero_defs)'::regprocedure); out text;
BEGIN
  IF src LIKE '%cf_hero_level_bonus%' THEN RETURN; END IF;
  out := replace(src, 'pas := cf_stats_add(pas, cf_hero_talent_effects(h));   -- part 199: talents',
    'pas := cf_stats_add(pas, cf_hero_talent_effects(h));   -- part 199: talents
  pas := cf_stats_add(pas, cf_hero_level_bonus(h, d));     -- part 251: every level adds class ATK / DEF / HP');
  IF out = src THEN RAISE EXCEPTION 'cf_hero_stats has changed; patch it by hand'; END IF;
  EXECUTE out;
END $patch$;

-- ---------------------------------------------------------------- my_heroes shows the new items
DO $patch$
DECLARE src text := pg_get_functiondef('my_heroes()'::regprocedure); out text;
BEGIN
  IF src LIKE '%tomes_g%' THEN RETURN; END IF;
  out := replace(src, '''tomes'', p.hero_tomes,',
    '''tomes'', p.hero_tomes, ''tomes_g'', p.hero_tomes_g, ''tomes_r'', p.hero_tomes_r, ''lord_cap'', false,');
  IF out = src THEN RAISE EXCEPTION 'my_heroes has changed; patch it by hand'; END IF;
  EXECUTE out;
END $patch$;

-- ---------------------------------------------------------------- 3. drops
CREATE OR REPLACE FUNCTION cf_loot_label(p_item text) RETURNS text LANGUAGE sql IMMUTABLE AS $$
  SELECT CASE
    WHEN p_item = 'CRATE_FT' THEN 'Food & Wood crates'
    WHEN p_item LIKE 'CRATE_%' THEN initcap(lower(replace(substr(p_item, 7), 'TIMBER', 'WOOD'))) || ' crates'
    WHEN p_item = 'XP' THEN 'Lord & hero XP'
    WHEN p_item LIKE 'SPEEDUP_%' THEN substr(p_item, 9) || 'm Speed-up'
    WHEN p_item LIKE 'MAT_%' THEN (ARRAY['Common', 'Rare', 'Epic', 'Legendary', 'Sovereign'])[substr(p_item, 5)::int] || ' material'
    WHEN p_item = 'FAM_HIDE' THEN 'Beast Hide'
    WHEN p_item = 'FAM_SILVER' THEN 'Stolen Silver'
    WHEN p_item = 'FAM_FEATHER' THEN 'Harpy Feather'
    WHEN p_item = 'FAM_ORE' THEN 'Golem Ore'
    WHEN p_item = 'FAM_RUNE' THEN 'Outpost Rune'
    WHEN p_item = 'FAM' THEN 'Family material'
    WHEN p_item = 'FAM_ANY' THEN 'Random family material'
    WHEN p_item = 'SIGIL' THEN 'Sovereign Sigil'
    WHEN p_item = 'MEDALS' THEN 'Hero medals'
    WHEN p_item = 'TOMES' THEN 'Hero tomes'
    WHEN p_item = 'TOMES_G' THEN 'Greater XP Tomes'
    WHEN p_item = 'TOMES_R' THEN 'Royal XP Tomes'
    WHEN p_item LIKE 'SHARD_%' THEN (ARRAY['Rare', 'Epic', 'Legendary', 'Sovereign'])[substr(p_item, 7)::int] || ' hero shard'
    WHEN p_item = 'GEMS' THEN 'Gems'
    WHEN p_item LIKE 'GEAR_%' THEN (ARRAY['Common', 'Rare', 'Epic', 'Legendary', 'Sovereign'])[substr(p_item, 6)::int] || ' gear piece'
    ELSE p_item END
$$;

DO $patch$
DECLARE src text := pg_get_functiondef('cf_loot_grant(uuid, text, int, text, jsonb)'::regprocedure); out text;
BEGIN
  IF src LIKE '%TOMES_G%' THEN RETURN; END IF;
  out := replace(src, 'ELSIF it = ''MEDALS'' OR it = ''TOMES'' THEN',
    'ELSIF it IN (''TOMES_G'', ''TOMES_R'') THEN   -- part 251
    PERFORM cf_give_hero_tomes(p_id, it, p_qty);
    k := lower(it);
    acc := acc || jsonb_build_object(''hero'', coalesce(acc->''hero'', ''{}''::jsonb) || jsonb_build_object(k, coalesce((acc->''hero''->>k)::int, 0) + p_qty));
  ELSIF it = ''MEDALS'' OR it = ''TOMES'' THEN');
  IF out = src THEN RAISE EXCEPTION 'cf_loot_grant has changed; patch it by hand'; END IF;
  EXECUTE out;
END $patch$;

DELETE FROM loot_tables WHERE item IN ('TOMES_G', 'TOMES_R');
INSERT INTO loot_tables (source, lv_min, lv_max, item, qty_lo, qty_hi, chance, rarity, pity, note) VALUES
  ('MONSTER',  11, 20, 'TOMES_G', 1, 1, 0.20, 2, 8,    'part 251'),
  ('MONSTER',  21, 25, 'TOMES_G', 1, 2, 0.30, 2, 6,    'part 251'),
  ('MONSTER',  21, 25, 'TOMES_R', 1, 1, 0.02, 4, NULL, 'part 251'),
  ('BOSS',      1,  5, 'TOMES_G', 1, 5, 1,    2, NULL, 'part 251'),
  ('BOSS',      3,  5, 'TOMES_R', 1, 1, 0.15, 4, 6,    'part 251'),
  ('BOSS_MVP',  4,  5, 'TOMES_R', 1, 1, 1,    4, NULL, 'part 251');

-- ---------------------------------------------------------------- 3. stores
CREATE OR REPLACE FUNCTION cf_hero_shop_stock() RETURNS TABLE (key text, label text, qty int, price int, lim int, period text)
LANGUAGE sql IMMUTABLE AS $$
  VALUES ('MEDALS',     'Skill Medals',      200, 20,  5, 'D'),
         ('TOMES',      'XP Tomes',           20, 15,  5, 'D'),
         ('TOMES_G',    'Greater XP Tomes',    3, 25,  3, 'D'),   -- part 251
         ('TOMES_R',    'Royal XP Tome',       1, 90,  2, 'W'),   -- part 251
         ('SILVER_KEY', 'Silver Key',          1,  8,  5, 'D'),
         ('INSIGHT',    'Insight Scrolls',     5, 25,  3, 'D'),
         ('GOLD_KEY',   'Gold Key',            1, 100, 3, 'W'),
         ('EMBER_KEY',  'Ember Key',           1, 250, 1, 'W')
$$;

CREATE OR REPLACE FUNCTION cf_arena_stock() RETURNS TABLE (key text, label text, qty int, price int, lim int, period text, tier int)
LANGUAGE sql IMMUTABLE AS $$
  VALUES ('MEDALS',    'Skill Medals',                300,  100, 3, 'D', 0),
         ('TOMES',     'XP Tomes',                     30,  100, 3, 'D', 0),
         ('TOMES_G',   'Greater XP Tomes',              4,  150, 2, 'D', 1),   -- part 251
         ('TOMES_R',   'Royal XP Tome',                 1,  600, 2, 'W', 2),   -- part 251
         ('SPEED60',   '60-min Speed-ups',              2,  150, 2, 'D', 0),
         ('MAT_RARE',  'Rare forge materials',          2,  200, 2, 'D', 1),
         ('INSIGHT',   'Insight Scrolls',              10,  250, 3, 'W', 0),
         ('LEG_SHARD', 'Random Legendary shard',        1,  500, 5, 'W', 1),
         ('PICK_FAM',  'Family materials (your pick)',  3,  300, 3, 'W', 1),
         ('EPIC_MAT',  'Epic forge material',           1,  500, 3, 'W', 2),
         ('PICK_LEG',  'Legendary shard (your pick)',   1,  800, 5, 'W', 2),
         ('MAT_LEG',   'Legendary forge material',      1, 1500, 1, 'W', 3),
         ('PICK_SOV',  'Sovereign shard (your pick)',   1, 2000, 2, 'W', 3),
         ('TITLE_GLADIATOR', 'Gladiator title',         1, 5000, 1, 'O', 2),
         ('FRAME_GLADIATOR', 'Gladiator''s Ring frame', 1, 8000, 1, 'O', 3)
$$;

DO $patch$
DECLARE src text; out text;
BEGIN
  src := pg_get_functiondef('buy_hero_shop(text, int)'::regprocedure);
  IF src NOT LIKE '%TOMES_G%' THEN
    out := replace(src, 'ELSIF k = ''TOMES'' THEN PERFORM cf_give_hero_items(p.id, ''{}''::jsonb, 0, s.qty * q);',
      'ELSIF k = ''TOMES'' THEN PERFORM cf_give_hero_items(p.id, ''{}''::jsonb, 0, s.qty * q);
  ELSIF k IN (''TOMES_G'', ''TOMES_R'') THEN PERFORM cf_give_hero_tomes(p.id, k, s.qty * q);   -- part 251');
    IF out = src THEN RAISE EXCEPTION 'buy_hero_shop has changed; patch it by hand'; END IF;
    EXECUTE out;
  END IF;
  src := pg_get_functiondef('arena_store_buy(text, int, text)'::regprocedure);
  IF src NOT LIKE '%TOMES_G%' THEN
    out := replace(src, 'WHEN ''MEDALS''    THEN',
      'WHEN ''TOMES_G'', ''TOMES_R'' THEN PERFORM cf_give_hero_tomes(p.id, k, s.qty * q);   -- part 251
    WHEN ''MEDALS''    THEN');
    IF out = src THEN RAISE EXCEPTION 'arena_store_buy has changed; patch it by hand'; END IF;
    EXECUTE out;
  END IF;
END $patch$;

REVOKE ALL ON FUNCTION cf_hero_tome_xp(text), cf_give_hero_tomes(uuid, text, int), cf_hero_level_bonus(player_heroes, hero_defs)
  FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION use_hero_xp_item(text, text, int) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION use_hero_xp_item(text, text, int), use_hero_tomes(text, int) TO authenticated;
