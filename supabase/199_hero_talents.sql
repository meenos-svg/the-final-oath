-- Part 199: hero talent trees ("hidden abilities").
-- Every hero has its own tree: 3 branches x (3 talents of 5 / 4 / 3 ranks + 1 hidden ability). Ranks cost Insight Scrolls
-- (1 / 2 / 3 a rank, 8 for the ability). A branch's 2nd talent needs 3 ranks in it, the 3rd 6, the ability 9.
-- A hero can hold 6 + 4 per star ranks (10 at 1 star .. 26 at 5 stars; a full tree is 39), so players choose.
-- Talent effects add to the hero's passive (cf_hero_stats), so they work wherever hero bonuses already do, while the
-- hero leads or marches. One free reset per hero, then 200 Gems; resets refund every scroll.
-- Scrolls: 20 to start, Hero Store (5 for 25 badges, 3 a day), Arena Store (10 for 250 coins, 3 a week).

ALTER TABLE players ADD COLUMN IF NOT EXISTS insight_scrolls int NOT NULL DEFAULT 20;
ALTER TABLE player_heroes ADD COLUMN IF NOT EXISTS talents jsonb NOT NULL DEFAULT '{}'::jsonb;   -- {node key: rank}
ALTER TABLE player_heroes ADD COLUMN IF NOT EXISTS talent_resets int NOT NULL DEFAULT 0;

CREATE TABLE IF NOT EXISTS hero_talent_nodes (
  hero_key text NOT NULL REFERENCES hero_defs(key) ON DELETE CASCADE,
  key text NOT NULL,              -- B<branch>T<tier>
  branch int NOT NULL, branch_name text NOT NULL, tier int NOT NULL, name text NOT NULL,
  max_rank int NOT NULL, cost int NOT NULL,
  effects jsonb NOT NULL,         -- per rank (the ability has 1 rank)
  ability boolean NOT NULL DEFAULT false,
  PRIMARY KEY (hero_key, key)
);
ALTER TABLE hero_talent_nodes ENABLE ROW LEVEL SECURITY;   -- read through hero_talents() only

