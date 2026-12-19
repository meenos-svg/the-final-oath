-- Part 253: the story runs to the end game.
--
-- Main Quests: 30 chapters instead of 15. Chapters 16-30 take you from Castle 19 to a maxed Castle 25 (T4 troops,
-- Lord 50, Legendary and Sovereign gear, 5-star heroes, 25M power) and every chapter, old and new, now has a short
-- story page that tells the tale of the betrayed Order. Grand rewards every 3rd chapter (18, 21, 24, 27, 30).
-- Players who finished chapter 15 are already on chapter 16, so they pick up the new chapters straight away.
--
-- New task keys: LORD:n (Lord level), CAMPAIGN:n (Campaign stage cleared), RESLV:n (research levels learned),
-- HSTARS:<stars>:n (heroes at that many stars or more). GEAR labels now name Legendary (4) and Sovereign (5).
--
-- Campaign: 60 stages instead of 30. Stages 31-60 are six new acts that follow the betrayal all the way to the
-- Lord Chancellor; enemy power grows 14% a stage after stage 30 (stage 60 boss ~31.7M).
--
-- Run after part 252 (SQL 236).

-- ---------------------------------------------------------------- new task keys
DO $$
DECLARE d text; d2 text;
BEGIN
  d := pg_get_functiondef('cf_task_check(players,text)'::regprocedure);
  IF position('''RESLV''' IN d) = 0 THEN
    d2 := replace(d, 'ELSE have := 0; label := p_key;',
      'WHEN ''LORD'' THEN have := cf_lord_level(p.honor); label := ''Reach Lord Lv '' || need;
    WHEN ''CAMPAIGN'' THEN have := p.campaign_stage; label := ''Clear Campaign stage '' || need;
    WHEN ''RESLV'' THEN have := (SELECT coalesce(sum(LEAST(e.v::int, n.max_level)), 0) FROM jsonb_each_text(coalesce(p.research, ''{}''::jsonb)) e(k, v)
                               JOIN research_nodes n ON n.key = e.k);
      label := ''Learn '' || need || '' research levels'';
    WHEN ''HSTARS'' THEN have := (SELECT count(*) FROM player_heroes WHERE player_id = p.id AND stars >= a[2]::int);
      label := ''Raise '' || need || '' heroes to '' || a[2] || ''★'';
    ELSE have := 0; label := p_key;');
    IF d2 = d THEN RAISE EXCEPTION 'part 253: ELSE branch not found in cf_task_check'; END IF;
    d := d2;
    d2 := replace(d, 'WHEN ''3'' THEN ''Epic gear piece(s)'' ELSE ''gear'' END',
      'WHEN ''3'' THEN ''Epic gear piece(s)'' WHEN ''4'' THEN ''Legendary gear piece(s)'' WHEN ''5'' THEN ''Sovereign gear piece(s)'' ELSE ''gear'' END');
    IF d2 = d THEN RAISE EXCEPTION 'part 253: GEAR label not found in cf_task_check'; END IF;
    EXECUTE d2;
  END IF;
END $$;

-- ---------------------------------------------------------------- chapters 1-30
CREATE OR REPLACE FUNCTION cf_chapter_last() RETURNS int LANGUAGE sql IMMUTABLE AS $$ SELECT 30 $$;

CREATE OR REPLACE FUNCTION cf_chapter_tasks(p_ch int) RETURNS text[]
LANGUAGE sql IMMUTABLE AS $$
  SELECT CASE p_ch
    WHEN 1  THEN ARRAY['KEEP:2', 'BLD:BARRACKS:2', 'BLD:STABLES:2', 'BLD:WALL:2']
    WHEN 2  THEN ARRAY['KEEP:3', 'BLD:ARCHERY:2', 'BLD:SIEGE:2', 'BLD:MAGE_SPIRE:2', 'BLD:ACADEMY:2']
    WHEN 3  THEN ARRAY['KEEP:4', 'LIFE:TRAIN:500', 'CLASSES:20', 'BLD:WALL:4']
    WHEN 4  THEN ARRAY['KEEP:5', 'RES:SIGNAL_RUNNERS:1', 'SLOTS:2', 'ALLIANCE']
    WHEN 5  THEN ARRAY['KEEP:6', 'TIER:infantry:2', 'BLD:HOSPITAL:5', 'LIFE:HELP:5']
    WHEN 6  THEN ARRAY['KEEP:7', 'TIER:cavalry:2', 'BLD:WALL:7', 'LIFE:DONATE:5']
    WHEN 7  THEN ARRAY['KEEP:8', 'TIER:archers:2', 'TIER:siege:2', 'LIFE:MONSTER:10']
    WHEN 8  THEN ARRAY['KEEP:9', 'TIER:mages:2', 'TRAPT:2:50', 'MONLV:4']
    WHEN 9  THEN ARRAY['KEEP:10', 'MONLV:6', 'GEAR:1:2', 'LIFE:TRAIN:5000']
    WHEN 10 THEN ARRAY['KEEP:11', 'BLD:WATCHTOWER:10', 'LIFE:SCOUT:3', 'HEROES:3']
    WHEN 11 THEN ARRAY['KEEP:13', 'TIER:infantry:3', 'TIER:cavalry:3', 'LIFE:RALLY_BOSS:3']
    WHEN 12 THEN ARRAY['KEEP:14', 'LIFE:BOSS_WIN:1', 'BLD:WATCHTOWER:12', 'STARS:3']
    WHEN 13 THEN ARRAY['KEEP:16', 'TIER:archers:3', 'TIER:siege:3', 'SLOTS:3']
    WHEN 14 THEN ARRAY['KEEP:17', 'TIER:mages:3', 'SLOTS:4', 'GEAR:3:1']
    WHEN 15 THEN ARRAY['KEEP:18', 'POWER:500000', 'HEROLV:30', 'LIFE:BOSS_WIN:5']
    -- Act II: the reckoning (Castle 19 to 25)
    WHEN 16 THEN ARRAY['KEEP:19', 'LORD:26', 'CAMPAIGN:33', 'BLD:HOSPITAL:10']
    WHEN 17 THEN ARRAY['KEEP:20', 'POWER:3000000', 'GEAR:3:4', 'RESLV:210']
    WHEN 18 THEN ARRAY['MONLV:19', 'BLD:WALL:20', 'STARS:4', 'LIFE:BOSS_WIN:15']
    WHEN 19 THEN ARRAY['KEEP:21', 'TIER:infantry:4', 'LORD:30', 'CAMPAIGN:38']
    WHEN 20 THEN ARRAY['TIER:cavalry:4', 'BLD:HOSPITAL:15', 'LIFE:RALLY_BOSS:40', 'LIFE:MONSTER:300']
    WHEN 21 THEN ARRAY['KEEP:22', 'TIER:archers:4', 'TIER:siege:4', 'POWER:6000000']
    WHEN 22 THEN ARRAY['TIER:mages:4', 'GEAR:4:1', 'LORD:34', 'CAMPAIGN:43']
    WHEN 23 THEN ARRAY['KEEP:23', 'TRAPT:4:200', 'HEROLV:45', 'LIFE:TRAIN:250000']
    WHEN 24 THEN ARRAY['POWER:10000000', 'SLOTS:5', 'HSTARS:4:3', 'MONLV:22']
    WHEN 25 THEN ARRAY['KEEP:24', 'RESLV:320', 'GEAR:4:4', 'CAMPAIGN:48']
    WHEN 26 THEN ARRAY['LORD:40', 'STARS:5', 'HEROLV:50', 'LIFE:BOSS_WIN:40']
    WHEN 27 THEN ARRAY['KEEP:25', 'BLD:WALL:25', 'POWER:15000000', 'CAMPAIGN:53']
    WHEN 28 THEN ARRAY['GEAR:5:1', 'LORD:44', 'RESLV:420', 'MONLV:25']
    WHEN 29 THEN ARRAY['POWER:20000000', 'HSTARS:5:3', 'CAMPAIGN:58', 'GEAR:5:4']
    WHEN 30 THEN ARRAY['POWER:25000000', 'LORD:50', 'CAMPAIGN:60', 'GEAR:5:6'] END
$$;

CREATE OR REPLACE FUNCTION cf_chapter_title(p_ch int) RETURNS text
LANGUAGE sql IMMUTABLE AS $$
  SELECT (ARRAY['The Muster', 'Halls of War', 'First Blood', 'Messengers', 'Iron Ranks', 'Riders of the March', 'Bow and Engine',
    'Arcane Walls', 'The Hunt', 'Eyes on the Horizon', 'Heavy Steel', 'The Dreadfang', 'Siege Masters', 'Spellforged', 'Rise of a Sovereign',
    'Embers of the Order', 'The Oathbreakers'' Trail', 'The Hidden Chapterhouse', 'Steel of the Old Masters', 'The Chancellor''s Shadow',
    'Banners Raised Again', 'The Archmages'' Pact', 'Walls That Remember', 'The Kingdom Divided', 'Legends Reforged',
    'The Crown''s Champions', 'The Obsidian Citadel', 'Sovereign Steel', 'March on the Throne', 'The Final Oath'])[p_ch]
$$;

-- The story page shown above each chapter's quests.
CREATE OR REPLACE FUNCTION cf_chapter_story(p_ch int) RETURNS text
LANGUAGE sql IMMUTABLE AS $$
  SELECT (ARRAY[
    $t$The keep burns behind you. With the Grandmaster's sword on your back and a handful of survivors at your side, you claim a ruined outpost at the edge of the kingdom. Raise its walls and muster whoever will stand with you.$t$,
    $t$Refugees drift in from the burned villages: farmers, a blacksmith, an old bowman. Give them halls to train in. An order is more than one knight.$t$,
    $t$The King's outriders find your outpost sooner than you hoped. Your first recruits hold the wall, and for the first time since the fire, the betrayers bleed.$t$,
    $t$You cannot win this war alone. Send riders to the free lords and the hill clans. Some will turn you away. A few will answer.$t$,
    $t$The survivors are no longer a rabble. Drill them in the Order's old ways, shield to shield, and tend the wounded as the brothers once did.$t$,
    $t$Word spreads of a knight who still keeps the old oath. Horsemen ride in from the borderlands, and a banner flies over the march road again.$t$,
    $t$Hunters teach your archers, and a disgraced engineer offers you his siege engines. Out in the wilds, beasts grown fat on the war's dead stalk the roads.$t$,
    $t$A circle of hedge mages, hunted by the same crown that hunted you, begs for shelter. Their wards now guard your walls.$t$,
    $t$The beasts of the wilds grow bolder. Hunt them down, forge their hides and fangs into armour, and arm your growing host.$t$,
    $t$From your new watchtower you see the King's camps spreading across the realm. Scout them, and learn who gave the order to burn the keep.$t$,
    $t$Your knights and heavy foot now match the King's own. Ride with your alliance against the great beasts: every victory wins you friends.$t$,
    $t$A dragon-kin beast terrorises the free villages while the King does nothing. Bring it down with your allies, and the villages will remember whose banner saved them.$t$,
    $t$Your scouts bring back a name: the Lord Chancellor, who whispered the King into fearing the Order. His fortresses guard every road. Build the engines to break them.$t$,
    $t$Your mages master the deep arts and your smiths forge Epic steel. The Order is reborn in all but name.$t$,
    $t$Your citadel now rivals the King's own seat, and lords who once fled from you ask for your protection. The rebuilding is done. The reckoning begins.$t$,
    $t$In the ashes of the old keep you find the Grandmaster's journal. It tells of brothers who escaped the fire and hid across the realm. Carry the war past the old frontier and find them.$t$,
    $t$The journal also names the knights who opened the keep's gates to the King's riders. They wear the Chancellor's colours now. Follow their trail, and arm yourself for what waits at its end.$t$,
    $t$Behind a waterfall deep in the wilds, the last chapterhouse still stands. Its grey-haired brothers kneel to you as their new Grandmaster, and with them come relics the King never found.$t$,
    $t$The chapterhouse keeps the forging secrets of the Royal Guard, the knights who once shielded the Grandmaster himself. Raise them again.$t$,
    $t$The Chancellor's assassins strike at your allies in the night. Answer with fire: send your Dread Lancers against his hunting lodges and beast pens.$t$,
    $t$For the first time since the fire, the Order's banner flies openly over the kingdom's roads. Marksmen and siege masters return from exile to stand beneath it.$t$,
    $t$Long ago the Archmages of the high tower swore a pact with the Order. The Chancellor broke it. Win back their trust, and their fire is yours.$t$,
    $t$The Chancellor gathers a great host against your citadel. Fill your walls with the deadliest traps the Order ever drew up, and train an army to meet his.$t$,
    $t$Half the realm flies your banner, half the King's. The lords are choosing sides, and your strength decides which side they choose.$t$,
    $t$One by one, the Order's legendary weapons are reborn in your forges, and the lost knowledge of its archives fills your academy.$t$,
    $t$The King sends his champions against you, warriors of legend in their own right. Raise heroes of your own to meet them.$t$,
    $t$Your citadel is complete, its obsidian walls taller than the King's palace. The capital trembles, and the Chancellor shuts himself in the throne room.$t$,
    $t$The Grandmaster's last secret: steel fit for a sovereign. Forge it, and no knight of the crown will stand before you.$t$,
    $t$Your armies march on the capital. The King's last host and the Chancellor's sellswords stand between you and the throne.$t$,
    $t$The Chancellor's lies are laid bare before the court, and the Grandmaster's sword hangs once more in the hall of the Order. You swore to rebuild the Order and see justice done. The final oath is kept.$t$
  ])[p_ch]
$$;

-- Grand rewards every 3rd chapter; 100 Gems (250 from chapter 16) and crates for the others.
CREATE OR REPLACE FUNCTION cf_chapter_reward(p_ch int) RETURNS text
LANGUAGE sql IMMUTABLE AS $$
  SELECT CASE p_ch
    WHEN 3 THEN '10 Vaelen Thorne shards (Epic cavalry) + 300 Gems'
    WHEN 6 THEN '8h Peace Shield + Territory Teleport + 500 Gems'
    WHEN 9 THEN '10 Seraphina Hex shards (Epic mage) + 1,000 Gems'
    WHEN 12 THEN '10 Thane Kaelor shards (Legendary infantry) + 1,500 Gems'
    WHEN 15 THEN '15 Legendary shards + 24h Peace Shield + 2,500 Gems'
    WHEN 18 THEN '20 Legendary shards + 7-day Training Boost + 3,000 Gems'
    WHEN 21 THEN '10 Vulkan Ironmaw shards (Sovereign) + 3-day Peace Shield + 4,000 Gems'
    WHEN 24 THEN '25 Legendary shards + 7-day Production Boost + 5,000 Gems'
    WHEN 27 THEN '10 Empress Aurelia shards (Sovereign) + 7-day Training Boost + 6,000 Gems'
    WHEN 30 THEN '30 Sovereign shards + 3-day Peace Shield + 10,000 Gems'
    ELSE CASE WHEN p_ch > 15 THEN '250' ELSE '100' END || ' Gems + '
         || to_char(p_ch * CASE WHEN p_ch > 15 THEN 20000 ELSE 10000 END, 'FM999,999') || ' Food & Wood in crates' END
$$;

CREATE OR REPLACE FUNCTION cf_pay_chapter_grand(p_id uuid, ch int) RETURNS void
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE i int;
BEGIN
  CASE ch
    WHEN 3 THEN PERFORM cf_give_hero_items(p_id, '{"VAELEN": 10}', 0, 0); PERFORM cf_give_gems(p_id, 300);
    WHEN 6 THEN PERFORM cf_give_item(p_id, 'SHIELD_8H', 1); PERFORM cf_give_item(p_id, 'TELEPORT_TERRITORY', 1); PERFORM cf_give_gems(p_id, 500);
    WHEN 9 THEN PERFORM cf_give_hero_items(p_id, '{"SERAPHINA": 10}', 0, 0); PERFORM cf_give_gems(p_id, 1000);
    WHEN 12 THEN PERFORM cf_give_hero_items(p_id, '{"KAELOR": 10}', 0, 0); PERFORM cf_give_gems(p_id, 1500);
    WHEN 15 THEN
      FOR i IN 1..15 LOOP PERFORM cf_give_hero_items(p_id, jsonb_build_object(cf_random_hero(3), 1), 0, 0); END LOOP;
      PERFORM cf_give_item(p_id, 'SHIELD_24H', 1); PERFORM cf_give_gems(p_id, 2500);
    WHEN 18 THEN
      FOR i IN 1..20 LOOP PERFORM cf_give_hero_items(p_id, jsonb_build_object(cf_random_hero(3), 1), 0, 0); END LOOP;
      PERFORM cf_give_item(p_id, 'TRAIN_BOOST_7D', 1); PERFORM cf_give_gems(p_id, 3000);
    WHEN 21 THEN PERFORM cf_give_hero_items(p_id, '{"VULKAN": 10}', 0, 0); PERFORM cf_give_item(p_id, 'SHIELD_3D', 1); PERFORM cf_give_gems(p_id, 4000);
    WHEN 24 THEN
      FOR i IN 1..25 LOOP PERFORM cf_give_hero_items(p_id, jsonb_build_object(cf_random_hero(3), 1), 0, 0); END LOOP;
      PERFORM cf_give_item(p_id, 'PROD_BOOST_7D', 1); PERFORM cf_give_gems(p_id, 5000);
    WHEN 27 THEN PERFORM cf_give_hero_items(p_id, '{"AURELIA": 10}', 0, 0); PERFORM cf_give_item(p_id, 'TRAIN_BOOST_7D', 1); PERFORM cf_give_gems(p_id, 6000);
    WHEN 30 THEN
      FOR i IN 1..30 LOOP PERFORM cf_give_hero_items(p_id, jsonb_build_object(cf_random_hero(4), 1), 0, 0); END LOOP;
      PERFORM cf_give_item(p_id, 'SHIELD_3D', 1); PERFORM cf_give_gems(p_id, 10000);
    ELSE
      PERFORM cf_give_gems(p_id, CASE WHEN ch > 15 THEN 250 ELSE 100 END);
      PERFORM cf_give_crate_amount(p_id, 'food', ch * CASE WHEN ch > 15 THEN 20000 ELSE 10000 END);
      PERFORM cf_give_crate_amount(p_id, 'timber', ch * CASE WHEN ch > 15 THEN 20000 ELSE 10000 END);
  END CASE;
END $$;
REVOKE ALL ON FUNCTION cf_pay_chapter_grand(uuid, int) FROM PUBLIC, anon, authenticated;

CREATE OR REPLACE FUNCTION my_chapter() RETURNS jsonb
LANGUAGE plpgsql STABLE SECURITY DEFINER SET search_path TO 'public' AS $$
DECLARE p players; k text; c record; tasks jsonb := '[]'::jsonb; all_done boolean := true; i int := 0;
BEGIN
  SELECT * INTO p FROM players WHERE id = auth.uid();
  IF p.chapter > cf_chapter_last() THEN RETURN jsonb_build_object('chapter', cf_chapter_last() + 1, 'done', true); END IF;
  FOREACH k IN ARRAY cf_chapter_tasks(p.chapter) LOOP
    i := i + 1;
    c := cf_task_check(p, k);
    tasks := tasks || jsonb_build_object('key', k, 'label', c.label, 'have', LEAST(c.have, c.need), 'need', c.need, 'done', c.have >= c.need,
      'core', i = 1, 'claimed', coalesce(p.chapter_claimed, '[]'::jsonb) ? k, 'reward', cf_task_reward(p.chapter, i = 1));
    all_done := all_done AND c.have >= c.need;
  END LOOP;
  RETURN jsonb_build_object('chapter', p.chapter, 'title', cf_chapter_title(p.chapter), 'story', cf_chapter_story(p.chapter),
                            'reward', cf_chapter_reward(p.chapter), 'last', cf_chapter_last(), 'tasks', tasks, 'ready', all_done);
END $$;

CREATE OR REPLACE FUNCTION claim_chapter_task(p_key text) RETURNS jsonb LANGUAGE plpgsql SECURITY DEFINER SET search_path TO 'public' AS $$
DECLARE me players := cf_me_for_update(); c record; core boolean;
BEGIN
  IF me.chapter > cf_chapter_last() THEN RAISE EXCEPTION 'Every chapter is done.'; END IF;
  IF NOT (p_key = ANY (cf_chapter_tasks(me.chapter))) THEN RAISE EXCEPTION 'That quest is not in this chapter.'; END IF;
  IF coalesce(me.chapter_claimed, '[]'::jsonb) ? p_key THEN RAISE EXCEPTION 'Already claimed.'; END IF;
  c := cf_task_check(me, p_key);
  IF c.have < c.need THEN RAISE EXCEPTION 'Not yet: %.', c.label; END IF;
  core := p_key = (cf_chapter_tasks(me.chapter))[1];
  PERFORM cf_pay_reward(me.id, cf_task_reward(me.chapter, core));
  UPDATE players SET chapter_claimed = coalesce(chapter_claimed, '[]'::jsonb) || to_jsonb(p_key) WHERE id = me.id;
  RETURN my_chapter();
END $$;

CREATE OR REPLACE FUNCTION claim_chapter() RETURNS jsonb
LANGUAGE plpgsql SECURITY DEFINER SET search_path TO 'public' AS $$
DECLARE me players := cf_me_for_update(); ch int := me.chapter; k text; c record; i int;
BEGIN
  IF ch > cf_chapter_last() THEN RAISE EXCEPTION 'Every chapter is done.'; END IF;
  FOREACH k IN ARRAY cf_chapter_tasks(ch) LOOP
    c := cf_task_check(me, k);
    IF c.have < c.need THEN RAISE EXCEPTION 'Not yet: %.', c.label; END IF;
  END LOOP;
  PERFORM cf_pay_chapter_grand(me.id, ch);
  -- task rewards not claimed yet are paid too
  FOR i IN 1..array_length(cf_chapter_tasks(ch), 1) LOOP
    IF NOT (coalesce(me.chapter_claimed, '[]'::jsonb) ? (cf_chapter_tasks(ch))[i]) THEN PERFORM cf_pay_reward(me.id, cf_task_reward(ch, i = 1)); END IF;
  END LOOP;
  UPDATE players SET chapter = ch + 1, chapter_claimed = '[]'::jsonb WHERE id = me.id;
  UPDATE players SET power = power WHERE id = me.id;
  RETURN my_chapter();
END $$;
REVOKE ALL ON FUNCTION my_chapter(), claim_chapter(), claim_chapter_task(text) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION my_chapter(), claim_chapter(), claim_chapter_task(text) TO authenticated;

-- ---------------------------------------------------------------- campaign: 60 stages
-- Stages 1-30 as before (x1.22 a stage); after 30, x1.14 a stage. Bosses x1.3.
CREATE OR REPLACE FUNCTION cf_campaign_power(p_stage int) RETURNS bigint
LANGUAGE sql IMMUTABLE AS $$
  SELECT round(CASE WHEN p_stage <= 30 THEN 1500 * power(1.22, p_stage - 1)
                    ELSE 1500 * power(1.22, 29) * power(1.14, p_stage - 30) END
               * CASE WHEN p_stage % 5 = 0 THEN 1.3 ELSE 1 END)::bigint
$$;

CREATE OR REPLACE FUNCTION cf_campaign_name(p_stage int) RETURNS text
LANGUAGE sql IMMUTABLE AS $$
  SELECT (ARRAY['Ashen Outpost','Cinder Ford','Smoke Ridge','Charred Mill','Warlord of the Ash',
                'Ember Road','Blackglass Pass','Scorch Gate','Molten Bridge','The Ember Tyrant',
                'Duskwatch Ruins','Howling Barrow','Iron Maw','Bleak Citadel','Lich of the Barrow',
                'Sunken Bastion','Tidegrave Docks','Brine Keep','Drowned Spire','The Abyssal Admiral',
                'Thornwall','Briar Fort','Witchwood','Gallows Hill','The Thorn Queen',
                'Obsidian Steps','Shadow Gate','Throne Approach','Hall of Ash','The Obsidian King',
                'Gibbet Crossroads','Burned Chapterhouse','Turncoat Camp','Hangman''s Bridge','The Witchfinder General',
                'Rimewall','Frozen Ford','Wolfhollow','Glacier Keep','The Winter Marshal',
                'Merchant Gate','Silver Quay','Counting Houses','Gilded Palisade','The Lord Treasurer',
                'Pilgrim Road','Reliquary Vault','Bell Tower','False Altar','The High Inquisitor',
                'Crown Fields','Banner Hill','Lancer Camp','Royal Bastion','The King''s Champion',
                'Palace Moat','Throne Gate','Hall of Oaths','Sanctum of the Crown','The Lord Chancellor'])[p_stage]
$$;

DO $$
DECLARE d text; d2 text;
BEGIN
  d := pg_get_functiondef('campaign_attack'::regproc);
  IF position('st > 30' IN d) > 0 THEN
    d2 := replace(d, 'st > 30', 'st > 60');
    EXECUTE d2;
  ELSIF position('st > 60' IN d) = 0 THEN
    RAISE EXCEPTION 'part 253: stage limit not found in campaign_attack';
  END IF;
END $$;
