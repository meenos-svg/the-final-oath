# Generates supabase/199_hero_talents.sql seed rows: 15 hand-made hero trees.
import json
R = {'BRAM':1,'ROWAN':1,'MIRA':1,'DELVER':1,'GARRICK':2,'VAELEN':2,'LYRA':2,'SERAPHINA':2,'TORVIN':2,'KAELOR':3,'DRAVEN':3,'SYLVA':3,'MALAKOR':3,'VULKAN':4,'AURELIA':4}
BASE = lambda k: (1.0 if k.split('_')[0] in ('atk','def','hp') else
    {'red':0.5,'flank':0.8,'vs_infantry':0.8,'lethality':0.8,'pierce_mages':0.8,'trap_atk':2,'trap_hp':2,'gather_food':3,'gather_timber':3,
     'gather_stone':3,'gather_gold':3,'load':3.5,'march_speed':1.5,'monster':4,'march_cap':350}.get(k) or (3.0 if k.startswith('skill_') else None))
T = {
 'BRAM': [('Stoneguard', ['Iron Skin:def_infantry','Braced Line:hp_infantry','Shield Wall:red'], ('Unmoving Mountain', {'red':4,'def_infantry':6})),
          ('Quarryman', ['Stonehand Haul:gather_stone','Deep Packs:load','Steady Pace:march_speed'], ('Motherlode', {'gather_stone':15,'load':10})),
          ('Brawler', ['Hammer Arm:atk_infantry','Bash Drill:skill_infantry','Shoulder Charge:lethality'], ('Second Wind', {'hp_infantry':8,'red':2}))],
 'ROWAN': [('Outrider', ['Swift Hooves:march_speed','Light Saddles:load','Trailcraft:gather_food'], ('Wind Rider', {'march_speed':12})),
           ('Skirmisher', ['Outrider Blade:atk_cavalry','Wheeling Turn:flank','Slash Drill:skill_cavalry'], ('Hit and Run', {'flank':6,'atk_cavalry':5})),
           ('Forager', ['Field Rations:gather_food','Beast Tracking:monster','Hardy Mounts:hp_cavalry'], ("Hunter's Bounty", {'monster':15,'gather_food':10}))],
 'MIRA': [('Timber Sense', ['Woodcutter:gather_timber','Bundle Straps:load','Forest Paths:march_speed'], ('Lumber Baron', {'gather_timber':15,'load':8})),
          ('Volley', ['Draw Strength:atk_archers','Splitting Volley:skill_archers','Barbed Tips:lethality'], ('Splitting Arrows', {'atk_archers':6,'skill_archers':10})),
          ('Woodward', ['Bark Mail:def_archers','Green Cloak:hp_archers','Bramble Snares:vs_infantry'], ('Treeline Ambush', {'vs_infantry':6,'red':2}))],
 'DELVER': [('Sapper', ['Powder Kegs:atk_siege','Sapper Charge:skill_siege','Shaped Charges:lethality'], ('Undermine', {'atk_siege':6,'lethality':5})),
            ('Packmaster', ['Deep Packs:load','Gold Sense:gather_gold','Mule Train:march_speed'], ('Bottomless Packs', {'load':20})),
            ('Engineer', ['Riveted Frames:hp_siege','Iron Plating:def_siege','Tripwires:trap_atk'], ('Fortified Engines', {'hp_siege':6,'def_siege':6}))],
 'GARRICK': [('Bastion', ['Plate Discipline:def_infantry','Shieldwall:red','Iron Resolve:hp_infantry'], ('Unyielding Wall', {'red':5})),
             ('Warden', ['Wall Wardens:trap_hp','Murder Holes:trap_atk','Rampart Drill:def_archers'], ('Killing Fields', {'trap_atk':12,'trap_hp':12})),
             ('Vanguard', ['Forward March:atk_infantry','Bastion Phalanx:skill_infantry','Spear Points:lethality'], ('Phalanx Push', {'atk_infantry':6,'skill_infantry':10}))],
 'VAELEN': [('Beastbane', ['Monster Lore:monster','Hunting Lance:atk_cavalry','Flank Skewer:skill_cavalry'], ('Apex Hunter', {'monster':20})),
            ('Tracker', ['Fast Trail:march_speed','Trophy Packs:load','Camp Hunter:gather_food'], ('Trophy Haul', {'load':12,'march_speed':6})),
            ('Lancer', ['Couched Lance:flank','Barding:hp_cavalry','Hide Armour:def_cavalry'], ('Impaling Charge', {'flank':6,'atk_cavalry':5}))],
 'LYRA': [('Storm', ['Stormfletch:atk_archers','Pinning Rain:skill_archers','Lightning Tips:lethality'], ('Tempest Quiver', {'skill_archers':12,'atk_archers':5})),
          ('Pinning', ['Pin the Line:vs_infantry','Windbreak:def_archers','Gale Ward:red'], ('Pinned Down', {'vs_infantry':8})),
          ('Skyward', ['Featherlight:hp_archers','Tailwind:march_speed','Storm Muster:march_cap'], ('Eye of the Storm', {'hp_archers':6,'red':3}))],
 'SERAPHINA': [('Hexcraft', ['Void Bolt:atk_mages','Spell Pierce:pierce_mages','Void Nova:skill_mages'], ('Null Crown', {'pierce_mages':8,'atk_mages':4})),
               ('Ward', ['Hex Ward:hp_mages','Shadow Veil:def_mages','Null Field:red'], ('Void Mantle', {'red':4,'hp_mages':5})),
               ('Curse', ['Bleeding Hex:lethality','Hex of Weakness:vs_infantry','Dark Chant:skill_mages'], ('Withering Hex', {'lethality':6,'skill_mages':8}))],
 'TORVIN': [('Gearwright', ['Tuned Springs:atk_siege','Steel Housing:def_siege','Spare Parts:hp_siege'], ('Clockwork Bastion', {'atk_siege':5,'hp_siege':5})),
            ('Trapper', ['Spring Traps:trap_atk','Reinforced Snares:trap_hp','Decoy Gears:red'], ('Spring the Trap', {'trap_atk':15})),
            ('Wallsplitter', ['Breaching Bolts:lethality','Breaching Shot:skill_siege','Cart Rigging:load'], ('Breach Charge', {'skill_siege':12,'lethality':4}))],
 'KAELOR': [("Thane's Oath", ['Oathbound Guard:def_infantry','Unbowed:hp_infantry','Iron Wall:red'], ('Unbroken', {'red':5,'hp_infantry':5})),
            ('Iron Judgment', ['Judgment Blade:atk_infantry','Iron Judgment:skill_infantry','Headsman:lethality'], ('Executioner', {'lethality':6,'atk_infantry':5})),
            ('Grand Column', ['Thane Muster:march_cap','Forced March:march_speed','Gate Wardens:trap_hp'], ('Hold the Gate', {'trap_hp':12,'march_cap':3000}))],
 'DRAVEN': [('Dread Riders', ['Dread Lances:atk_cavalry','Encircle:flank','Dread Stampede:skill_cavalry'], ('Trample', {'flank':8,'skill_cavalry':8})),
            ('Warlord', ["Warlord's Call:march_cap",'Black Barding:hp_cavalry','Dread Plate:def_cavalry'], ('Grand Host', {'march_cap':4000})),
            ('Terror', ['Fearsome Charge:vs_infantry','Cruel Blades:lethality','Dread Presence:red'], ('Dread Aura', {'red':3,'vs_infantry':5}))],
 'SYLVA': [("Hawk's Eye", ['Marked Prey:lethality','Hawk Draw:atk_archers','Heartseeker Barrage:skill_archers'], ('Deadeye', {'lethality':8})),
           ('Ranger', ['Ranger Leathers:def_archers','Forest Born:hp_archers','Silent Step:march_speed'], ('Vanishing Step', {'red':4,'march_speed':6})),
           ('Huntress', ['Beast Hunter:monster','Game Bags:load','Woodcraft:gather_timber'], ('Heartseeker Hunt', {'monster':15,'atk_archers':4}))],
 'MALAKOR': [('Runebound', ['Rune Fire:atk_mages','Arcane Cataclysm:skill_mages','Rune Pierce:pierce_mages'], ('Rune Storm', {'skill_mages':12,'pierce_mages':4})),
             ('Glyphward', ['Ward Glyphs:hp_mages','Stone Glyphs:def_mages','Glyph Traps:trap_hp'], ('Aegis Glyph', {'red':4,'def_mages':5})),
             ('Arcanist', ['Soul Rend:lethality','Binding Runes:vs_infantry','Blink Runes:march_speed'], ('Cataclysm', {'atk_mages':6,'lethality':4}))],
 'VULKAN': [('Ironmaw', ['Maw Riders:atk_cavalry','Maw Guard:atk_infantry','Sovereign Cleave:skill_cavalry'], ('Sovereign Fury', {'atk_cavalry':5,'atk_infantry':5})),
            ('Sovereign Host', ['Endless Ranks:march_cap','Iron Hide:hp_infantry','Iron Steeds:hp_cavalry'], ('Endless Legion', {'march_cap':5000})),
            ('Warbringer', ['Pincer:flank','Ironmaw Hide:red','Rending Strikes:lethality'], ('Unstoppable', {'red':4,'flank':5}))],
 'AURELIA': [("Empress's Gaze", ['Crimson Sorcery:atk_mages','Royal Archers:atk_archers','Piercing Gaze:pierce_mages'], ('Crimson Eclipse', {'atk_mages':5,'atk_archers':5})),
             ('Imperial Guard', ['Court Wards:hp_mages','Guard Archers:hp_archers','Imperial Aegis:red'], ('Sovereign Aura', {'red':5})),
             ('Court', ['Royal Roads:march_speed','Tribute Wagons:load','Imperial Levy:march_cap'], ('Imperial Decree', {'march_speed':8,'march_cap':3000}))],
}
RAR = [1.0, 1.25, 1.5, 1.75]
TIER = [1.0, 1.2, 1.5]
MAX = [5, 4, 3, 1]; COST = [1, 2, 3, 8]
def rnd(k, v): return int(round(v / 50.0) * 50) if k == 'march_cap' else round(v, 1)
rows = []
for hero, branches in T.items():
    m = RAR[R[hero] - 1]
    for bi, (bname, nodes, (aname, aeff)) in enumerate(branches, 1):
        for ti, spec in enumerate(nodes):
            name, key = spec.split(':')
            b = BASE(key); assert b, key
            rows.append((hero, f'B{bi}T{ti+1}', bi, bname, ti + 1, name, MAX[ti], COST[ti], {key: rnd(key, b * TIER[ti] * m)}, False))
        rows.append((hero, f'B{bi}T4', bi, bname, 4, aname, 1, COST[3], {k: rnd(k, v * m) for k, v in aeff.items()}, True))
def q(s): return "'" + s.replace("'", "''") + "'"
vals = ',\n'.join(f" ({q(h)}, {q(k)}, {b}, {q(bn)}, {t}, {q(n)}, {mx}, {c}, {q(json.dumps(e))}::jsonb, {str(a).lower()})"
                  for h, k, b, bn, t, n, mx, c, e, a in rows)
print(len(rows), 'rows')
open('seed.sql', 'w').write(vals)