INSERT INTO hero_talent_nodes (hero_key, key, branch, branch_name, tier, name, max_rank, cost, effects, ability) VALUES
 ('BRAM', 'B1T1', 1, 'Stoneguard', 1, 'Iron Skin', 5, 1, '{"def_infantry": 1.0}'::jsonb, false),
 ('BRAM', 'B1T2', 1, 'Stoneguard', 2, 'Braced Line', 4, 2, '{"hp_infantry": 1.2}'::jsonb, false),
 ('BRAM', 'B1T3', 1, 'Stoneguard', 3, 'Shield Wall', 3, 3, '{"red": 0.8}'::jsonb, false),
 ('BRAM', 'B1T4', 1, 'Stoneguard', 4, 'Unmoving Mountain', 1, 8, '{"red": 4.0, "def_infantry": 6.0}'::jsonb, true),
 ('BRAM', 'B2T1', 2, 'Quarryman', 1, 'Stonehand Haul', 5, 1, '{"gather_stone": 3.0}'::jsonb, false),
 ('BRAM', 'B2T2', 2, 'Quarryman', 2, 'Deep Packs', 4, 2, '{"load": 4.2}'::jsonb, false),
 ('BRAM', 'B2T3', 2, 'Quarryman', 3, 'Steady Pace', 3, 3, '{"march_speed": 2.2}'::jsonb, false),
 ('BRAM', 'B2T4', 2, 'Quarryman', 4, 'Motherlode', 1, 8, '{"gather_stone": 15.0, "load": 10.0}'::jsonb, true),
 ('BRAM', 'B3T1', 3, 'Brawler', 1, 'Hammer Arm', 5, 1, '{"atk_infantry": 1.0}'::jsonb, false),
 ('BRAM', 'B3T2', 3, 'Brawler', 2, 'Bash Drill', 4, 2, '{"skill_infantry": 3.6}'::jsonb, false),
 ('BRAM', 'B3T3', 3, 'Brawler', 3, 'Shoulder Charge', 3, 3, '{"lethality": 1.2}'::jsonb, false),
 ('BRAM', 'B3T4', 3, 'Brawler', 4, 'Second Wind', 1, 8, '{"hp_infantry": 8.0, "red": 2.0}'::jsonb, true),
 ('ROWAN', 'B1T1', 1, 'Outrider', 1, 'Swift Hooves', 5, 1, '{"march_speed": 1.5}'::jsonb, false),
 ('ROWAN', 'B1T2', 1, 'Outrider', 2, 'Light Saddles', 4, 2, '{"load": 4.2}'::jsonb, false),
 ('ROWAN', 'B1T3', 1, 'Outrider', 3, 'Trailcraft', 3, 3, '{"gather_food": 4.5}'::jsonb, false),
 ('ROWAN', 'B1T4', 1, 'Outrider', 4, 'Wind Rider', 1, 8, '{"march_speed": 12.0}'::jsonb, true),
 ('ROWAN', 'B2T1', 2, 'Skirmisher', 1, 'Outrider Blade', 5, 1, '{"atk_cavalry": 1.0}'::jsonb, false),
 ('ROWAN', 'B2T2', 2, 'Skirmisher', 2, 'Wheeling Turn', 4, 2, '{"flank": 1.0}'::jsonb, false),
 ('ROWAN', 'B2T3', 2, 'Skirmisher', 3, 'Slash Drill', 3, 3, '{"skill_cavalry": 4.5}'::jsonb, false),
 ('ROWAN', 'B2T4', 2, 'Skirmisher', 4, 'Hit and Run', 1, 8, '{"flank": 6.0, "atk_cavalry": 5.0}'::jsonb, true),
 ('ROWAN', 'B3T1', 3, 'Forager', 1, 'Field Rations', 5, 1, '{"gather_food": 3.0}'::jsonb, false),
 ('ROWAN', 'B3T2', 3, 'Forager', 2, 'Beast Tracking', 4, 2, '{"monster": 4.8}'::jsonb, false),
 ('ROWAN', 'B3T3', 3, 'Forager', 3, 'Hardy Mounts', 3, 3, '{"hp_cavalry": 1.5}'::jsonb, false),
 ('ROWAN', 'B3T4', 3, 'Forager', 4, 'Hunter''s Bounty', 1, 8, '{"monster": 15.0, "gather_food": 10.0}'::jsonb, true),
 ('MIRA', 'B1T1', 1, 'Timber Sense', 1, 'Woodcutter', 5, 1, '{"gather_timber": 3.0}'::jsonb, false),
 ('MIRA', 'B1T2', 1, 'Timber Sense', 2, 'Bundle Straps', 4, 2, '{"load": 4.2}'::jsonb, false),
 ('MIRA', 'B1T3', 1, 'Timber Sense', 3, 'Forest Paths', 3, 3, '{"march_speed": 2.2}'::jsonb, false),
 ('MIRA', 'B1T4', 1, 'Timber Sense', 4, 'Lumber Baron', 1, 8, '{"gather_timber": 15.0, "load": 8.0}'::jsonb, true),
 ('MIRA', 'B2T1', 2, 'Volley', 1, 'Draw Strength', 5, 1, '{"atk_archers": 1.0}'::jsonb, false),
 ('MIRA', 'B2T2', 2, 'Volley', 2, 'Splitting Volley', 4, 2, '{"skill_archers": 3.6}'::jsonb, false),
 ('MIRA', 'B2T3', 2, 'Volley', 3, 'Barbed Tips', 3, 3, '{"lethality": 1.2}'::jsonb, false),
 ('MIRA', 'B2T4', 2, 'Volley', 4, 'Splitting Arrows', 1, 8, '{"atk_archers": 6.0, "skill_archers": 10.0}'::jsonb, true),
 ('MIRA', 'B3T1', 3, 'Woodward', 1, 'Bark Mail', 5, 1, '{"def_archers": 1.0}'::jsonb, false),
 ('MIRA', 'B3T2', 3, 'Woodward', 2, 'Green Cloak', 4, 2, '{"hp_archers": 1.2}'::jsonb, false),
 ('MIRA', 'B3T3', 3, 'Woodward', 3, 'Bramble Snares', 3, 3, '{"vs_infantry": 1.2}'::jsonb, false),
 ('MIRA', 'B3T4', 3, 'Woodward', 4, 'Treeline Ambush', 1, 8, '{"vs_infantry": 6.0, "red": 2.0}'::jsonb, true),
 ('DELVER', 'B1T1', 1, 'Sapper', 1, 'Powder Kegs', 5, 1, '{"atk_siege": 1.0}'::jsonb, false),
 ('DELVER', 'B1T2', 1, 'Sapper', 2, 'Sapper Charge', 4, 2, '{"skill_siege": 3.6}'::jsonb, false),
 ('DELVER', 'B1T3', 1, 'Sapper', 3, 'Shaped Charges', 3, 3, '{"lethality": 1.2}'::jsonb, false),
 ('DELVER', 'B1T4', 1, 'Sapper', 4, 'Undermine', 1, 8, '{"atk_siege": 6.0, "lethality": 5.0}'::jsonb, true),
 ('DELVER', 'B2T1', 2, 'Packmaster', 1, 'Deep Packs', 5, 1, '{"load": 3.5}'::jsonb, false),
 ('DELVER', 'B2T2', 2, 'Packmaster', 2, 'Gold Sense', 4, 2, '{"gather_gold": 3.6}'::jsonb, false),
 ('DELVER', 'B2T3', 2, 'Packmaster', 3, 'Mule Train', 3, 3, '{"march_speed": 2.2}'::jsonb, false),
 ('DELVER', 'B2T4', 2, 'Packmaster', 4, 'Bottomless Packs', 1, 8, '{"load": 20.0}'::jsonb, true),
 ('DELVER', 'B3T1', 3, 'Engineer', 1, 'Riveted Frames', 5, 1, '{"hp_siege": 1.0}'::jsonb, false),
 ('DELVER', 'B3T2', 3, 'Engineer', 2, 'Iron Plating', 4, 2, '{"def_siege": 1.2}'::jsonb, false),
 ('DELVER', 'B3T3', 3, 'Engineer', 3, 'Tripwires', 3, 3, '{"trap_atk": 3.0}'::jsonb, false),
 ('DELVER', 'B3T4', 3, 'Engineer', 4, 'Fortified Engines', 1, 8, '{"hp_siege": 6.0, "def_siege": 6.0}'::jsonb, true),
 ('GARRICK', 'B1T1', 1, 'Bastion', 1, 'Plate Discipline', 5, 1, '{"def_infantry": 1.2}'::jsonb, false),
 ('GARRICK', 'B1T2', 1, 'Bastion', 2, 'Shieldwall', 4, 2, '{"red": 0.8}'::jsonb, false),
 ('GARRICK', 'B1T3', 1, 'Bastion', 3, 'Iron Resolve', 3, 3, '{"hp_infantry": 1.9}'::jsonb, false),
 ('GARRICK', 'B1T4', 1, 'Bastion', 4, 'Unyielding Wall', 1, 8, '{"red": 6.2}'::jsonb, true),
 ('GARRICK', 'B2T1', 2, 'Warden', 1, 'Wall Wardens', 5, 1, '{"trap_hp": 2.5}'::jsonb, false),
 ('GARRICK', 'B2T2', 2, 'Warden', 2, 'Murder Holes', 4, 2, '{"trap_atk": 3.0}'::jsonb, false),
 ('GARRICK', 'B2T3', 2, 'Warden', 3, 'Rampart Drill', 3, 3, '{"def_archers": 1.9}'::jsonb, false),
 ('GARRICK', 'B2T4', 2, 'Warden', 4, 'Killing Fields', 1, 8, '{"trap_atk": 15.0, "trap_hp": 15.0}'::jsonb, true),
 ('GARRICK', 'B3T1', 3, 'Vanguard', 1, 'Forward March', 5, 1, '{"atk_infantry": 1.2}'::jsonb, false),
 ('GARRICK', 'B3T2', 3, 'Vanguard', 2, 'Bastion Phalanx', 4, 2, '{"skill_infantry": 4.5}'::jsonb, false),
 ('GARRICK', 'B3T3', 3, 'Vanguard', 3, 'Spear Points', 3, 3, '{"lethality": 1.5}'::jsonb, false),
 ('GARRICK', 'B3T4', 3, 'Vanguard', 4, 'Phalanx Push', 1, 8, '{"atk_infantry": 7.5, "skill_infantry": 12.5}'::jsonb, true),
 ('VAELEN', 'B1T1', 1, 'Beastbane', 1, 'Monster Lore', 5, 1, '{"monster": 5.0}'::jsonb, false),
 ('VAELEN', 'B1T2', 1, 'Beastbane', 2, 'Hunting Lance', 4, 2, '{"atk_cavalry": 1.5}'::jsonb, false),
 ('VAELEN', 'B1T3', 1, 'Beastbane', 3, 'Flank Skewer', 3, 3, '{"skill_cavalry": 5.6}'::jsonb, false),
 ('VAELEN', 'B1T4', 1, 'Beastbane', 4, 'Apex Hunter', 1, 8, '{"monster": 25.0}'::jsonb, true),
 ('VAELEN', 'B2T1', 2, 'Tracker', 1, 'Fast Trail', 5, 1, '{"march_speed": 1.9}'::jsonb, false),
 ('VAELEN', 'B2T2', 2, 'Tracker', 2, 'Trophy Packs', 4, 2, '{"load": 5.2}'::jsonb, false),
 ('VAELEN', 'B2T3', 2, 'Tracker', 3, 'Camp Hunter', 3, 3, '{"gather_food": 5.6}'::jsonb, false),
 ('VAELEN', 'B2T4', 2, 'Tracker', 4, 'Trophy Haul', 1, 8, '{"load": 15.0, "march_speed": 7.5}'::jsonb, true),
 ('VAELEN', 'B3T1', 3, 'Lancer', 1, 'Couched Lance', 5, 1, '{"flank": 1.0}'::jsonb, false),
 ('VAELEN', 'B3T2', 3, 'Lancer', 2, 'Barding', 4, 2, '{"hp_cavalry": 1.5}'::jsonb, false),
 ('VAELEN', 'B3T3', 3, 'Lancer', 3, 'Hide Armour', 3, 3, '{"def_cavalry": 1.9}'::jsonb, false),
 ('VAELEN', 'B3T4', 3, 'Lancer', 4, 'Impaling Charge', 1, 8, '{"flank": 7.5, "atk_cavalry": 6.2}'::jsonb, true),
 ('LYRA', 'B1T1', 1, 'Storm', 1, 'Stormfletch', 5, 1, '{"atk_archers": 1.2}'::jsonb, false),
 ('LYRA', 'B1T2', 1, 'Storm', 2, 'Pinning Rain', 4, 2, '{"skill_archers": 4.5}'::jsonb, false),
 ('LYRA', 'B1T3', 1, 'Storm', 3, 'Lightning Tips', 3, 3, '{"lethality": 1.5}'::jsonb, false),
 ('LYRA', 'B1T4', 1, 'Storm', 4, 'Tempest Quiver', 1, 8, '{"skill_archers": 15.0, "atk_archers": 6.2}'::jsonb, true),
 ('LYRA', 'B2T1', 2, 'Pinning', 1, 'Pin the Line', 5, 1, '{"vs_infantry": 1.0}'::jsonb, false),
 ('LYRA', 'B2T2', 2, 'Pinning', 2, 'Windbreak', 4, 2, '{"def_archers": 1.5}'::jsonb, false),
 ('LYRA', 'B2T3', 2, 'Pinning', 3, 'Gale Ward', 3, 3, '{"red": 0.9}'::jsonb, false),
 ('LYRA', 'B2T4', 2, 'Pinning', 4, 'Pinned Down', 1, 8, '{"vs_infantry": 10.0}'::jsonb, true),
 ('LYRA', 'B3T1', 3, 'Skyward', 1, 'Featherlight', 5, 1, '{"hp_archers": 1.2}'::jsonb, false),
 ('LYRA', 'B3T2', 3, 'Skyward', 2, 'Tailwind', 4, 2, '{"march_speed": 2.2}'::jsonb, false),
 ('LYRA', 'B3T3', 3, 'Skyward', 3, 'Storm Muster', 3, 3, '{"march_cap": 650}'::jsonb, false),
 ('LYRA', 'B3T4', 3, 'Skyward', 4, 'Eye of the Storm', 1, 8, '{"hp_archers": 7.5, "red": 3.8}'::jsonb, true),
 ('SERAPHINA', 'B1T1', 1, 'Hexcraft', 1, 'Void Bolt', 5, 1, '{"atk_mages": 1.2}'::jsonb, false),
 ('SERAPHINA', 'B1T2', 1, 'Hexcraft', 2, 'Spell Pierce', 4, 2, '{"pierce_mages": 1.2}'::jsonb, false),
 ('SERAPHINA', 'B1T3', 1, 'Hexcraft', 3, 'Void Nova', 3, 3, '{"skill_mages": 5.6}'::jsonb, false),
 ('SERAPHINA', 'B1T4', 1, 'Hexcraft', 4, 'Null Crown', 1, 8, '{"pierce_mages": 10.0, "atk_mages": 5.0}'::jsonb, true),
 ('SERAPHINA', 'B2T1', 2, 'Ward', 1, 'Hex Ward', 5, 1, '{"hp_mages": 1.2}'::jsonb, false),
 ('SERAPHINA', 'B2T2', 2, 'Ward', 2, 'Shadow Veil', 4, 2, '{"def_mages": 1.5}'::jsonb, false),
 ('SERAPHINA', 'B2T3', 2, 'Ward', 3, 'Null Field', 3, 3, '{"red": 0.9}'::jsonb, false),
 ('SERAPHINA', 'B2T4', 2, 'Ward', 4, 'Void Mantle', 1, 8, '{"red": 5.0, "hp_mages": 6.2}'::jsonb, true),
 ('SERAPHINA', 'B3T1', 3, 'Curse', 1, 'Bleeding Hex', 5, 1, '{"lethality": 1.0}'::jsonb, false),
 ('SERAPHINA', 'B3T2', 3, 'Curse', 2, 'Hex of Weakness', 4, 2, '{"vs_infantry": 1.2}'::jsonb, false),
 ('SERAPHINA', 'B3T3', 3, 'Curse', 3, 'Dark Chant', 3, 3, '{"skill_mages": 5.6}'::jsonb, false),
 ('SERAPHINA', 'B3T4', 3, 'Curse', 4, 'Withering Hex', 1, 8, '{"lethality": 7.5, "skill_mages": 10.0}'::jsonb, true),
 ('TORVIN', 'B1T1', 1, 'Gearwright', 1, 'Tuned Springs', 5, 1, '{"atk_siege": 1.2}'::jsonb, false),
 ('TORVIN', 'B1T2', 1, 'Gearwright', 2, 'Steel Housing', 4, 2, '{"def_siege": 1.5}'::jsonb, false),
 ('TORVIN', 'B1T3', 1, 'Gearwright', 3, 'Spare Parts', 3, 3, '{"hp_siege": 1.9}'::jsonb, false),
 ('TORVIN', 'B1T4', 1, 'Gearwright', 4, 'Clockwork Bastion', 1, 8, '{"atk_siege": 6.2, "hp_siege": 6.2}'::jsonb, true),
 ('TORVIN', 'B2T1', 2, 'Trapper', 1, 'Spring Traps', 5, 1, '{"trap_atk": 2.5}'::jsonb, false),
 ('TORVIN', 'B2T2', 2, 'Trapper', 2, 'Reinforced Snares', 4, 2, '{"trap_hp": 3.0}'::jsonb, false),
 ('TORVIN', 'B2T3', 2, 'Trapper', 3, 'Decoy Gears', 3, 3, '{"red": 0.9}'::jsonb, false),
 ('TORVIN', 'B2T4', 2, 'Trapper', 4, 'Spring the Trap', 1, 8, '{"trap_atk": 18.8}'::jsonb, true),
 ('TORVIN', 'B3T1', 3, 'Wallsplitter', 1, 'Breaching Bolts', 5, 1, '{"lethality": 1.0}'::jsonb, false),
 ('TORVIN', 'B3T2', 3, 'Wallsplitter', 2, 'Breaching Shot', 4, 2, '{"skill_siege": 4.5}'::jsonb, false),
 ('TORVIN', 'B3T3', 3, 'Wallsplitter', 3, 'Cart Rigging', 3, 3, '{"load": 6.6}'::jsonb, false),
 ('TORVIN', 'B3T4', 3, 'Wallsplitter', 4, 'Breach Charge', 1, 8, '{"skill_siege": 15.0, "lethality": 5.0}'::jsonb, true),
 ('KAELOR', 'B1T1', 1, 'Thane''s Oath', 1, 'Oathbound Guard', 5, 1, '{"def_infantry": 1.5}'::jsonb, false),
 ('KAELOR', 'B1T2', 1, 'Thane''s Oath', 2, 'Unbowed', 4, 2, '{"hp_infantry": 1.8}'::jsonb, false),
 ('KAELOR', 'B1T3', 1, 'Thane''s Oath', 3, 'Iron Wall', 3, 3, '{"red": 1.1}'::jsonb, false),
 ('KAELOR', 'B1T4', 1, 'Thane''s Oath', 4, 'Unbroken', 1, 8, '{"red": 7.5, "hp_infantry": 7.5}'::jsonb, true),
 ('KAELOR', 'B2T1', 2, 'Iron Judgment', 1, 'Judgment Blade', 5, 1, '{"atk_infantry": 1.5}'::jsonb, false),
 ('KAELOR', 'B2T2', 2, 'Iron Judgment', 2, 'Iron Judgment', 4, 2, '{"skill_infantry": 5.4}'::jsonb, false),
 ('KAELOR', 'B2T3', 2, 'Iron Judgment', 3, 'Headsman', 3, 3, '{"lethality": 1.8}'::jsonb, false),
 ('KAELOR', 'B2T4', 2, 'Iron Judgment', 4, 'Executioner', 1, 8, '{"lethality": 9.0, "atk_infantry": 7.5}'::jsonb, true),
 ('KAELOR', 'B3T1', 3, 'Grand Column', 1, 'Thane Muster', 5, 1, '{"march_cap": 500}'::jsonb, false),
 ('KAELOR', 'B3T2', 3, 'Grand Column', 2, 'Forced March', 4, 2, '{"march_speed": 2.7}'::jsonb, false),
 ('KAELOR', 'B3T3', 3, 'Grand Column', 3, 'Gate Wardens', 3, 3, '{"trap_hp": 4.5}'::jsonb, false),
 ('KAELOR', 'B3T4', 3, 'Grand Column', 4, 'Hold the Gate', 1, 8, '{"trap_hp": 18.0, "march_cap": 4500}'::jsonb, true),
 ('DRAVEN', 'B1T1', 1, 'Dread Riders', 1, 'Dread Lances', 5, 1, '{"atk_cavalry": 1.5}'::jsonb, false),
 ('DRAVEN', 'B1T2', 1, 'Dread Riders', 2, 'Encircle', 4, 2, '{"flank": 1.4}'::jsonb, false),
 ('DRAVEN', 'B1T3', 1, 'Dread Riders', 3, 'Dread Stampede', 3, 3, '{"skill_cavalry": 6.8}'::jsonb, false),
 ('DRAVEN', 'B1T4', 1, 'Dread Riders', 4, 'Trample', 1, 8, '{"flank": 12.0, "skill_cavalry": 12.0}'::jsonb, true),
 ('DRAVEN', 'B2T1', 2, 'Warlord', 1, 'Warlord''s Call', 5, 1, '{"march_cap": 500}'::jsonb, false),
 ('DRAVEN', 'B2T2', 2, 'Warlord', 2, 'Black Barding', 4, 2, '{"hp_cavalry": 1.8}'::jsonb, false),
 ('DRAVEN', 'B2T3', 2, 'Warlord', 3, 'Dread Plate', 3, 3, '{"def_cavalry": 2.2}'::jsonb, false),
 ('DRAVEN', 'B2T4', 2, 'Warlord', 4, 'Grand Host', 1, 8, '{"march_cap": 6000}'::jsonb, true),
 ('DRAVEN', 'B3T1', 3, 'Terror', 1, 'Fearsome Charge', 5, 1, '{"vs_infantry": 1.2}'::jsonb, false),
 ('DRAVEN', 'B3T2', 3, 'Terror', 2, 'Cruel Blades', 4, 2, '{"lethality": 1.4}'::jsonb, false),
 ('DRAVEN', 'B3T3', 3, 'Terror', 3, 'Dread Presence', 3, 3, '{"red": 1.1}'::jsonb, false),
 ('DRAVEN', 'B3T4', 3, 'Terror', 4, 'Dread Aura', 1, 8, '{"red": 4.5, "vs_infantry": 7.5}'::jsonb, true),
 ('SYLVA', 'B1T1', 1, 'Hawk''s Eye', 1, 'Marked Prey', 5, 1, '{"lethality": 1.2}'::jsonb, false),
 ('SYLVA', 'B1T2', 1, 'Hawk''s Eye', 2, 'Hawk Draw', 4, 2, '{"atk_archers": 1.8}'::jsonb, false),
 ('SYLVA', 'B1T3', 1, 'Hawk''s Eye', 3, 'Heartseeker Barrage', 3, 3, '{"skill_archers": 6.8}'::jsonb, false),
 ('SYLVA', 'B1T4', 1, 'Hawk''s Eye', 4, 'Deadeye', 1, 8, '{"lethality": 12.0}'::jsonb, true),
 ('SYLVA', 'B2T1', 2, 'Ranger', 1, 'Ranger Leathers', 5, 1, '{"def_archers": 1.5}'::jsonb, false),
 ('SYLVA', 'B2T2', 2, 'Ranger', 2, 'Forest Born', 4, 2, '{"hp_archers": 1.8}'::jsonb, false),
 ('SYLVA', 'B2T3', 2, 'Ranger', 3, 'Silent Step', 3, 3, '{"march_speed": 3.4}'::jsonb, false),
 ('SYLVA', 'B2T4', 2, 'Ranger', 4, 'Vanishing Step', 1, 8, '{"red": 6.0, "march_speed": 9.0}'::jsonb, true),
 ('SYLVA', 'B3T1', 3, 'Huntress', 1, 'Beast Hunter', 5, 1, '{"monster": 6.0}'::jsonb, false),
 ('SYLVA', 'B3T2', 3, 'Huntress', 2, 'Game Bags', 4, 2, '{"load": 6.3}'::jsonb, false),
 ('SYLVA', 'B3T3', 3, 'Huntress', 3, 'Woodcraft', 3, 3, '{"gather_timber": 6.8}'::jsonb, false),
 ('SYLVA', 'B3T4', 3, 'Huntress', 4, 'Heartseeker Hunt', 1, 8, '{"monster": 22.5, "atk_archers": 6.0}'::jsonb, true),
 ('MALAKOR', 'B1T1', 1, 'Runebound', 1, 'Rune Fire', 5, 1, '{"atk_mages": 1.5}'::jsonb, false),
 ('MALAKOR', 'B1T2', 1, 'Runebound', 2, 'Arcane Cataclysm', 4, 2, '{"skill_mages": 5.4}'::jsonb, false),
 ('MALAKOR', 'B1T3', 1, 'Runebound', 3, 'Rune Pierce', 3, 3, '{"pierce_mages": 1.8}'::jsonb, false),
 ('MALAKOR', 'B1T4', 1, 'Runebound', 4, 'Rune Storm', 1, 8, '{"skill_mages": 18.0, "pierce_mages": 6.0}'::jsonb, true),
 ('MALAKOR', 'B2T1', 2, 'Glyphward', 1, 'Ward Glyphs', 5, 1, '{"hp_mages": 1.5}'::jsonb, false),
 ('MALAKOR', 'B2T2', 2, 'Glyphward', 2, 'Stone Glyphs', 4, 2, '{"def_mages": 1.8}'::jsonb, false),
 ('MALAKOR', 'B2T3', 2, 'Glyphward', 3, 'Glyph Traps', 3, 3, '{"trap_hp": 4.5}'::jsonb, false),
 ('MALAKOR', 'B2T4', 2, 'Glyphward', 4, 'Aegis Glyph', 1, 8, '{"red": 6.0, "def_mages": 7.5}'::jsonb, true),
 ('MALAKOR', 'B3T1', 3, 'Arcanist', 1, 'Soul Rend', 5, 1, '{"lethality": 1.2}'::jsonb, false),
 ('MALAKOR', 'B3T2', 3, 'Arcanist', 2, 'Binding Runes', 4, 2, '{"vs_infantry": 1.4}'::jsonb, false),
 ('MALAKOR', 'B3T3', 3, 'Arcanist', 3, 'Blink Runes', 3, 3, '{"march_speed": 3.4}'::jsonb, false),
 ('MALAKOR', 'B3T4', 3, 'Arcanist', 4, 'Cataclysm', 1, 8, '{"atk_mages": 9.0, "lethality": 6.0}'::jsonb, true),
 ('VULKAN', 'B1T1', 1, 'Ironmaw', 1, 'Maw Riders', 5, 1, '{"atk_cavalry": 1.8}'::jsonb, false),
 ('VULKAN', 'B1T2', 1, 'Ironmaw', 2, 'Maw Guard', 4, 2, '{"atk_infantry": 2.1}'::jsonb, false),
 ('VULKAN', 'B1T3', 1, 'Ironmaw', 3, 'Sovereign Cleave', 3, 3, '{"skill_cavalry": 7.9}'::jsonb, false),
 ('VULKAN', 'B1T4', 1, 'Ironmaw', 4, 'Sovereign Fury', 1, 8, '{"atk_cavalry": 8.8, "atk_infantry": 8.8}'::jsonb, true),
 ('VULKAN', 'B2T1', 2, 'Sovereign Host', 1, 'Endless Ranks', 5, 1, '{"march_cap": 600}'::jsonb, false),
 ('VULKAN', 'B2T2', 2, 'Sovereign Host', 2, 'Iron Hide', 4, 2, '{"hp_infantry": 2.1}'::jsonb, false),
 ('VULKAN', 'B2T3', 2, 'Sovereign Host', 3, 'Iron Steeds', 3, 3, '{"hp_cavalry": 2.6}'::jsonb, false),
 ('VULKAN', 'B2T4', 2, 'Sovereign Host', 4, 'Endless Legion', 1, 8, '{"march_cap": 8750}'::jsonb, true),
 ('VULKAN', 'B3T1', 3, 'Warbringer', 1, 'Pincer', 5, 1, '{"flank": 1.4}'::jsonb, false),
 ('VULKAN', 'B3T2', 3, 'Warbringer', 2, 'Ironmaw Hide', 4, 2, '{"red": 1.1}'::jsonb, false),
 ('VULKAN', 'B3T3', 3, 'Warbringer', 3, 'Rending Strikes', 3, 3, '{"lethality": 2.1}'::jsonb, false),
 ('VULKAN', 'B3T4', 3, 'Warbringer', 4, 'Unstoppable', 1, 8, '{"red": 7.0, "flank": 8.8}'::jsonb, true),
 ('AURELIA', 'B1T1', 1, 'Empress''s Gaze', 1, 'Crimson Sorcery', 5, 1, '{"atk_mages": 1.8}'::jsonb, false),
 ('AURELIA', 'B1T2', 1, 'Empress''s Gaze', 2, 'Royal Archers', 4, 2, '{"atk_archers": 2.1}'::jsonb, false),
 ('AURELIA', 'B1T3', 1, 'Empress''s Gaze', 3, 'Piercing Gaze', 3, 3, '{"pierce_mages": 2.1}'::jsonb, false),
 ('AURELIA', 'B1T4', 1, 'Empress''s Gaze', 4, 'Crimson Eclipse', 1, 8, '{"atk_mages": 8.8, "atk_archers": 8.8}'::jsonb, true),
 ('AURELIA', 'B2T1', 2, 'Imperial Guard', 1, 'Court Wards', 5, 1, '{"hp_mages": 1.8}'::jsonb, false),
 ('AURELIA', 'B2T2', 2, 'Imperial Guard', 2, 'Guard Archers', 4, 2, '{"hp_archers": 2.1}'::jsonb, false),
 ('AURELIA', 'B2T3', 2, 'Imperial Guard', 3, 'Imperial Aegis', 3, 3, '{"red": 1.3}'::jsonb, false),
 ('AURELIA', 'B2T4', 2, 'Imperial Guard', 4, 'Sovereign Aura', 1, 8, '{"red": 8.8}'::jsonb, true),
 ('AURELIA', 'B3T1', 3, 'Court', 1, 'Royal Roads', 5, 1, '{"march_speed": 2.6}'::jsonb, false),
 ('AURELIA', 'B3T2', 3, 'Court', 2, 'Tribute Wagons', 4, 2, '{"load": 7.4}'::jsonb, false),
 ('AURELIA', 'B3T3', 3, 'Court', 3, 'Imperial Levy', 3, 3, '{"march_cap": 900}'::jsonb, false),
 ('AURELIA', 'B3T4', 3, 'Court', 4, 'Imperial Decree', 1, 8, '{"march_speed": 14.0, "march_cap": 5250}'::jsonb, true)
ON CONFLICT (hero_key, key) DO UPDATE SET branch = EXCLUDED.branch, branch_name = EXCLUDED.branch_name, tier = EXCLUDED.tier,
  name = EXCLUDED.name, max_rank = EXCLUDED.max_rank, cost = EXCLUDED.cost, effects = EXCLUDED.effects, ability = EXCLUDED.ability;

-- What a hero's learned talents add, summed by stat key
CREATE OR REPLACE FUNCTION cf_hero_talent_effects(h player_heroes) RETURNS jsonb LANGUAGE sql STABLE AS $$
  SELECT coalesce(jsonb_object_agg(q.k, q.v), '{}'::jsonb) FROM (
    SELECT e.k, round(sum(e.v::numeric * LEAST(GREATEST(r.rank::int, 0), n.max_rank)), 2) AS v
      FROM jsonb_each_text(coalesce(h.talents, '{}'::jsonb)) r(node, rank)
      JOIN hero_talent_nodes n ON n.hero_key = h.hero_key AND n.key = r.node
      CROSS JOIN jsonb_each_text(n.effects) e(k, v)
     GROUP BY e.k) q
$$;

CREATE OR REPLACE FUNCTION cf_hero_talent_ranks(h player_heroes) RETURNS int LANGUAGE sql STABLE AS $$
  SELECT coalesce(sum(GREATEST(value::int, 0)), 0)::int FROM jsonb_each_text(coalesce(h.talents, '{}'::jsonb))
$$;

CREATE OR REPLACE FUNCTION cf_hero_talent_cap(p_stars int) RETURNS int LANGUAGE sql IMMUTABLE AS $$
  SELECT CASE WHEN p_stars < 1 THEN 0 ELSE 6 + 4 * LEAST(p_stars, 5) END
$$;

-- Talents add to hero power: 300 / 500 / 800 / 1,200 a rank by rarity
CREATE OR REPLACE FUNCTION cf_hero_talent_power(h player_heroes, p_rarity int) RETURNS bigint LANGUAGE sql STABLE AS $$
  SELECT (cf_hero_talent_ranks(h) * (ARRAY[300, 500, 800, 1200])[LEAST(GREATEST(p_rarity, 1), 4)])::bigint
$$;

-- cf_hero_stats: learned talents join the hero's passive, and add power
DO $patch$
DECLARE src text := pg_get_functiondef('cf_hero_stats(player_heroes, hero_defs)'::regprocedure); out text;
BEGIN
  IF src LIKE '%cf_hero_talent_effects%' THEN RETURN; END IF;
  out := regexp_replace(src, 'END LOOP;', 'END LOOP;
  pas := cf_stats_add(pas, cf_hero_talent_effects(h));   -- part 199: talents');
  out := replace(out, '''power'', round(', '''power'', cf_hero_talent_power(h, r) + round(');
  IF out NOT LIKE '%cf_hero_talent_effects%' OR out NOT LIKE '%cf_hero_talent_power%' THEN RAISE EXCEPTION 'cf_hero_stats has changed; patch it by hand'; END IF;
  EXECUTE out;
END $patch$;

CREATE OR REPLACE FUNCTION hero_talents(p_hero text) RETURNS jsonb
LANGUAGE plpgsql STABLE SECURITY DEFINER SET search_path = public AS $$
DECLARE p players; h player_heroes; d hero_defs; nodes jsonb; br jsonb;
BEGIN
  SELECT * INTO p FROM players WHERE id = auth.uid();
  IF NOT FOUND THEN RAISE EXCEPTION 'Not signed in.'; END IF;
  SELECT * INTO d FROM hero_defs WHERE key = upper(p_hero);
  IF NOT FOUND THEN RAISE EXCEPTION 'Unknown hero.'; END IF;
  SELECT * INTO h FROM player_heroes WHERE player_id = p.id AND hero_key = d.key;
  SELECT jsonb_object_agg(b.branch, b.ranks) INTO br FROM (
    SELECT n.branch, sum(coalesce((h.talents->>n.key)::int, 0)) ranks FROM hero_talent_nodes n WHERE n.hero_key = d.key GROUP BY n.branch) b;
  SELECT jsonb_agg(jsonb_build_object('key', n.key, 'branch', n.branch, 'branch_name', n.branch_name, 'tier', n.tier, 'name', n.name,
           'max', n.max_rank, 'cost', n.cost, 'effects', n.effects, 'ability', n.ability,
           'rank', coalesce((h.talents->>n.key)::int, 0), 'needs', (ARRAY[0, 3, 6, 9])[n.tier]) ORDER BY n.branch, n.tier) INTO nodes
    FROM hero_talent_nodes n WHERE n.hero_key = d.key;
  RETURN jsonb_build_object('hero', d.key, 'scrolls', p.insight_scrolls, 'gems', p.gems,
    'stars', coalesce(h.stars, 0), 'cap', cf_hero_talent_cap(coalesce(h.stars, 0)),
    'used', CASE WHEN h.hero_key IS NULL THEN 0 ELSE cf_hero_talent_ranks(h) END,
    'branch_ranks', coalesce(br, '{}'::jsonb),
    'reset_cost', CASE WHEN coalesce(h.talent_resets, 0) = 0 THEN 0 ELSE 200 END,
    'effects', CASE WHEN h.hero_key IS NULL THEN '{}'::jsonb ELSE cf_hero_talent_effects(h) END,
    'nodes', coalesce(nodes, '[]'::jsonb));
END $$;

CREATE OR REPLACE FUNCTION learn_hero_talent(p_hero text, p_node text, p_ranks int DEFAULT 1) RETURNS jsonb
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE p players := cf_me_for_update(); h player_heroes; n hero_talent_nodes; cur int; want int := LEAST(GREATEST(coalesce(p_ranks, 1), 1), 5);
        inb int; cost int;
BEGIN
  SELECT * INTO h FROM player_heroes WHERE player_id = p.id AND hero_key = upper(p_hero) FOR UPDATE;
  IF NOT FOUND OR h.stars < 1 THEN RAISE EXCEPTION 'Summon this hero first.'; END IF;
  SELECT * INTO n FROM hero_talent_nodes WHERE hero_key = h.hero_key AND key = upper(p_node);
  IF NOT FOUND THEN RAISE EXCEPTION 'Unknown talent.'; END IF;
  cur := coalesce((h.talents->>n.key)::int, 0);
  want := LEAST(want, n.max_rank - cur);
  IF want <= 0 THEN RAISE EXCEPTION '% is already at its top rank.', n.name; END IF;
  SELECT coalesce(sum(coalesce((h.talents->>x.key)::int, 0)), 0) INTO inb FROM hero_talent_nodes x WHERE x.hero_key = h.hero_key AND x.branch = n.branch;
  IF inb < (ARRAY[0, 3, 6, 9])[n.tier] THEN
    RAISE EXCEPTION '% needs % ranks in % first (you have %).', n.name, (ARRAY[0, 3, 6, 9])[n.tier], n.branch_name, inb;
  END IF;
  IF cf_hero_talent_ranks(h) + want > cf_hero_talent_cap(h.stars) THEN
    RAISE EXCEPTION 'This hero can hold % talent ranks at % stars. Ascend it for more, or reset.', cf_hero_talent_cap(h.stars), h.stars;
  END IF;
  cost := n.cost * want;
  IF p.insight_scrolls < cost THEN RAISE EXCEPTION 'That needs % Insight Scrolls (you have %).', cost, p.insight_scrolls; END IF;
  UPDATE players SET insight_scrolls = insight_scrolls - cost WHERE id = p.id;
  UPDATE player_heroes SET talents = talents || jsonb_build_object(n.key, cur + want) WHERE player_id = p.id AND hero_key = h.hero_key;
  UPDATE players SET power = power WHERE id = p.id;   -- refresh power
  RETURN hero_talents(h.hero_key);
END $$;

CREATE OR REPLACE FUNCTION reset_hero_talents(p_hero text) RETURNS jsonb
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE p players := cf_me_for_update(); h player_heroes; refund int;
BEGIN
  SELECT * INTO h FROM player_heroes WHERE player_id = p.id AND hero_key = upper(p_hero) FOR UPDATE;
  IF NOT FOUND OR cf_hero_talent_ranks(h) = 0 THEN RAISE EXCEPTION 'This hero has no talents to reset.'; END IF;
  SELECT coalesce(sum(LEAST(GREATEST(r.rank::int, 0), n.max_rank) * n.cost), 0) INTO refund
    FROM jsonb_each_text(h.talents) r(node, rank) JOIN hero_talent_nodes n ON n.hero_key = h.hero_key AND n.key = r.node;
  IF h.talent_resets > 0 THEN PERFORM cf_spend_gems(p.id, 200); END IF;
  UPDATE player_heroes SET talents = '{}'::jsonb, talent_resets = talent_resets + 1 WHERE player_id = p.id AND hero_key = h.hero_key;
  UPDATE players SET insight_scrolls = insight_scrolls + refund, power = power WHERE id = p.id;
  RETURN hero_talents(h.hero_key) || jsonb_build_object('refunded', refund);
END $$;

-- Scrolls in the stores (parts 197 / 198)
CREATE OR REPLACE FUNCTION cf_hero_shop_stock() RETURNS TABLE (key text, label text, qty int, price int, lim int, period text)
LANGUAGE sql IMMUTABLE AS $$
  VALUES ('MEDALS',     'Skill Medals',     200, 20,  5, 'D'),
         ('TOMES',      'XP Tomes',          20, 15,  5, 'D'),
         ('SILVER_KEY', 'Silver Key',         1,  8,  5, 'D'),
         ('INSIGHT',    'Insight Scrolls',    5, 25,  3, 'D'),
         ('GOLD_KEY',   'Gold Key',           1, 100, 3, 'W'),
         ('EMBER_KEY',  'Ember Key',          1, 250, 1, 'W')
$$;

CREATE OR REPLACE FUNCTION cf_arena_stock() RETURNS TABLE (key text, label text, qty int, price int, lim int, period text, tier int)
LANGUAGE sql IMMUTABLE AS $$
  VALUES ('MEDALS',    'Skill Medals',                300,  100, 3, 'D', 0),
         ('TOMES',     'XP Tomes',                     30,  100, 3, 'D', 0),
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
  IF src NOT LIKE '%insight_scrolls%' THEN
    out := replace(src, 'ELSIF k = ''EMBER_KEY'' THEN UPDATE players SET ember_keys = ember_keys + q WHERE id = p.id;',
      'ELSIF k = ''EMBER_KEY'' THEN UPDATE players SET ember_keys = ember_keys + q WHERE id = p.id;
  ELSIF k = ''INSIGHT'' THEN UPDATE players SET insight_scrolls = insight_scrolls + s.qty * q WHERE id = p.id;   -- part 199');
    IF out = src THEN RAISE EXCEPTION 'buy_hero_shop has changed; patch it by hand'; END IF;
    EXECUTE out;
  END IF;
  src := pg_get_functiondef('arena_store_buy(text, int, text)'::regprocedure);
  IF src NOT LIKE '%insight_scrolls%' THEN
    out := replace(src, 'WHEN ''MEDALS''    THEN',
      'WHEN ''INSIGHT''   THEN UPDATE players SET insight_scrolls = insight_scrolls + s.qty * q WHERE id = p.id;   -- part 199
    WHEN ''MEDALS''    THEN');
    IF out = src THEN RAISE EXCEPTION 'arena_store_buy has changed; patch it by hand'; END IF;
    EXECUTE out;
  END IF;
END $patch$;

REVOKE ALL ON FUNCTION cf_hero_talent_effects(player_heroes), cf_hero_talent_ranks(player_heroes), cf_hero_talent_cap(int),
  cf_hero_talent_power(player_heroes, int) FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION hero_talents(text), learn_hero_talent(text, text, int), reset_hero_talents(text) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION hero_talents(text), learn_hero_talent(text, text, int), reset_hero_talents(text) TO authenticated;
