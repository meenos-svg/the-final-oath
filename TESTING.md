# Crownfall test queue

Things built but not yet tested on a real phone. Tick them off as you go.
Most need a second Google account (a friend or a second phone).

## Alliances (SQL part 5)
- [x] Create an alliance (Herald posts "founded")
- [x] Alliance chat sends and shows up
- [x] Request aid appears in the aid list
- [ ] Second account joins an open alliance
- [ ] Invite a lord to an invite-only alliance; they accept / decline
- [ ] Donate to someone else's aid request (resources move, donor gets honor)
- [ ] Contribute to alliance tech (costs 150 gold, XP goes up, levels at the bar)
- [ ] Promote / demote an officer
- [ ] Transfer leadership, then leave
- [ ] Kick a member
- [ ] Leader alone leaves → alliance disbands

## War (SQL part 6)
- [ ] Gather from a resource site: troops leave, come back with the reward
- [ ] Raid a Shadow Bastion: report shows in the War Room with losses and plunder
- [ ] Recall a march before it lands: troops come home
- [ ] A 4th march is refused (3 slots)
- [ ] Raid a shielded player is refused
- [ ] Raid an unshielded second account: both lose troops, loot moves, both see a report (theirs says DEFENSE)
- [ ] Attacking drops your own Peace Shield
- [ ] Defender's alliance chat gets a Herald message about the raid
- [ ] Launch a rally: alliance chat shows the WAR RALLY call
- [ ] Second account joins the rally (sends all troops at home)
- [ ] Leader taps Launch Strike: rally shows as LAUNCHED with a countdown
- [ ] Rally lands: report for both, loot split by power sent
- [ ] Your march lands while your app is closed: report is there next time you open it

## Painted realm maps
- [ ] Each realm shows its painted map (Crownlands green, Aether Reach misty, Emberfall volcanic)
- [ ] Bastions, nodes and landmarks sit on land, not in lakes or lava
- [ ] Zooming in still looks sharp enough
- [ ] No castles in lakes, lava or mountains (existing ones were moved)
- [ ] Relocating / camping / raising a stronghold in water or lava is refused with a clear message

## Painted map sprites
- [ ] Castles show as painted castles (small keep → stone castle at Keep 6 → grand citadel at Keep 13)
- [ ] Coloured pennant on each castle: gold you, blue alliance, red others; green dome when shielded
- [ ] Shadow Bastions are the purple ruin; the Obsidian Citadel is the volcano fortress
- [ ] Strongholds use the painted fortress with siege ring, aid beacon and wall bar still showing
- [ ] Landmarks (mine, quarry, lumberyard, granary, shrine), resource sites and visitor camps are painted too

## Avatars (SQL part 14)
- [x] Tap the circle at top-left → picker opens
- [x] Pick a crest: it shows in the top bar with the Keep level badge
- [ ] Pick Google: your Google photo shows
- [x] The 10 painted portraits appear in the picker and look right in the top bar
- [x] Your photo (SQL part 17): pick a photo from the phone → it becomes your avatar; others see it on your castle
- [ ] Tap another castle on the map: their avatar shows in the sheet

## Lord profiles (SQL part 16)
- [ ] Tap your avatar → your profile: title, alliance, realm, motto, honor bar, war record
- [ ] Edit motto, rename and change avatar from your profile
- [ ] Tap another castle → View profile → their card (AI lords show their motto)
- [ ] Alliance roster rows show avatars and open profiles
- [ ] As leader/officer, Invite to alliance from an unaffiliated lord's profile

## Citadel
- [ ] Chimney smoke and building colours look right on your phone

## Strongholds & pacts (SQL part 7)
- [x] Leader long-presses the map → raise stronghold (3,000 Stone, 2,000 Gold); it appears for everyone
- [ ] Too close to a bastion/castle/other stronghold is refused
- [x] Member reinforces the stronghold; their name shows under Defenders
- [ ] Withdraw my troops brings them home instantly
- [x] Call for aid works (still to check with a 2nd account: outsider can't reinforce; after Call for aid they can (shows "relief"), gold beacon on the map)
- [ ] Enemy Siege: walls drop, red ring pulses, Herald tells the alliance (and pact allies)
- [ ] Enemy rally on a stronghold
- [ ] Walls hit 0 → stronghold falls, garrison comes home, attacker gets 1,500 gold (rally: 3,000 shared)
- [ ] 30 minutes with no attacks → walls repaired, siege and call for aid end
- [ ] Offer a pact from the Pacts tab; other leader accepts → both chats get "SEALED"
- [ ] Pact allies can't raid each other's castles or strongholds; can reinforce each other
- [ ] End a pact

## Realms & expeditions (SQL part 8)
- [ ] Realm chips at the top of the map switch between Crownlands, Aether Reach and Emberfall Wastes
- [ ] Each realm has its own landscape, kingdoms and strongholds
- [ ] In another realm, long-press → Expedition dialog → camp appears faded, then solid after ~90s
- [ ] From the camp: raid a bastion / gather; survivors return to the camp, loot goes home
- [ ] Raid a local kingdom from the camp
- [ ] Raiding a kingdom in another realm from home is refused ("Set up a camp there first")
- [ ] A local raids your camp: if they win, the camp is routed and survivors come home
- [ ] Recall: banner counts down, troops arrive home
- [ ] Alliance leader camped abroad can raise the stronghold in that realm
- [ ] Rally button is hidden abroad
- [ ] New accounts land in the emptiest realm

## Landmarks & territory (SQL part 9)
- [ ] Six landmarks per realm on the map (mine, quarry, lumberyard, granary, cold mine, shrine)
- [ ] Territory zones tint around castles, strongholds and held landmarks (gold you, blue alliance, red rivals)
- [ ] Defeat a landmark's guardians → it flies your alliance banner, your survivors become its garrison
- [ ] Alliance member reinforces a held landmark
- [ ] After a while the garrison gets paid (check gold/stone/etc. go up); the Shrine raises alliance tech XP
- [ ] Withdraw my troops pays your share and brings them home
- [ ] A rival alliance attacks it: if they win it changes hands and the old garrison goes home
- [ ] Capture a landmark in another realm from your camp

## AI lords (SQL part 12)
- [ ] Six AI lords per realm appear on the map with "(AI)" after their name
- [ ] Their marches move around the map (gathering, bastions, landmarks)
- [ ] Each realm's bot alliance ([IRON], [MIST], [ASH]) holds a couple of landmarks; you can take them
- [ ] Raid a weak AI lord (Keep 2-3): loot and a battle report
- [ ] After you raid a bot, it may strike back within a day
- [ ] AI lords never attack you while your Peace Shield is up

## Red Dragon world boss (SQL part 18)
- [ ] A red dragon with a health bar shows on the map in your realm (it's also first in the target strip)
- [ ] Tap it: the sheet shows level, HP, "flies off in", the hoard and a damage estimate
- [ ] Strike it: the army marches, the HP drops, some troops come home burned, and the report says STRUCK
- [ ] Sound a War Rally on it: alliance members can join; the rally hits harder
- [ ] The leaderboard lists lords and alliances by damage; tapping a lord opens their profile
- [ ] Kill it: everyone who hit it gets resources by share, the killer gets bonus gold, and the alliance chat announces it
- [ ] After a kill, the map says when the next dragon lands (2 hours later, one level higher)

## New troops & army mix (SQL part 19)
- [ ] Barracks shows two tabs, Oathsworn Infantry and Ironwall Pikemen; Pikemen are locked (🔒) until Barracks Lv 3
- [ ] Keep shows Emberveil Mages, locked until Keep Lv 5; once unlocked you can train them
- [ ] The Keep's garrison chips show Pikemen and Mages
- [ ] Every march sheet has one slider per troop type plus All / Half / None
- [ ] Send only Pikemen or only Mages on a raid: it marches (no "select at least 1 troop" error)
- [ ] Battle reports show "Army mix +X%" or "-X%" (e.g. Pikemen into a cavalry-heavy lord = big plus)
- [ ] Recalled marches, rallies and expeditions bring Pikemen and Mages home

## Drill Grounds (SQL part 20)
- [ ] A new teal building, "Drill Grounds", stands in the citadel left of the Ashbow Range (placeholder art)
- [ ] Tap it: it shows the current batch size (250 at Lv 1) and the next level's
- [ ] Upgrade it: the training slider in the Barracks, Stables etc. now goes higher (+50 per level)
- [ ] Training a big batch works and the server doesn't cut it back to 250

## Notifications (phone-side)
- [ ] Your own Lord profile has a SETTINGS section with a Notifications switch and 4 alert types
- [ ] Turning Notifications on asks for permission (Android 13+); "Allow notifications" shows if you refused
- [ ] Start training, close the app: "Troops ready" arrives when the timer ends
- [ ] Start an upgrade, close the app: "Upgrade complete" arrives on time
- [ ] Send a raid, close the app: about 40 s after arrival you get "Victory at …" / "Defeat at …"
- [ ] Have someone (or an AI lord) attack you while the app is closed: "Your kingdom is under attack!" within ~15 min
- [ ] An alliance mate calls a War Rally while you're away: you get a rally alert
- [ ] A dragon landing in your realm sends an alert
- [ ] Turning a type off stops that alert; no alerts pop while the game is open on screen

## Alliance hub (SQL part 21)
- [ ] Alliance screen opens on a new Home tab: stats, territory, recent battles; tabs scroll sideways
- [ ] R4/R5 can pin an announcement; it shows on Home and at the top of Chat; R1–R3 can't
- [ ] Chat shows avatars, your messages on the right, joins/research as small gold lines, rallies/aid as banners
- [ ] Leader: Home → Settings changes name, motto, crest colour and open/ask-to-join
- [ ] With "ask to join" on, a lord outside sees "Ask to join"; the request appears in Members for R4/R5 with Accept/Decline
- [ ] Members tab: rank badges R1–R5, online dot, "seen 2h ago", sort by Rank/Power/Active/Given
- [ ] Tap a member: aid given, research, rallies, dragon damage; R4/R5 can set R1–R3
- [ ] Rankings tab lists top alliances (all realms / my realm), yours highlighted

## Building action bubbles
- [ ] Tap a building: bubbles pop above it (Info, Upgrade, Speed Up, plus Recruit on Barracks/Stables/Range/Foundry/Keep)
- [ ] Tap the same building or empty ground: the bubbles close
- [ ] Upgrade starts the upgrade straight away (green when you can afford it); if you can't, it opens the panel to show why
- [ ] Speed Up is dim unless that building is upgrading or training; when lit it speeds that timer
- [ ] Info and Recruit open the building's panel

## Construction effects
- [ ] While a building upgrades, timber scaffolding stands in front of it, dust puffs roll off its base and little hammer sparks flash
- [ ] When the upgrade finishes (or is sped up) the scaffolding and dust disappear
- [ ] The scaffolding is animated (dust swirls round it) while upgrading
- [ ] When the upgrade finishes, the scaffold shakes apart in a dust burst that fades to reveal the upgraded building

## Building info
- [ ] Tap a building → Info: a full screen opens with its picture, Lv x/25, what it does and its BONUSES at your level (green = what the next level adds)
- [ ] MORE INFO opens a parchment chart of all 25 levels with your current level highlighted
- [ ] Back / ✕ closes it

## Research Academy (SQL part 22)
- [ ] The painted Research Academy stands on the grassy plot by the north wall (4 looks: Lv 1, 5, 10, 15)
- [ ] Tap it: bubbles include Research; it opens the Research screen with Basic / Advanced / Superior tiers
- [ ] Advanced shows "Unlocks at Academy Lv 5", Superior "Lv 10"; you can't research past the Academy's level
- [ ] Tap a research: effect now and next (green), cost, time; Research starts it and a blue timer pill appears
- [ ] Speed Up finishes it (hourglass or 100 gold); finishing on its own works too
- [ ] Crop Rotation etc. raise the harvest numbers; Masonry/Drill Doctrine shorten timers; Cartography shortens march ETAs
- [ ] Weapon Forging raises attack power on raids and rallies; Dragonlore raises dragon damage

## Watchtower and scouting (SQL part 23)
- [ ] The tall tower on the east wall now has a "Watchtower Lv.1" label; tapping it shows Info, Upgrade, Speed Up and Reports
- [ ] Upgrading it shows scaffolding over the tower
- [ ] Info lists what scouts can see and the level that unlocks each part
- [ ] On the Realm map, an enemy castle shows "Scout • N Gold"; allies, your own castle and shielded castles don't
- [ ] Scouting takes the gold and opens a report; Watchtower Lv 1 shows only keep/power/alliance, the rest is locked
- [ ] Higher levels add rough then exact resources, army size, troops by type, buildings, research, activity
- [ ] The scouted lord sees "X scouted you" in their own Reports list

## Daily quests and login rewards (SQL part 24)
- [ ] Opening the app shows Daily Quests with the login calendar; Collect Day 1 gives the reward, then it says "Come back tomorrow"
- [ ] A 📜 button sits top-right on the Citadel with a red number when something can be claimed
- [ ] Collecting, starting upgrades, training, research, sending marches, scouting and alliance chat all move their quest bars
- [ ] Claim gives the reward (bigger with a higher Keep); after 5 claims the Daily Chest opens (3 hourglasses + gold)
- [ ] Quests reset at midnight UTC (7 PM Eastern); missing a login day restarts the calendar at Day 1

## Iron Crown wave 1: Field Hospital, Castle Wall and traps (SQL part 25)
- [ ] A painted Field Hospital (tents → infirmary → stone hospital → green-flamed sanctum) stands on the plot left of the Gold Mint; the front gate tower is the Castle Wall
- [ ] Hospital drawer shows beds used / total and a Heal all button with its cost
- [ ] Wall drawer shows defence, trap room and three traps; Oil unlocks at Wall 4, Crossbows at Wall 7; +10 / +50 / Max build them
- [ ] After a raid on your castle, most of your lost troops appear as wounded (while beds are free) and some traps are gone
- [ ] Attacking: about half your losses come home wounded; war room lines say "N wounded to hospital" and "N traps lost"

## Iron Crown wave 2: troop tiers T1–T5 (SQL part 26)
- [ ] Each troop card shows its tier (e.g. "Oathsworn Infantry • T1") and power per unit at that tier
- [ ] The tier box says what the next tier gives and costs; Promote is blocked until the building reaches Lv 5 / 10 / 15 / 20
- [ ] Promoting raises your power right away; training that troop then costs 40% more per tier
- [ ] Armies you send hit harder with higher tiers (attack power in battle reports goes up)

## Iron Crown wave 3: gear and the Forge (SQL part 27)
- [ ] A painted Forge (open smithy → timber smithy → forge hall → lava war-forge) stands on the plot between the Hospital and the Farmstead
- [ ] Its drawer lists 6 gear slots with rarity colours; Forge Common weapon at Forge Lv 1, helm at 2 … talisman at 6
- [ ] Refining to Rare/Epic/Legendary/Sovereign needs Forge +4 levels per step and costs ×1.65 each time
- [ ] Gear bonus line shows attack / defence / vs-strongholds %; power goes up after forging
- [ ] Attacks hit harder with attack gear; castle defence is stronger with helm/armor

## Iron Crown wave 4: lord level and talents (SQL part 28)
- [ ] Your own profile has a "Lord Talents" button; the screen shows lord level, honor to next level and free points (2 per level)
- [ ] +1 on a talent spends a point; ranks stop at 10; with no points left the buttons grey out
- [ ] Masons / Drillmasters / Logistics shorten build, training and march times; Stewards raise harvests
- [ ] Warlord and Siege Master raise attack; Shieldwall raises castle defence; Surgeons add hospital beds
- [ ] Reset all talents costs 1,000 Gold and gives every point back

## Iron Crown wave 5: the Campaign (SQL part 29)
- [ ] A 🗺 button under the 📜 Quests button opens the Campaign: next stage card plus all 30 stages in 6 chapters
- [ ] The card shows your army vs the enemy, odds, what the enemy fields and what beats it, and the reward
- [ ] Attack: a win moves you to the next stage and pays the reward (bosses every 5th: double + hourglasses)
- [ ] Some troops are lost either way and about half return wounded; the battle shows in the War Room as CAMPAIGN

## Iron Crown wave 6: weekly events (SQL part 30)
- [ ] A 🏆 button under 🗺 opens this week's event: name, how to score, your points and rank, time left
- [ ] Doing the event's action (train / build+research / battles / collecting) adds points
- [ ] Three chests open in order at the milestones (2/4/8 hourglasses + gold; chest 3 adds 200 honor)
- [ ] Leaderboard lists the top 20 with you highlighted; the event switches every Sunday 7 PM Eastern (Monday 00:00 UTC)

## Iron Crown wave 7: the Storehouse (SQL part 31)
- [ ] A painted Storehouse (shed → warehouse → vault → black treasury) stands on the west plot inside the front gate
- [ ] Its drawer shows the safe amount per resource and how much of each is at risk
- [ ] Raids and rallies on your castle only take from what's above the safe amount

## Iron Crown wave 8: Throne War (SQL part 32)
- [ ] The Ancient Shrine landmark is now the Ancient Throne; its sheet has a Royal Court button
- [ ] Royal Court shows the King (leader of the holding alliance) or "The throne stands empty"
- [ ] As King: Grant / Change / Revoke the six titles by typing a lord's name from your realm
- [ ] Title effects: Marshal +15% attack, Warden +15% defence, Architect +20% build & production, and the three debuffs
- [ ] When another alliance takes the Throne, all titles fall

## Player data lockdown (SQL part 33)
- [ ] After running part 33 and updating the app, your own castle, resources, troops and timers still load normally
- [ ] Enemy castles on the Realm map show "DEF ? • scout" instead of their troop strength; power and keep level still show
- [ ] Scouting still reveals what your Watchtower level allows
- [ ] Alliance members, rankings, chat, rallies and notifications still work

## Event leaderboard prizes (SQL part 34)
- [ ] The event screen lists prizes for 1st, 2nd, 3rd and 4th–10th
- [ ] After the week turns over (Sunday 7 PM Eastern) the top 10 receive hourglasses, gold and honor within ~10 minutes
- [ ] The event screen then shows a LAST WEEK podium and, if you placed, "You finished #N and won …"

## First-time tutorial (SQL part 35)
- [ ] A brand-new lord sees a "Getting started" card: Welcome → Build → Train → Quests → Realm → Claim
- [ ] Each step moves on by itself when you do it (collect, start an upgrade, start training, open 📜, open the Realm tab)
- [ ] Claim reward gives 5 hourglasses and 5,000 of each resource and the card disappears for good (also on other phones)
- [ ] "Skip tour" hides it with no reward; lords with Keep 3+ never see it

## Painted Drill Grounds
- [ ] Drill Grounds shows the new painted yard: fenced dirt yard (Lv 1), stone yard (5), walled court (10), obsidian war court (15)

## New citadel map (open ground)
- [ ] The citadel background no longer has painted plots; every building sits on open ground on its own platform
- [ ] Inner court: Alliance Hall, Academy, Drill Grounds, Archery, Siege Foundry, Storehouse, Forge; west ring: Field Hospital; east ring: Barracks, Mint, Quarry, Stables, Timber Mill, Farmstead
- [ ] The Keep castle still sits on its stepped foundation; Watchtower and Castle Wall taps still work
- [ ] Buildings at high levels don't cover each other badly

## Automatic resources (SQL part 36)
- [ ] No Collect All button and no gold bubbles on the Farmstead, Timber Mill, Quarry or Gold Mint
- [ ] The resource numbers at the top keep rising, and after closing and reopening the app they're still there (banked by the server)
- [ ] Resource buildings' drawers say "Collected automatically"
- [ ] Daily quests show "Fortify the walls: build 20 wall traps" instead of "Collect resources 3 times"
- [ ] The tutorial no longer has a "Gather the harvest" step

## Mail (SQL part 37)
- [ ] The bottom bar has a 5th tab, **Mail**, with a red count when something is new
- [ ] Mail opens with five folders across the top: Messages, War, Scout, Alliance, System
- [ ] System has "Your Mail has arrived" (and "Welcome to Crownfall" for a brand-new lord)
- [ ] ✎ → write to another lord by name → they see it under Messages, bold until opened; Reply fills in "Re: ..."
- [ ] A wrong name says "No lord named ..."; Delete removes a letter from your inbox
- [ ] War shows your battle reports; Scout shows reports (tap opens the full report); Alliance shows rallies, aid and notices (no chat)
- [ ] Opening War, Scout or Alliance clears its red count
- [ ] Event prize winners and newly titled lords get a System letter

## New Lord Profile
- [ ] Tap your avatar: a full-screen profile opens with the great hall behind, a banner and the lord (placeholder silhouette until the painted lord arrives)
- [ ] Your 6 Forge pieces sit down both sides in their rarity colour; locked ones show 🔒 and "Forge N"; a blue ▲ means you can forge it now
- [ ] Tap a piece: its bonus now and next, the cost, and a Forge button
- [ ] Power ribbon under the lord; rank plaque (Squire, Knight…) on the red banner
- [ ] Blue bar = lord level progress; gold bar = honor to the next title; motto along the bottom (tap to edit)
- [ ] Bottom row: War Record, Talents (shows free points), Avatar, Settings
- [ ] Another lord's profile: their avatar, win rate and stats instead of gear; Mail opens the Mail tab with a letter to them

## Choose your lord (SQL part 38)
- [ ] On your profile, tap the lord (or "⇄ Change lord"): the Choose Your Lord screen opens
- [ ] Pick a lord → "Become …" → your profile shows them; reopen the app and they're still chosen
- [ ] Another player opening your profile sees the lord you chose

## Floating top and bottom bars
- [ ] On the Citadel, the estate fills the whole screen; the top bar (portrait, resources, power) and bottom bar float over it with no solid box
- [ ] Portrait shows keep level and a small blue lord XP bar; tapping it opens your profile
- [ ] Quests, Campaign and Events bubbles on the right have labels under them
- [ ] Bottom bar: the map tile on the left goes Citadel → Realm (shows "Realm") and back (shows "Citadel"); then Lord, Alliance, War Room, Mail (red count)
- [ ] In an alliance, the newest chat line shows above the bar; tapping it opens the Alliance tab
- [ ] Other tabs (Realm, Alliance, War Room, Mail) still fit between the bars
- [ ] Realm map also fills the whole screen under the floating bars, with Quests/Campaign/Events bubbles on the right
- [ ] Realm bottom: X/Y of the middle of the screen updates as you drag; tap it → Go to coordinates → the map jumps there; Return brings you home
- [ ] Realm left tools: Targets (nearest first, with the colour legend; tap one to fly to it and open it), Realms (if more than one), Court

## Training Hall
- [ ] Tap a troop building's Recruit bubble (or "Open Training Hall" in its panel): a full-screen hall opens
- [ ] The troop stands on a stone dais (big emblem until painted troops arrive); Owned count and Battle matchups on the left; banner with power, tier strength and train time on the right
- [ ] ◀ ▶ step through all six troops; locked ones are greyed with how to unlock
- [ ] Tier strip I–V: reached tiers bright, current ringed in gold, locked ones grey; ⇧ opens Promote (cost, what it gives)
- [ ] Cost grid turns red when short; ⊘ − slider + ⇈ set the batch (⇈ = most you can afford)
- [ ] Train starts the timer; Quick Train trains and finishes at once with an hourglass (or gold)

## VIP (SQL part 39)
- [ ] First open of the day: "Daily login: +100 VIP points and a day of VIP!"; next day in a row gives 120, then 140…
- [ ] Top bar shows a ♛ VIP badge next to power (gold when active); tap → VIP screen
- [ ] VIP screen: red banner (level, active time left, points, streak, tomorrow's points), 1–10 track, progress bar to the next level
- [ ] Activate / Extend VIP: 1 day (5 ⌛ / 400 gold) or 7 days (30 ⌛ / 2,800 gold)
- [ ] "VIP n »»» VIP n+1" comparison pages with ‹ › and dots; new bonuses show +0 on the left and ⬆ green on the right
- [ ] With VIP active and a build almost done, the build speed-up says "Free (VIP)" and finishes it for free

## Chat (SQL part 40)
- [ ] Tap the chat line above the bottom bar: Chat opens with World / Kingdom / Alliance / Rooms tabs on a parchment page
- [ ] World is everyone; Kingdom is lords of your realm; Alliance is your alliance chat; messages show avatar, VIP badge, (TAG)Name, time; yours sit on the right
- [ ] Date pills between days; system notes (room joins/leaves) as grey pills
- [ ] Rooms: empty page says "Tap to create a new chat"; create with a name, tick friends and/or type names (commas); up to 30 lords
- [ ] Inside a room: member names on top, ＋ Add more lords, Leave; unread counts on the Rooms tab and each room
- [ ] ≡ menu: My Friends (profile / remove), Add Friend, Requests (accept / no, red count), Block Users (blocked lords' messages disappear), Create Chatroom
- [ ] Tap an avatar to open that lord's profile

## Quick Find overview
- [ ] On the Citadel, a » tab sits on the left edge with a red count of things waiting for you
- [ ] Tap it: the Overview panel slides out with Military / Daily / To-do tabs (tap outside or « to close)
- [ ] Daily: construction queue (busy with time left, or idle + what you can upgrade), each training building, research, wall traps, forge, daily quests, campaign, event, VIP
- [ ] Military: heal wounded, man the walls, 3 march slots (busy with time left or free), troop promotions ready, lord talent points
- [ ] To-do: UTC clock and only what's idle or ready; "No tasks pending" when you're all caught up
- [ ] Every Go jumps straight there (building panel, Training Hall, research, quests, realm map, talents, VIP)

## Mail and reports on parchment
- [ ] Mail tab is a parchment page listing Message, Alliance, Battle Report, Scout Report, Events, System, then a Reports section (Dragon Report, Harvest Report), each with an icon tile, unread count and ›
- [ ] Tap a folder to open it; the back arrow (or phone back) returns to the list; ✎ writes a letter
- [ ] Battle Report opens a full report: Victory/Defeat, date, banner, attacker vs defender with power, losses, wounded, traps, army mix, plunder
- [ ] Scout Report opens the new parchment report: Target (name, X/Y, keep, power), Resources Available for Plunder, City Defense, Garrison, Buildings, Research, Under Way; locked sections say which intel level opens them
- [ ] 🗑 removes a report from your list (this phone); ☆/★ stars it and starred reports stay at the top

## Detailed battle reports (SQL part 41)
- [ ] After a new battle, its report shows: "My troops attacked (TAG)Name's Castle!", Battle Position X/Y, date
- [ ] Resources plundered (or lost / "your walls held")
- [ ] Red Attacker VS blue Defender with avatars, X/Y, kills and a ★WIN badge
- [ ] "Why You Won / Why You Lost": attack vs defence power bar and plain reasons (strength, army mix, bonuses, tiers, wall, traps)
- [ ] Each team: kills, losses, wounded, survivors (and trap losses for the defender)
- [ ] Armies: every troop type sent → came back for both sides
- [ ] Attack Bonuses (research, talents, gear, title, VIP, alliance tech, tiers, army mix) and Castle Defences (wall, keep, traps, defence bonuses, tiers)
- [ ] Older reports still open and say full details are recorded from now on

## Scouting and attacking on the realm map (SQL part 42)
- [ ] Tap an enemy castle: a ring opens around it with User Info, Scout, Attack and Declare War (rally), name and X/Y below; tap elsewhere to close
- [ ] Scout: a scout rider walks a green dotted line to the castle with a "Scouting …" timer pill; when they arrive the scout report opens
- [ ] Attack opens the army picker; after marching, a green dotted line runs to the target with a rider walking along it
- [ ] Top-left pill: "To X:… Y:…", time left, orange progress bar and Speed up
- [ ] Speed up: Faster Pace (2 ⌛, −50%), Fast Pace (1 ⌛, −25%), or Recall army
- [ ] On arrival: fire and smoke over the castle for a few seconds, "My troops attacked …!" notice on the left, and the battle report arrives in Mail
- [ ] Resource sites show Gather; your own castle shows My Castle
- [ ] Scout on the ring opens a parchment Scout window: avatar, name, coordinates, scout cost (gold) and scout time; Scout sends the rider
- [ ] Attack / Gather opens the Dispatch screen: your lord's blue banner and the target's red banner, Front Line (infantry, pikemen) and Damage Dealing troops with tier numeral, slider, −/+ and a number box
- [ ] Bottom: troops sent / at home (✕ clears), carry capacity, Fast Pick (everyone) and Dispatch with march time

## Academy research book (SQL part 43)
- [ ] Academy opens as a book: Resources, Development, Defense and Military circles around what your scholars are studying, each with % done
- [ ] Each opens a tree: circles with x/10, lines to the research they open; maxed names green, locked red with a padlock
- [ ] A branch opens once the research above it reaches Lv 3 (e.g. Saw Blades after Crop Rotation 3)
- [ ] New: Herbology (cheaper healing), Field Medicine (more hospital beds), Fortification (stronger wall), Trapcraft (stronger traps), Iron Discipline (defence of troops at home)
- [ ] The bar at the bottom shows the research under way with Speed Up, or "Research Queue available"

## Field Hospital heal screen (SQL part 44)
- [ ] Run SQL 44 first
- [ ] Get some wounded (lose an attack), then tap the hospital: a "N wounded · Tap to heal" bubble floats over it
- [ ] Ring menu has a red Heal button; it opens the Field Hospital screen
- [ ] Each wounded troop has a row: portrait, tier numeral, number box "/max", slider with − / +
- [ ] Type a number in the box; it can't go over the max
- [ ] Select all / Most I can afford / Clear work; the Food, Gold and ⏱ time at the bottom update
- [ ] Heal (⏱): bubble over the hospital shows "Healing… N" with a countdown
- [ ] When the countdown ends, troops go back to your army and a message pops up
- [ ] While healing, the Heal buttons are greyed out and Speed Up ⌛ finishes it at once
- [ ] Heal Now! (⌛ N): troops are back right away, hourglasses go down
- [ ] Losing a battle while healing: healing troops still take beds
- [ ] Quick Find "Heal" row shows Healing N with the time left

## Building info: what each level unlocks (no SQL)
- [ ] Tap a building → Info: a new UNLOCKS list shows each level, what it opens (troops, tiers, traps, gear, scout intel, research) with ✓ or 🔒
- [ ] Bonuses list has a "Next unlock" row
- [ ] MORE INFO: table titled "<Building> Lv. N", with an Unlocks column, scrolled to your level (highlighted)
- [ ] Farm / Storehouse etc. (nothing to unlock) show no Unlocks column

## Training Hall: arrows step through tiers (no SQL)
- [ ] Open a troop building's Training Hall: ◀ ▶ now step Tier I → V of the same troop (greyed at the ends)
- [ ] Tapping a tier medal jumps to it; your tier says "Yours"
- [ ] Banner shows power for the tier you're looking at; art is grey for tiers above yours
- [ ] Higher tier: message says which building level unlocks it; the next tier has a Promote button
- [ ] Lower tier: message says new troops train at your tier; "◀ Tier N" button takes you back
- [ ] Barracks shows Infantry / Pikemen tabs at the top to switch troop

## Battle reports: both sides in full (SQL part 45)
- [ ] Run SQL 45 first
- [ ] New battle report has a "Battle Stats" panel: attacker (red) left, defender (blue) right — lord level, troops, power, kills, losses, wounded, survivors, power lost, tiers, army mix, attack and defence bonus
- [ ] Attack Bonuses and Defence Bonuses each show both lords side by side, source by source
- [ ] Attacker's Army and Defender's Army list each troop with its tier, fought / lost / left
- [ ] Castle attacks also show wall & keep, traps and traps lost
- [ ] Old reports still open (missing numbers show "—" and a note)

## Round-by-round battles (SQL part 46, four files p46a → p46d)
- [ ] Run p46a, p46b, p46c, p46d in order
- [ ] Attack a castle: report shows Casualties (survived / slightly wounded / hospitalized / dead) for both sides
- [ ] Buff Comparison bars: attack, defence, health, damage dealt, damage reduction, tier strength
- [ ] Troop Survival bars per troop with tier, alive / fought and kills
- [ ] Wall & Traps: wall HP before → after, round it broke, traps fired, trap kills, traps smashed by siege
- [ ] "Round by Round" opens and lists every round (kills, flanks, wall, traps)
- [ ] Bring siege: the wall goes down and traps stop; attack without siege: traps keep firing
- [ ] Bring cavalry against archers/mages: flanks show up in the rounds
- [ ] Defender's traps go down after a battle (fired + smashed), wounded land in both hospitals
- [ ] Raid a camp and run a rally on a castle: same round-by-round report
- [ ] Bastions, strongholds and gathering still work as before
- [ ] Castle Wall info shows Wall HP per level; Keep shows Defender Health

## More estate production (SQL part 47)
- [ ] Run p47.sql first
- [ ] Farm info: Lv 10 shows +56,000 per hour (was 2,560 shown / 25,600 real)
- [ ] Resource drawer "+N / hr" matches how fast the top bar actually climbs
- [ ] Leave for a long time (over 8 hours), come back: all of it was added, no cap
- [ ] Scout an inactive lord: their resources keep growing hour by hour

## Stackable Peace Shields (SQL part 48)
- [ ] Run p48.sql first
- [ ] Top bar has a shield chip: "+" when off, time left when on; tap it to open Peace Shield
- [ ] Buy 8 hours (10K Gold), then 24 hours (25K Gold): time adds up (32h), shown as "1d 8h"
- [ ] 3 days costs 3 hourglasses
- [ ] Each option shows "Total after: …"; past 30 days it says "Shields stack up to 30 days"
- [ ] War Room shield card has the same options
- [ ] Attacking someone drops the whole shield
## VIP Store (SQL part 49)
- [ ] Run p49.sql first
- [ ] VIP screen has a third button: "♛ Store" (or "🔒 Store" when VIP is off)
- [ ] With VIP off the store shows a Closed sign with Activate VIP
- [ ] With VIP on: buy an Hourglass, gold goes down, "Today: x / y left" counts down
- [ ] Items above your VIP level show 🔒 VIP n and can't be bought
- [ ] Sold-out items grey out; limits reset after midnight UTC
- [ ] Field Surgeon heals up to 1,000 wounded; Royal Ward adds 8h shield

## Gear art and the Armory (no SQL)
- [ ] Forge drawer: "Open the Armory" opens a full screen with the forge banner and armoury backdrop
- [ ] Six pieces in rarity frames, all with painted art
- [ ] Unforged pieces show greyed art; locked ones a 🔒 with the Forge level needed
- [ ] Tap a piece: now → next rarity pictures, bonus, cost, Forge/Refine button works
- [ ] Lord Profile gear tiles and gear dialog show the same art

## Alliance window (no SQL)
- [ ] Alliance screen has its own bottom bar: Alliance | Members | Manage
- [ ] Alliance tab: crest banner in your colour with the tag, (TAG)Name, 👑 Lord, power, members/30, realm, open/ask + rank chips
- [ ] Alliance Level bar (one level per alliance tech level, out of 40)
- [ ] Herald notice on parchment; R4/R5 tap it to edit
- [ ] Picture tiles: Alliance Chat, Technology, Alliance Help (badge = open requests), Rallies & War (badge = rallies)
- [ ] Icon tiles: Territory, Activity (count), Pacts, Rankings — each opens a page with a back arrow (phone back works too)
- [ ] Members tab: red leader banner with crown, then Officers / Rank 3 / 2 / 1 groups that open and close; tap a member for their profile
- [ ] Join requests show as a red bar for R4/R5 and open Permissions
- [ ] Manage tab: big crest banner over the castle, round buttons: View Alliance, Other Alliances, Alliance Messages, Alliance Log, Permissions, Settings (leader), Quit/Disband (asks first)

## Bottom bar without Lord (no SQL)
- [ ] Bottom bar shows Realm/Citadel tile, Alliance, War Room, Mail (no Lord)
- [ ] Tapping your avatar at the top still opens your Lord profile

## Smooth marches (no SQL)
- [ ] Send an attack: the rider glides to the tile every frame instead of hopping once a second
- [ ] The rider faces the way it's heading (mirrored when marching left), gallops with a small rock and a shadow
- [ ] Line behind the army is solid (road covered), ahead is dashed; scouts the same
- [ ] Enemy army dots move smoothly too

## Galloping knight (no SQL)
- [ ] Your marching armies show the armoured knight galloping (8 frames, smooth loop) along the road
- [ ] Marching left, the knight faces left; scouts still show the archer

## Academy tiers (SQL 50)
- [ ] Run SQL part 50 (p50a, p50b… in order). The Academy home shows six books: Development, Economy, Combat, Arcane, Traps, Mastery, with research speed and research power
- [ ] Each book has Tier I–IV tabs; tiers you can't open yet show the Academy level they need
- [ ] Nodes show Lv x/max, lines from what they need; locked ones are grey with a 🔒
- [ ] Tap a node: ✓/✗ list of Academy level, Tier II gate and each research it needs, effect now → next, power, cost and time
- [ ] Academy 1: Masonry Tools Lv1 takes about 1 min and costs 1.5K Food / 1.5K Timber; Lv3 costs about 3.2K each
- [ ] Field Triage says it needs Academy 2 and Masonry Tools Lv1
- [ ] Old researches (Crop Rotation, Masonry, Cartography…) are gone from the books; earlier levels still count
- [ ] Tier II nodes and Mastery say they need Banner Command I, Signal Runners and Academy 6 until you have them
- [ ] After Signal Runners: Quick Find shows 4 march rows and a 4th army can march; a 5th says all 4 slots are busy
- [ ] Army picker shows "March capacity x / cap"; All and Half stop at the cap; the server refuses bigger marches
- [ ] Ward Expansion adds 500 beds a level (Hospital and its drawer agree)
- [ ] Field Triage makes heals shorter; Hidden Cellars raises "Safe from raids" in the Storehouse
- [ ] Trap research raises the wall's trap room and shows "−x% from research" on trap prices
- [ ] Promoting troops to Tier II needs the Tier 2 drills (Combat book; Arcane for mages); Tier IV needs the building at 21 (22 for archers, siege, mages)
- [ ] Power goes up after each research (e.g. +180 for a Development level, +1,000 for Signal Runners)

## Embassy, trade, march slots from 1 (SQL 51)
- [ ] Run SQL part 51 (p51a, p51b… in order) after part 50
- [ ] With no Signal Runners you have 1 march slot (Quick Find shows 1 march row); each Signal Runners adds one, up to 5
- [ ] Tap an ally's castle on the map: army picker, Reinforce and Send Resources
- [ ] Reinforce: the army marches there and is stationed; their Alliance Hall → Embassy lists your troops
- [ ] Embassy shows room (2,000 per Alliance Hall level + Allied Garrisoning); a march bigger than the room left is refused
- [ ] When the ally's castle is raided, your stationed troops fight too and take losses (some go to your hospital)
- [ ] Recall from your Embassy brings them home; the host can Send home too; leaving the alliance sends everyone home
- [ ] Send Resources: sliders stop at what you have and today's limit (100,000 per Alliance Hall level); shows 20% tax and what arrives
- [ ] Guild Supply Lines lowers the tax; the alliance chat gets a "sent resources" line

## Troop and trap roster (SQL 52)
- [ ] Run SQL part 52 (p52a, p52b… in order) after part 51
- [ ] Pikemen are gone: any you had are now Infantry; the Barracks only trains Infantry
- [ ] Mages train from the Academy drawer (training + Open Research); Siege needs the Workshop at Lv 2
- [ ] Training Hall banner shows ATK / DEF / HP / Speed / Load and the tier's name (Militia, Heavy Infantry, Royal Guard…)
- [ ] 10 Militia cost 450 Food / 350 Wood; time is 4 s each, faster with Barracks levels and Drill research
- [ ] Promote dialog shows old → new stats and the new unit cost; T2 needs Barracks 6 (Range/Workshop 7) plus the drills
- [ ] Tiers stop at IV
- [ ] Map sheet shows March ETA with the army's speed and load: siege armies are slower, cavalry faster
- [ ] Raids carry home up to the army's total load
- [ ] Wall drawer lists 8 traps with ATK/HP/power and the Wall + Workshop level they need; room = 150/Wall level + 100/Workshop level
- [ ] Building traps starts a queue with a timer; Finish ⏳ uses hourglasses; when it's done the traps appear on the wall
- [ ] Old Spikes/Oil/Crossbows show as Spike Stakes/Pitch Pots/Caltrop Fields; old battle reports still list their traps
- [ ] Power changed for everyone (new troop and trap power formulas)

## Counters, lanes, trap volleys and repairs (SQL 53)
- [ ] Run SQL part 53 (p53a, p53b… in order) after part 52
- [ ] Troop descriptions show their lane and who they beat (e.g. Cavalry: strong vs Ranged & Mages, weak to Infantry)
- [ ] Raid a castle with cavalry: rounds 1–3 show "🐎 Attacking cavalry charged the flank"; from round 4 no more charges
- [ ] Mages in a battle show "🔮 … mages' spells hit for …" lines each round
- [ ] Defender's traps fire only in rounds 1–5 ("🪤 N traps fired"), and aren't used up by firing
- [ ] Siege shows "🧱 Wall -X … siege smashed N traps"; traps are lost only to siege
- [ ] Report's Wall & Traps panel shows Trap casualties, Auto-repaired (Rampart %), Broken to repair, Repair cost and Repair time
- [ ] Defender's Wall drawer shows the broken traps and a Repair all button (cost about 55% of building, half the time); it uses the trap queue
- [ ] Citadel Rampart Mastery puts 5% a level of lost traps straight back; Rapid Trap Reset makes repairs cheaper and faster; Pit & Palisade / Bastion Trap Cap speed up building

## Master progression & engine formulas (SQL 54)
- [ ] Run SQL part 54 (p54a…) after part 53
- [ ] Army picker cap: Keep 1 = 5,000, Keep 5 = 10,500 (+ Banner Command), Keep 25 maxed = 135,000
- [ ] Rally: Keep 1 = 25,000 … Keep 25 with all War Standards = 650,000
- [ ] Academy home shows research speed with the passive (5% max, +1%/lv from 21); building times drop by up to 5% from the Academy too
- [ ] Battles: no lightly wounded walking back; castle defenders send 85% of losses to hospital, attackers 60%, Campaign/bastions 100%; Battlefield Triage saves more of the dead while beds remain
- [ ] March ETA scales with distance (about 1 s per 1.2 tiles at speed 120, faster with march speed research)
- [ ] Gathering: the march takes extra time at the site (amount / 5 per second, faster with gathering research) and brings home at most the army's load

## Lord level, talents, equipment, presets (SQL 55)
- [ ] Run SQL part 55 (p55a…) after part 54. Your lord keeps their level (old XP is moved onto the new curve)
- [ ] XP bar: Lv 2 at 500 XP, Lv 10 at 22,500, Lv 50 at 6,250,000; finishing a research/building gives XP (1 per 10 s of its base time)
- [ ] Winning PvP fights gives XP for enemy troops taken down; hitting a bastion gives monster XP and Common materials when won
- [ ] Daily quests give 500 XP (Lv 1–10) up to 12,000 (Lv 41+)
- [ ] Talents: War (ATK, DEF, HP, march capacity) and Economy (construction, research, training, production) with ranks up to 25–32; points: 27 at Lv 10, 215 at Lv 50
- [ ] Forge drawer → Open the Armory: tabs Worn / Pieces / Forge / Materials / Presets
- [ ] Forge a Common piece (6 Common materials + 5,000 Gold, less with Forge levels): it rolls 2 primary + 1 secondary stat and goes on if the slot is empty
- [ ] Rare needs Lord Lv 10, Epic 20, Legendary 32, Sovereign 42 (forge and wear)
- [ ] Pieces: Wear / Dismantle (2 materials back); Materials: Fuse 4→1
- [ ] Presets: save War and Economy, then Use swaps gear and talents together
- [ ] Presets tab shows the stat sheet (per-class ATK/DEF/HP, speeds, march capacity, gathering, lethality)
- [ ] Profile shows the six new slots with their grades; tap one → Open the Armory
- [ ] Power: gear pieces count 1,200 → 85,000 each; Lord level counts 1,000 per level

## Citadel building spectrum (SQL 56)
- [ ] Run SQL part 56 (p56a…) after part 55. Existing castles get an Embassy at their Alliance Hall level and a Mage Spire at their Academy level
- [ ] Upgrade costs/timers: Castle 4 → 5 costs 18K Food & Wood, 12 min; Castle 24 → 25 costs 16M / 16M / 7.5M / 1.8M, 72 h (less with construction speed)
- [ ] No building can go above the Castle's level; the drawer says "Upgrade your Castle first"
- [ ] Castle needs the City Wall one level below; Castle 5 also Barracks 4, 10 Academy & Stables 9, 15 Academy, Range & Embassy 14, 20 Academy, Spire & Hospital 19, 25 Academy, Hall of War & Workshop 24
- [ ] Quarry produces from Castle 5, Gold Mine from Castle 12 (and can't be upgraded before)
- [ ] With 5 minutes or less left the build button says Free and finishes without an hourglass (VIP adds its minutes)
- [ ] In an alliance: Ask Alliance for Help on a running build; an ally opens the Embassy → Help all; your timer drops by 1% (at least 1 minute) per help, up to 10–30 helps by Embassy level
- [ ] Mages train at the new Mage Spire (violet, by the Siege Workshop); the Embassy (teal) stands right of the Castle
- [ ] Training halls: +1% speed per level, batch 50 → 2,000 per hall, Drill Grounds add a quarter of their own row
- [ ] Hall of War: rally 25,000 → 400,000; Embassy: reinforcements 10,000 → 200,000
- [ ] Wall: HP 2,000 → 500,000, traps 500 → 45,000; Hospital: 1,500 → 45,000 beds
- [ ] Storehouse: each resource has its own safe amount (food & wood 50K → 2.5M, stone 40%, gold 10%)
- [ ] Farm/Sawmill 600 → 65,000 an hour, Quarry 0.45x, Gold Mine 0.12x; production stops after 10 hours unbanked
- [ ] Lv 25 Sawmill / Quarry / Gold Mine add +1.5% Ranged & Siege DEF / Infantry & trap HP / Cavalry & Mage ATK (stat sheet)
- [ ] Forging gold: -1% per Forge level (-25% at 25)
- [ ] Academy: +1% research speed per level (25% at 25)
- [ ] Power counts each building's level row (Castle 25 = 225,000)

## Monsters, rally bosses, resource tiles & speed-ups (SQL 57)
- [ ] Run SQL part 57 (p57a…) after part 56. The map fills with monsters, bosses and tiles (it tops up every minute)
- [ ] Marches take about 6x longer (distance is counted in the 600-tile grid)
- [ ] Monster circles show icon + level; grey = locked. Tap one: power, weakness, XP, crate, speed-ups, materials, stamina
- [ ] Hunt a Lv 1 monster (10 stamina): win gives XP, Food & Wood, a 5m speed-up, Common materials; Lv 2 unlocks. Lv 3 is refused until Lv 2 is beaten
- [ ] Every fallen hunter goes to the hospital
- [ ] Stamina: 100 max, +1 every 5 minutes; Monster Tracking 5 makes hunts cost 8
- [ ] Rally boss (☠ name on the map): Rally 5 min / 10 min; leader pays 20 stamina, joiners 10. With only 1 member the rally is called off and stamina comes back
- [ ] Beating a boss pays every participant and drops an Alliance Chest to every member: Embassy → Open alliance chests
- [ ] Gather a resource tile: time at the tile = amount / rate; emptying it gives +10% and maybe a material and the tile disappears; a half-gathered tile vanishes 30 min after you leave
- [ ] HUD shows speed-ups as total time (old hourglasses count as 60m). Speed Up spends 60m, then 15m, then 5m pieces and cuts the timer; it no longer finishes instantly or costs gold
- [ ] Builds still finish free inside the last 5 minutes

## Heroes (SQL 58)
- [ ] Run SQL part 58 (p58a…) after part 57. Everyone gets 10 Bramble and 10 Mara shards, 500 medals and 20 XP tomes
- [ ] Profile → Heroes (or Castle drawer → Heroes): 15 heroes, rarity colours, shards / stars / level
- [ ] Summon Mara (10 shards) → 1★, Skill 1 at Lv 1; ascend costs 15 / 39 / 93 / 193 more shards (Epic)
- [ ] XP tomes (+1 / +10 / Max) raise the level, never past your Lord level
- [ ] Skill upgrades cost medals (Epic Lv 2 = 38) and stop at the star cap (3 / 5 / 7 / 9 / 10)
- [ ] Lead marches: up to 1 hero (2 at Castle 10, 3 at Castle 20); the stat sheet's ATK/DEF/HP and march capacity rise
- [ ] Battle reports show "⚡ heroes' skills fire" every 4th round when a leading hero has Skill 1
- [ ] Monster wins give XP tomes, medals and sometimes a shard; leading heroes gain XP from hunts and PvP
- [ ] Power: Lord level counts 2,000 per level; summoned heroes add their power

## Scouting, early warning & city siege (SQL 59)
- [ ] Run SQL part 59 (p59a…) after part 58
- [ ] Scout an enemy castle: costs 1,000 Gold per target Castle level; scouts ride for a while, the report lands in the Watchtower
- [ ] Right after scouting or attacking a castle, a Peace Shield is refused (War Frenzy 15 min); any shield you had is gone
- [ ] A much taller enemy Watchtower catches your scouts: "Scouts Lost" report, their alliance chat is told
- [ ] Report sections open by intel tier: plunderable resources (1), rough army & traps (4), wall/trap types/heroes (8), troops by class (12), exact tiers & reinforcements (16), wounded & buffs (20), full ledger (24)
- [ ] The target sees a red "⚠ incoming" strip under the HUD; tap it: arrival time always, lord name at Watchtower 4, kind at 8, size at 12, heroes at 16, troops at 20, gear & stats at 24
- [ ] Win a castle attack: loot is up to 30% of what is above their Storehouse (limited by load), you receive 85%
- [ ] The beaten city burns 30 min (Wall drawer shows -100 HP/min); at 0 wall HP the castle jumps to the Outer Borderlands with half its wall
- [ ] Out of combat: Wall drawer → Repair 2,500 wall HP (free, every 30 min)
- [ ] A defender whose hospital overflows gets half of the overflow in the Royal Sanctuary (Hospital drawer); after 3 daily quests, Revive brings back a quarter of the pool for 30 Food + 30 Wood each

## Sovereign Throne War (SQL 60)
- [ ] Run SQL part 60 (p60a…) after part 59
- [ ] The map centre shows the Sovereign Citadel (gold roof) and 4 Turrets (fire, frost, storm, obsidian); the Ancient Shrine is a normal tech-XP landmark again
- [ ] Royal Court (map 👑): before a war it shows when the next one opens (a Saturday, 18:00 UTC)
- [ ] Attacking the Citadel or a Turret outside a war is refused with the opening time
- [ ] During a war: take the Citadel (solo march or the new "Launch a rally on the Citadel" button); the Court shows each alliance's held time against 3:00:00
- [ ] A rival holding a Turret knocks 3% off the Citadel garrison each minute (wounded go to hospital)
- [ ] Reinforcing past 1,000,000 Citadel troops is refused
- [ ] A Peace Shield is refused when your castle sits on the Black Soil; marches into the centre take a bit longer
- [ ] After 3 hours held, the alliance leader becomes High Sovereign for 14 days: grants titles (Queen/Marshal to own alliance, Jester/Traitor to rivals; 1 h before a title can move)
- [ ] The Sovereign issues one Server Decree a week (24 h, whole server); the Court shows it with time left

## Gems, VIP 1–12 & Gem Shop (SQL 61)
- [ ] Run SQL part 61 (p61a…) after part 60
- [ ] The top bar shows 💎 Gems (1,000 to start); tap it for the Gem Shop
- [ ] VIP screen: levels 1–12, "always on", each page shows the unlock; below 200 points you are VIP 0
- [ ] Peace Shields cost Gems (500 / 1,200 / 3,000) and are refused during War Frenzy and on the Black Soil
- [ ] Buy a 2nd Builder Hammer: start a second building while the first is still building; both pills show in the city
- [ ] At VIP 6 the second queue is free and the hammer is refused; at VIP 8 there's one more march slot
- [ ] VIP 7+: the VIP screen shows 🎁 Chest once a day (Rare material; + Legendary shard at VIP 10; + Ember Chest at VIP 12)
- [ ] War Horn / Iron Ward add +10% ATK / DEF (Profile stats) and can't be bought again while running
- [ ] Random teleport moves the castle to zones 1–2; precise teleport to the square you type; both refused with marches out
- [ ] Talent reset costs 1,000 Gems; the daily quest chest gives 300 Gems
- [ ] A brand-new account starts with a 72 h shield; it drops when the Castle reaches 9

## Power spec lock (SQL 62)
- [ ] Run SQL part 62 after part 61; everyone's power is recounted
- [ ] Castle 10 shows 11,000 building power in its drawer; a Lv 25 Barracks 94,500
- [ ] A T4 trap adds 16 power (T1 2, T2 4, T3 8)
- [ ] Profile power roughly matches the Castle 25 audit as you level up

## Launch heroes & Tavern (SQL 63)
- [ ] Run SQL part 63 after part 62; your old heroes (stars, levels, shards) now show as the new 15
- [ ] Each hero card shows its rarity, title and where it comes from; the passive line lists its own bonuses
- [ ] Heroes → 🍺 Tavern: Silver ×1 is free 5 times a day (5 min apart), then 1 key or 100 Gems
- [ ] Gold ×1 is free once a day; ×10 costs 2,700 Gems; every 30th Gold pull gives 10 Legendary shards (⭐ in the results)
- [ ] Sovereign Ember stays locked until realm day 21 and Castle 20
- [ ] The daily quest chest gives 2 Silver keys and 1 Gold key

## Upkeep & bag crates (SQL 64)
- [ ] Run SQL part 64 after part 63; everyone gets a starter bag (5 × 10K Food and Wood, 5 × 5K Stone, 5 × 2K Gold)
- [ ] Top bar 🎒 opens the bag: shows how much Food the army eats an hour; Open 1 / All adds the crate to loose resources
- [ ] With a big army, loose Food drops each hour and stops at 0; troops never vanish
- [ ] A building you can't afford but the bag covers shows "🎒 Open crates (…) & upgrade": it opens only what's missing and starts the build
- [ ] Silver Tavern crates land in the bag, not as loose resources

## Stat ceilings (SQL 65)
- [ ] Run SQL part 65 after part 64
- [ ] Nothing changes for normal accounts (the ceilings sit at maxed Castle 25 levels)
- [ ] A big VIP + research account shows at most 6 march slots
- [ ] Losing troops attacking a held landmark puts about 60% of them in hospital

## Alliance Tech & Honor Coins (SQL 66)
- [ ] Run SQL part 66 after part 65
- [ ] Alliance → Tech tab → Open Alliance Tech: 9 techs in Growth / Territory / War
- [ ] Donate (5K Food, 5K Wood, 1K Stone) adds 100 XP and 600 Honor Coins; 💎 20 adds 300 XP and 1,800 coins; 20 donations max, +1 every 30 min
- [ ] A full tech shows Research for officers and the leader only; after research the bonus shows (e.g. Shared Blueprints +1% build)
- [ ] Helping an ally gives 30 coins; joining a rally gives 500
- [ ] 🏅 Shop sells shields, teleports, cloak, horn / ward, recalls, speed-ups, hammer and talent reset for Honor Coins
- [ ] An alliance takes up to 50 members (Grand Charter raises it)

## Alliance territory (SQL 67)
- [ ] Run SQL part 67 after part 66
- [ ] As an officer or leader, long-press the realm map: Plant a banner (25,000 Stone); a gold square shows your alliance's land (rivals' in red)
- [ ] Banners can't go on another alliance's land or the Black Soil; 10 per alliance (Banner Expansion adds more)
- [ ] Long-press inside your land: build the Alliance Mine (pick a resource); it shows on the map as "Alliance … Mine"
- [ ] Gather at the mine: one march each, it never runs out; gathering on your own land is 20% faster
- [ ] Castle inside your land: production goes up 15% (Farm drawer rates)

## Daily Activity (SQL 68)
- [ ] Run SQL part 68 after part 67
- [ ] Quests button opens DAILY ACTIVITY: the login calendar, a 0–100 point bar, 5 chests and 12 tasks
- [ ] Opening the app gives Log in (+10); tapping 5 resource bubbles gives Collect (+10); starting a build gives +10
- [ ] Train 200 troops or build 100 traps (+15); gather 100K on the map (+15); beat 3 monsters (+15); join a rally boss (+15)
- [ ] Donate 5 times (+10), help 10 times (+10), fuse a forge material (+10)
- [ ] Open the 20-point chest: Gems, VIP points, speed-ups, a material, and Food / Wood crates in the 🎒 bag (bigger at higher Castle levels)
- [ ] The Quests red dot counts chests ready to open

## Chapters & Rise of the Citadel (SQL 69)
- [ ] Run SQL part 69 after part 68
- [ ] Quests screen shows the current chapter with its 4 tasks and reward; "Complete chapter" works only when all are ticked
- [ ] Chapter 3 gives 10 Vaelen shards + 300 Gems; chapter 6 puts an 8h shield and a Territory Teleport in your items (Gem Shop shows "You own 1: tap to use one free")
- [ ] New accounts (first 10 days) see "Rise of the Citadel": days open one per day; each done task claims +3 points; milestones at 25 / 50 / 75 / 100
- [ ] The 75-point castle skin adds +2% HP to every troop

## Weekly Duel (SQL 70)
- [ ] Run SQL part 70 after part 69
- [ ] Events button opens the Kingdom Duel: today's theme, how to score, your points per day and 3 chests
- [ ] Today's actions score (e.g. Tuesday: research speed-ups, research power, fusing materials); other days' actions don't
- [ ] In an alliance: your rival alliance (paired by power) and each day's alliance totals; days won tally
- [ ] Chest 1 / 2 / 3 open at the day's point goals; crates go to the bag

## Arena & Expedition (SQL 71)
- [ ] Run SQL part 71 after part 70
- [ ] Heroes → 🏟 Arena: rating, tier, tickets, 3 rivals; Fight uses a ticket and moves your rating (Daily Activity "3 arena matches" counts)
- [ ] Change team: tap up to 5 heroes (first 2 front row) and save
- [ ] After 5 fights: buy a ticket for 50 Gems (5 a day); Daily coins once a day; Weekly prize once a week; Arena Shop at 500 coins
- [ ] Heroes → 🗺 Expedition: pick troops, fight the next stage (no losses); every 5th stage pays its first-clear prize
- [ ] After clearing stage 1 the idle chest fills (up to 24 h); Claim gives hero XP, medals and Gold (Daily Activity "Forge / Expedition" counts)

## Combat gaps (SQL 72)
- [ ] Run SQL part 72 after part 71
- [ ] Long-press a rival alliance's land as any member: 🔥 Burn this banner opens Dispatch; send at least ~50,000 power
- [ ] On arrival the banner is gone, the battle report says "[TAG] banner", both alliance chats get a message; on Duel Day 6 it scores 15,000
- [ ] Lead with Vaelen and hit a monster: more damage than without; a hero with march speed shortens travel time
- [ ] Master of Arms title holder: a heal takes 10% less time
- [ ] VIP 11: the march-size slider allows 10% more troops

## Economy gaps (SQL 73)
- [ ] Run SQL part 73 after part 72
- [ ] Gem Shop → Typed speed-ups: buy a 60m Research speed-up (150 Gems); Speed Up on research spends it before universal ones
- [ ] Armory → Materials: Fuse 4→1 starts a timer (one at a time); Speed Up or Collect when done adds the material
- [ ] Gem Shop → Ration Seal: the status strip shows 🍞 -10% upkeep for 24 h
- [ ] With crates in the bag but not enough loose resources: Research shows "🎒 Open crates & research"; the Training Hall's Train buttons work and open just what's missing
- [ ] Build in the 2nd queue, Ask Alliance for Help on it; an ally helps and the 2nd queue's timer drops
- [ ] Research under way: the green Help button on the research screen asks the alliance

## VIP perks (SQL 74)
- [ ] Run SQL part 74 after part 73
- [ ] VIP 2+: tap your gatherer on a resource tile → ⚡ Return now; it comes home with that % of its load; a second try the same day is refused
- [ ] VIP 3+: Dispatch on a monster shows Multi-hit −/+; with 3 hits and monsters of that level nearby the march fights up to 3 in a row (3 reports, stamina each)
- [ ] VIP 5+: Hospital → ⚡ Quick-heal all I can afford heals and spends speed-ups at once
- [ ] VIP 9+: Armory → Presets shows a third ⭐ Custom preset; below VIP 9 it's locked

## Building plots (SQL 75)
- [ ] Run SQL part 75 after part 74
- [ ] Castle 10+: open the Farm → "More Farm plots": Build Farm 2 (same cost as a Farm Lv 1); the queue pill says "Farm 2"
- [ ] Plot 3 says "Opens at Castle Lv 15" until then
- [ ] A 2nd Field Hospital raises the hospital's beds; a 2nd Drill Grounds raises the Training Hall's batch; a 2nd Farm raises Food per hour
- [ ] Power goes up when an extra plot finishes

## Small gaps (SQL 76)
- [ ] Run SQL part 76 after part 75
- [ ] Precise Teleport into a square near the centre with a low Castle: "Zone 3 needs Castle level 16"
- [ ] While your city burns, Gem Shop → Protection → Extinguisher (100 Gems) puts it out; otherwise it says "Your city isn't burning"
- [ ] Gem Shop → Other → 100 / 1,000 VIP Points raise your VIP points

## Throne War rewards (SQL 77)
- [ ] Run SQL part 77 after part 76
- [ ] During a Throne War, attack the Citadel or a Turret: Royal Court → 🏆 War ranking shows your alliance's points and you among the top lords
- [ ] Holding the Citadel adds 100 points a minute to the holder
- [ ] When the war closes: alliance chat says the place; members' Gems / speed-ups / materials go up; the board says "Last war's ranking"

## Heroes per march (SQL 78)
- [ ] Run SQL part 78 after part 77
- [ ] Dispatch (attack): a 🦸 row shows your summoned heroes with your leading ones ticked; pick others up to your hero slots
- [ ] Send a second march: heroes already out show "(out)" and can't be picked
- [ ] The battle report for each march reflects only its own heroes; when they're all out, the castle defends without them

## Reward crates (SQL 79)
- [ ] Run SQL part 79 after part 78
- [ ] Beat a monster: its Food / Wood go into the bag as crates (Bag screen), not your loose stock
- [ ] Open alliance chests, clear a campaign stage, claim the expedition idle chest: the resources arrive as crates
- [ ] Gathering a tile still brings loose resources

## Polish (SQL 80)
- [ ] Run SQL part 80 after part 79
- [ ] A new battle report shows grid coordinates (0–599) like the map's tiles
- [ ] A monster report's loot section says "Crates Won (in your bag)"
- [ ] Scout a castle at intel Lv 24+: the report lists building levels and research (levels, power, top 6)

## Counters & Siege (SQL 81)
- [ ] Run SQL part 81 after part 80
- [ ] Troop info shows the new strong / weak lines (e.g. Siege: strong vs Ranged & Mages, weak to Infantry & Pikemen)
- [ ] A Siege army now beats an equal-power Ranged or Mage army in the field
- [ ] Mages lose to Cavalry and Siege; Cavalry loses to Infantry and Pikemen
- [ ] Expedition stages now also field Pikemen

## Max-level balance (SQL 82)
- [ ] Run SQL part 82 after part 81
- [ ] Research: Shield Wall / Flank Discipline / Padded Gambesons say "defence & health"; Arcane Mastery IV says all-troop attack, defence & health
- [ ] Pikemen show the same hero bonuses as Infantry
- [ ] Torvin: +24% Siege ATK / DEF / HP; Delver adds Siege ATK / HP

## Faster battles (SQL 83)
- [ ] Run SQL part 83 after part 82
- [ ] Battle reports show fewer rounds (most fights end well before round 20)
- [ ] Counters unchanged: e.g. Cavalry still beats Ranged at equal power

## Lean downloads (SQL 84)
- [ ] Run SQL part 84 after part 83
- [ ] Map: monsters and tiles still appear; a monster you kill disappears within ~20 s; a newly taken tile updates
- [ ] Marches: a march you send shows up, moves and disappears when it lands, as before
- [ ] Reports: a new battle report appears within ~10 s; old ones stay in the list
- [ ] Alliance chat: new lines appear within ~5 s
- [ ] Supabase → Reports → Egress drops sharply compared with before

## City map (part 85, app only)
- [ ] The city opens on the Castle; pinch out to see the whole map with the six district banners
- [ ] Every building stands on its own paved pad; the Watchtower pad by the east wall opens the Watchtower
- [ ] All 4 Farms / Sawmills / Quarries / Gold Mines / Field Hospitals / Drill Grounds are in their district (plot 1 included)
- [ ] Below Castle 10 every extra plot shows a lock and "Castle 10 / 15 / 20"; tapping one says when it opens
- [ ] At Castle 10+ plot 2 of each kind shows a glowing hammer "Build Farm 2"; tapping starts construction (or opens the panel if you can't afford it)
- [ ] A plot under construction shows scaffolding and a countdown; Speed Up from its bubbles works
- [ ] Torches flicker, lava glows, volcanoes smoke, the river sparkles

## City map edges (part 86, app only)
- [ ] You can scroll the city a little past every edge, so the bottom row (Farm 4, Drill Grounds 4, Field Hospital 4) comes up above the chat bar and buttons
- [ ] Tapping a building near any edge slides it into view so its Info / Upgrade / Speed Up bubbles can be tapped
- [ ] The map's edges fade softly into the dark background

## Painted troops, heroes and monsters (part 88, app only)
- [ ] City: the Castle shows its new painted levels; the Watchtower grows through 4 levels
- [ ] Training Hall: each troop shows its squad; tapping tiers I–IV on the strip swaps the picture (locked tiers grey)
- [ ] Heroes: every hero card shows a portrait (grey until summoned); opening a hero shows it large
- [ ] Realm: tapping a Beast Pack / Bandit / Harpy / Iron Golem or a rally boss shows its picture above the name

## Painted monster markers (part 89, app only)
- [ ] Realm map: monsters show as their painted picture (wolves, bandit camp, harpies, golem, outpost) with "Lv N" under them; ones above your hunting level are faded
- [ ] Rally bosses show their own picture (Dreadfang … Sovereign Behemoth) with the ☠ name
- [ ] Tapping a Fortified Outpost or the Sovereign Behemoth shows its picture in the panel

## Realm art, traps and resource icons (part 90, app only)
- [ ] Realm map: castles, strongholds, bastions, obsidian spires, camps, landmarks and resource tiles show the new inked art at the same size as before
- [ ] The Red Dragon shows as a painted dragon instead of the drawn icon
- [ ] Wall panel: each trap type shows its picture (faded while locked)
- [ ] Top bar, Training Hall and upgrade costs show painted wheat / logs / stone / coins

## Painted item icons (part 91, app only)
- [ ] Gem Shop: shields, cloak, horn, ward, teleports, recall, every speed-up, extinguisher, VIP points, ration seal, builder hammer and talent tome show painted icons
- [ ] VIP Store: hourglasses, shield, VIP points and field surgeon show painted icons (others keep their emoji)
- [ ] VIP Store: Granary / Timber / Stone crates, Field Surgeon, Levy of Footmen and Elite Riders show painted icons; Gem Shop: Rally Recall too
- [ ] Academy: the six research branch badges show painted icons
- [ ] Royal Court: every title and the three decrees show painted icons
- [ ] Daily Quests: each quest shows a painted icon; Events: the event title shows its painted icon

## Painted VIP perk icons (part 92, app only)
- [ ] VIP screen: all 16 perk cards show painted icons (faded when that perk is 0 at the level shown)
- [ ] Alliance Tech: every node shows a painted icon; Tavern: Silver Key / Gold Key / Sovereign Ember headers show painted keys
- [ ] Daily Activity: each task shows a painted icon
- [ ] Bottom bar: Alliance, War Room and Mail are painted icons

## Title screen and event banners (part 93, app only)
- [ ] Login screen, profile, Training Hall and Alliance Chat tile show the new obsidian throne hall
- [ ] Events: the weekly event page opens with its painted banner (Call to Arms / Master Builders / Blood and Glory / Harvest Festival)
- [ ] Alliance: the overview, rankings and crest picker show painted crests (dragon, lion, flame, tree, eagle) instead of coloured dots

## Old-style art redrawn (part 94, app only)
- [ ] Profile / lord picker: all 8 lords show the new inked art (Iron Lord and Lady Sovereign fade out at the waist)
- [ ] Armory: weapons show the new swords for every rarity
- [ ] Battle, gathering and scout reports, the forge and the Alliance Help tile show the new inked banners
- [ ] Alliance Hall / scout banner (citadel on the cliff), War Room (burning siege plain) and Alliance screen (war-council chamber) show the new backdrops
- [ ] Armory shows the new dark forge hall; the city/realm button in the bottom-left shows the new framed tiles

## Gear redrawn (part 95, app only)
- [ ] Armory: helmets, chest armor, boots, rings and talismans show the new inked art for every rarity (Common → Sovereign)

## Bigger realm (SQL 96)
- [ ] Run SQL part 96 after part 84 (it only rescales once; running it again changes nothing)
- [ ] Realm map: things are spread out with room between them; pinch out far enough to see the whole realm
- [ ] Your castle, alliance strongholds, monsters, tiles, sites and landmarks kept their place relative to the painting
- [ ] Coordinates go up to 300 (X:Y readout, Go To, Precise Teleport takes 3 digits)
- [ ] A march to a nearby monster still takes a reasonable time (same share of the map: 1.5x as long as before)
- [ ] The Sovereign Citadel and its four turrets sit in the middle; the Black Soil keeps castles off the centre
- [ ] New players and teleports land on open ground (not water, lava or mountains)

## Realm 1's new map (SQL 97)
- [ ] Run SQL part 97 after part 96
- [ ] Realm 1 shows the new painted map: sharp when zoomed in, no visible seams between the 9 pieces
- [ ] No castle, monster, tile or landmark sits in the sea, a river, a lake, lava or on a mountain
- [ ] Precise Teleport / founding a stronghold onto water or mountains is refused; open grass works
- [ ] Realms 2 and 3 still show their old maps (visit through the Waygate)

## Realm overview (part 98, app only)
- [ ] Realm map: the 🗺 World button opens the whole realm full screen (your realm's painting)
- [ ] It shows you (gold), alliance members (blue), every alliance's territory in its own colour, strongholds, rally bosses (☠), the dragon and landmarks with their holder; no monsters or resource tiles
- [ ] Toggles: Alliance Territory, Show Resource Zones (the four zone rings with tile levels), Alliance Mark
- [ ] The white box shows what the main map was looking at; pinch to zoom, drag to pan
- [ ] Tap an empty spot: the main map jumps straight there. Tap a castle, boss or landmark: its details with Go

## Heroes and Bag on the bottom bar (part 99, app only)
- [ ] The bottom bar reads: Citadel/Realm tile, Heroes, Bag, Alliance, War Room, Mail
- [ ] Heroes opens the hero roster
- [ ] Bag opens Items: My Items grid (rarity colours, counts) with All / Resources / Speed up / War / Others tabs
- [ ] Tap a crate: Open 1 / Open all; tap a shield or horn: Use; tap a speed-up: says to use it from a timer
- [ ] Store opens the Gem Shop on top; closing it comes back to Items

## Isometric realm map (part 100: app + SQL 100)
- [ ] Run SQL part 100 after part 97; the notice says how many spawns moved or were cleared
- [ ] The realm map is a tilted diamond grid: pinch to zoom stays under your fingers; you can't pan off the realm's edge
- [ ] Close up: castles, strongholds, monsters, resource tiles, bosses and landmarks are shaded blocks; mountains and forests stand up; boss and stronghold bars show; your marches show a timer
- [ ] Middle zoom: Lv pills on monsters and name plates on castles; resource labels hide
- [ ] Far out: monsters and tiles disappear; castles, strongholds, bosses and landmarks become pins; alliance land is filled stronger
- [ ] Alliance land: coloured fill with an outline only around its edge (no lines inside)
- [ ] Tap any part of a castle (2x2) or a boss (3x3) and it's selected; far out, tap a pin
- [ ] Nothing overlaps: no monster or tile on a castle or right next to its walls, no two monsters on one square
- [ ] Teleport onto an idle monster: allowed, and the monster is gone; onto a tile someone is gathering: refused
- [ ] Return, World overview, Targets and Go-to still move the map to the right place
- [ ] Debug build: the toolbar on the right (0.25x / 0.6x / 1.2x, Demo realm, March)


## Rankings in your profile (part 102, app only)
- [ ] Tap your avatar: the profile's bottom row has 🏆 Rankings (where Heroes was; Heroes is on the bottom bar)
- [ ] Rankings opens full screen with Top Lords / Top Alliances; tap a lord to open their profile; ✕ closes
- [ ] The War tab opens on Battle Logs and no longer has a Rankings button
- [ ] Top bar: no speed-up chip; with a shield up, the shield chip counts down live in hours (e.g. 30:15:22) on one line; with none it shows "+" (tap to add one)

## The great Citadel and the Black Soil (part 103: app + SQL 103)
- [ ] Run SQL part 103 after part 100; the notice says how many castles moved and spawns were cleared
- [ ] The Citadel at the realm's heart is huge (9x9 squares), far bigger than castles; tap anywhere on it to select it
- [ ] Round it, the Black Soil: a dark dead marsh (squares 137-165) with only the odd rock or log, the four turrets inside it on four sides
- [ ] No monsters or resource tiles on the marsh; can't teleport a castle onto it or onto the Citadel; no shields on it
- [ ] Far out, the Citadel shows as a big crown pin; an alliance holding it gets a large territory round it


## No more War tab (part 105, app only)
- [ ] The bottom bar has no War tab (Realm/Citadel, Heroes, Bag, Alliance, Mail); on a tablet the side rail has none either
- [ ] Mail → War has "My battles" and "Alliance"; only your own battles count toward the Mail badge
- [ ] Profile → ⚙ Settings has Sign out; rename is the ✎ on your profile; the shield is the top bar's shield chip

## Battle reports like other 4X games (part 106, app only)
- [ ] A battle report shows: title, position, time, actions; resources; Attacker VS Defender with WIN; both teams (Kills, Losses, Wounded, Survivors, Trap Losses for castles); Troop Attributes (all bonuses, both sides, one list); Castle Defences for castle fights
- [ ] "Battle Details" opens each army troop by troop, why you won or lost, and the round-by-round fight

## Troops stored per tier (part 107: app + SQL 107)
- [ ] Run SQL part 107 after 103; training, healing, marching, losses and Academy promotions all work exactly as before
- [ ] Training Hall shows your troop counts as before (a per-tier line appears once you own more than one tier, from part 109)

## Meat shields: the row-queue battle engine (part 108: app + SQL 108)
- [ ] Run SQL part 108 after 107; attacks, rallies, defences, the Citadel, camps and arena fights all still resolve
- [ ] A battle report's Battle Details shows "Troops by Tier" (each side's stacks front to back, 🛡 on layers that soaked overkill)
- [ ] Round by round shows mage cleave / armour pierce, siege shelling the back rows, front layers soaking damage, and when an infantry line falls
- [ ] A fight still standing after 20 rounds goes to the defender

## Train, upgrade and send by tier (part 109: app + SQL 109)
- [ ] Run SQL part 109 after 108; marches, rallies, camps, healing and training all still work
- [ ] Academy "Unlock" a tier: the troops you own keep their tier; the Training Hall can train any unlocked tier (step the arrows to a lower tier, the cost and time drop)
- [ ] In the Hall on a lower tier you own: "⇧ Upgrade your T1 troops" lifts some of them for the cost difference
- [ ] Dispatch with two tiers of a type: one slider per tier; "Highest first" fills with your best, "With meat shields" puts ~15% of low tiers in front
- [ ] After a battle the T1 layer takes most of the losses; survivors come home at their own tier (Training Hall per-tier line)
- [ ] Defending at home: you lose the tiers that actually fell, not your best first
- [ ] Hospital rows show wounded per tier ("highest tiers heal first"); healed troops return at their tier
- [ ] Rally joiners and Citadel garrison members each get back their own tiers

## The 4-tab tactical battle report (part 110: app + SQL 110)
- [ ] Run SQL part 110 after 109; battles still resolve
- [ ] Debug build: Mail → War → "🧪 Sample battle report (debug)" → Battle Details opens the dark 4-tab report
- [ ] Header: VICTORY / DEFEAT, "Fought 5 / 20 Rounds", Castle Siege, both sides' power lost and green / amber / red casualty bars
- [ ] Tactics: row timelines for Traps / Infantry / Cavalry, "Infantry held" vs "Frontline collapsed in round 2" pills, damage nullified, the amber "Micro-layer trampled!" warning, flank / mage / siege numbers, 1-2 insights
- [ ] Layers: Row 0 traps to Row 5 siege, T1 → T4, tags "Trampled", "Collapsed R2 (Ate … Overkill)", "Untouched"; Side-by-Side / Attacker / Defender toggle
- [ ] Replay: step, slide, Play 1x / 2x; bars drain, rows turn to 💀, arcs for flank (crimson), cleave (violet), siege (amber), gold shield ring; 3-6 feed lines
- [ ] Buffs: ATK / DEF / HP per class, march size, trap ATK for both sides
- [ ] "Classic details" still opens the old page; battles from before part 110 open the old page directly

## No rainbow micro-layers (part 111: app + SQL 111)
- [ ] Run SQL part 111 after 110; battles still resolve
- [ ] Dispatch: pick 1 T1 + 1 T2 infantry with your T4s: an amber note says they're under the layer size and fight from the back
- [ ] "With meat shields" always makes a layer of at least the layer size (250, or 1% of the march)
- [ ] A report where a big stack was ground down to a few troops before it fell tags it "Trampled"

## Shield tier matters (part 112: app + SQL 112)
- [ ] Run SQL part 112 after 111; battles still resolve
- [ ] "With meat shields" builds the shield from your highest tier below your best (T3 if you have T3 and T4)
- [ ] In a big fight a 20k T3 shield saves clearly more T4 than a 20k T1 shield (Layers tab: compare what each soaked)

## Sanctuary tiers and one counter wheel (part 113: app + SQL 113)
- [ ] Run SQL part 113 after 112
- [ ] Lose a big defence with a full hospital: revive from the Royal Sanctuary; the Training Hall per-tier line shows them back at their own tiers
- [ ] A battle's "army mix" % follows the Training Hall's counters (e.g. Mages into Infantry shows a bonus)
- [ ] Campaign, stronghold and landmark fights still resolve

## The Ancient Wyrm, part 1: the fight (SQL 114, server only)
- [ ] Run SQL part 114 after 113. Nothing shows in the app until part 116.
- [ ] Friday 20:00 New York time: every realm gets a Wyrm north of the Citadel and alliance chat announces it
- [ ] (SQL editor) `select * from wyrms;` shows it; a march or rally on it (part 116 adds the buttons) leaves troops wounded, never dead
- [ ] If it isn't slain, it leaves after 24 hours; the next week's is a level lower (a level higher if slain)

## The Ancient Wyrm, part 2: rewards (SQL 115, server only)
- [ ] Run SQL part 115 after 114
- [ ] When the Wyrm falls or leaves, everyone who struck it gets a mail with the everyone chest, their rank reward and (top 3 alliances) the alliance reward
- [ ] Slain: rewards are 50% bigger; the killing blow and the top 3 get the Wyrmslayer title and Wyrmscale frame
- [ ] Scales shop limits reset when the next Wyrm rises

## The Ancient Wyrm, part 3: the app (part 116, app only)
- [ ] Realm map: a "🐲 Ancient Wyrm rises in …" pill at the top; on Friday night it reads "… is awake • … left" and the Wyrm stands north of the Citadel
- [ ] Tap the pill or the Wyrm: the event screen shows its health with the phase marks, the three phases (current one lit), your damage / hits / rank / Scales, Lords and Alliances boards and the rewards
- [ ] Strike: pick troops (tiers, meat shields) and march; Rally sends an alliance rally
- [ ] The strike's report (Mail → Dragon & Wyrm) shows damage, its health before → after, phases crossed, your layers and a round-by-round feed; "nobody died"
- [ ] Scales Shop: buy items until the weekly limit; Titles & Frames: once earned, pick Wyrmslayer and the Wyrmscale frame; the HUD portrait ring turns emerald-violet and your profile shows "🐲 Wyrmslayer"


## Map search remembers (part 116: app + SQL 116)
- [ ] Run SQL part 116
- [ ] Search Monster level 7, close the panel, reopen it: it opens on Monster at 7; Farm keeps its own level
- [ ] Sign in on another device: the search opens where you left it

## Alliance Tech v2 (SQL 117, server only; the new screens come in part 118)
- [ ] Run SQL part 117 (it resets every alliance's tech to 0 and gives each alliance 3 of every store item)
- [ ] Test DB: run `supabase/tests/alliance_tech.sql` after 107-117; every line prints, nothing errors
- [ ] Until part 118 ships, the old Alliance Tech screen shows no nodes: that's expected

## Event Center (part 118: app + SQL 118)
- [ ] Run SQL part 118
- [ ] Tap Events (city or realm map): the Event Center opens with today's date in orange and two weeks across; weekends in red
- [ ] Duel shows Monday-Saturday bars, Wyrm a Friday-evening bar, Throne War its Saturday (when one falls in the 2 weeks)
- [ ] Live events count down "Event ends in", upcoming ones "Starts in"
- [ ] Tap Duel / Wyrm / Arena / Campaign / Rise: each opens its screen; Throne War and Red Dragon show their rules
- [ ] The Campaign button is gone from the right-hand HUD (it's a row in the Event Center now)

## March pace fix (part 119: app + SQL 119)
- [ ] Run SQL part 119
- [ ] Send a march, tap Speed up: with no 60m speed-ups the buttons read 💎 150 / 💎 300 and work
- [ ] With a 25% March Recall in the bag, Fast Pace reads "Owned: n" and uses it first

## Troop Details and march formations (part 120: app + SQL 120)
- [ ] Run SQL part 120
- [ ] The Drill Yard has a red war banner between the Drill Grounds; tap it (or the Drill Grounds' Troops bubble): Troop Details opens
- [ ] Totals: troops, food upkeep / h, dispatches, wounded / beds; Inside shows each class by tier with art; Outside lists armies on the march
- [ ] Lower tiers show a gold arrow: tap one, pick the tier and how many, Upgrade
- [ ] Formation I-V at the bottom: set a name and troops, Save; Clear empties it
- [ ] Dispatch: the Formation row fills the march from a saved one (capped by what's home and the march size); 💾 then a slot saves the current pick

## Red screen edge when attacked (part 121, app only)
- [ ] Have someone send an attack (or scout-attack) at your castle: a soft red glow breathes round the screen edges while it marches
- [ ] It breathes slowly (about one pulse every 2.4 s), then settles to a steady glow after ~12 s; reinforcements don't trigger it
- [ ] Profile → Settings: "Red screen edge when attacked" turns it off and on at once
- [ ] With the phone's "Remove animations" on, the glow holds still

## Loading screen (part 122, app only)
- [ ] Cold-start the app: the citadel art slowly pushes in under the gold CROWNFALL crest; the bar fills through "Opening the gates…", "Raising your Obsidian Citadel…", "Entering the realm…"
- [ ] It stays at least ~2 s, fades out into the city, and never longer than 20 s even on a bad connection
- [ ] Tips change every 4 s; the version shows bottom-right

## The Final Oath (part 121: app + SQL 121)
- [ ] Run SQL part 121
- [ ] The app's name under its icon reads "The Final Oath"; the sign-in screen title too
- [ ] System mail and room notices come from "The Final Oath"; new lords get "Welcome to The Final Oath"

## Updates from the loading screen (part 123, app + CI)
- [ ] After this merges, the next build publishes `version.json` next to the APK on the "latest" release
- [ ] Install that build, then merge anything else: on the next launch the loading screen shows "A new version is ready" with the versions and size
- [ ] Download update: the gold bar shows MB and %; then Android's installer opens (first time: allow installs from The Final Oath, come back, tap Install)
- [ ] Later skips it for this launch; with no network the game starts as normal


## Alliance settings: tag, open/closed, power to join (part 122: app + SQL 122)
- [ ] Run SQL part 122
- [ ] As the leader, Alliance → Manage → Settings: the Tag field is editable (2–5 letters/numbers, typed in capitals); saving changes it everywhere and posts "changed the tag from [OLD] to [NEW]" in alliance chat
- [ ] A tag another alliance in the realm already uses is refused with a clear message
- [ ] "Open to all" / "Ask to join" are two buttons; switching posts the gates open/closed message and the header chip follows
- [ ] Set "Power required to join" above a test lord's power: in the alliance list they see "Needs X power to join" in red and a greyed "Too weak" button; joining or asking is refused by the server too
- [ ] An invite still works for that lord (invites skip the requirement); set it back to 0 and anyone can join again

## Daily Quests v2 (part 123: app + SQL 123)
- [ ] Run SQL part 123
- [ ] Quests opens on the weekly chest (countdown to Monday, Lv and x/600 bar), then Daily Tasks: current points, time left, six chests at 20/60/120/170/220/300
- [ ] Task cards come two per row with art, "Points +N" and a % bar; tap a card for what to do; finished ones drop to the end in teal
- [ ] Train infantry/pikemen, archers/mages, cavalry and siege: each fills its own card; healing, gem spending, speed-ups and a Wyrm hit fill theirs
- [ ] Tap a chest: the Rewards list shows; Claim works once you have the points, then it greys with a tick
- [ ] Exquisite Bronze/Silver/Gold: locked without active VIP 1+; with VIP they open at 100/200/300
- [ ] Daily points also fill the weekly bar; Lv 1 opens at 600, Lv 2 at 1200 (after Lv 1), Lv 3 at 1800

## Realms 2 and 3 land (part 124: app + SQL 124)
- [ ] Run SQL part 124 (it moves things and refills monsters/tiles, so give it a few seconds)
- [ ] Aether Reach and Emberfall Wastes: no monsters, resource tiles, bosses or castles on water, lava or rock
- [ ] Aether Reach: the Sovereign Citadel and its turrets stand on the dark marsh, not in water
- [ ] Emberfall: the Ancient Shrine and the bastions stand on open ground
- [ ] Realm 1 looks the same as before

## Teleports and Realm Passage (part 125: app + SQL 125)
- [ ] Run SQL part 125
- [ ] Gem Shop → Territory Teleport: lands a few squares from one of your alliance's strongholds; with no stronghold, near your leader or another member
- [ ] Random Teleport: lands on open ground in the outer zones every time (no "No open ground found")
- [ ] Precise Teleport still lands on the square you type
- [ ] Map → Realms: "Move to <realm>" buttons for the other realms; the confirm shows the cost (free at Castle ≤ 6, once) and that you leave your alliance
- [ ] Moving: castle appears in the new realm with an 8-hour shield and a welcome mail; you're out of your old alliance (a leader's alliance passes to an officer, or disbands if alone)
- [ ] Moving again within 7 days is refused with the time left; moving with troops out is refused

## Tap open ground on the map (part 127: app + SQL 126)
- [ ] Run SQL part 126
- [ ] Tap an empty square on the map: a ring opens with "Open ground" and X/Y, plus Teleport (everyone), Build and Teleport Invite (leaders/officers)
- [ ] Tap empty ground again (or the ring's ✕): it closes; tapping a castle still opens the castle ring
- [ ] Teleport: shows "Uses 1 Precise Teleport" if you have one, else 💎1,500; confirming moves your castle to that square
- [ ] Build: Alliance Territory card with Stronghold (leader, none yet), Banner and Mine; each opens the usual dialog
- [ ] Teleport Invite: member list (no bots, not you) with Invite; the member gets a mail
- [ ] As the member: a banner on the map "📨 X invites you…"; View centres there; Teleport moves you free; Decline removes it
- [ ] A plain member can't invite (no Build/Invite buttons); water/blocked squares are refused

## Guided tutorial (part 126, app only)
- [ ] New lord (or clear the app's data): the card says "follow the golden finger"; Let's begin
- [ ] The city glides to the Farm with a pulsing ring and a bobbing 👇; tapping it opens the bubbles and the finger moves to Upgrade
- [ ] In the upgrade screen the Upgrade button glows with a finger; tapping it moves the tour on even if the build finishes at once
- [ ] Same for the Barracks → Recruit → Train
- [ ] Then 👉 on Quests (top right), then 👇 on the Realm picture (bottom left); then Claim reward
- [ ] Skip tour still works; nothing glows once the tour is done

## Discord bot lookups (SQL 127, bot only)
- [ ] Run SQL part 127; add `SUPABASE_URL` and `SUPABASE_ANON_KEY` (anon key only) in Render
- [ ] `!player <your name>` shows power, castle, realm rank and alliance; `!alliance <tag>` shows power, members, leader
- [ ] `!top` lists the strongest lords (no bots) and alliances

## Tester fixes: dispatch cap, gathering, Gem Shop to bag (part 128: app + SQL 128)
- [ ] Run SQL part 128
- [ ] Dispatch: the count shows picked / march cap; the first pick and Fast Pick never go over the cap; typing a bigger number stops at the cap
- [ ] Gather on a resource tile: the 🛒 shows load / what's left; Fast Pick sends just enough troops to carry it all (fewer if the tile is small)
- [ ] Gem Shop: tapping a shield (or teleport, horn…) offers "Buy & use now", "Buy 1 for my bag" and "Buy 5 for my bag"; bag buys show up in Items → War
- [ ] With a shield already up, the shield row still lets you buy it for the bag; "Buy & use" stays greyed
- [ ] Items: using a bagged shield applies it; Precise Teleport says to use it from the map
- [ ] The shield item picture no longer has the stray white streak

## Teleport placement on the map (part 129, app only)
- [ ] Tap open ground → Teleport: the map centres there and a see-through copy of your castle appears with 4 squares under it
- [ ] Squares are green on open ground, red on water/mountains/lava, next to castles, sites or the realm edge, and all red in the Black Soil or a zone your Castle level can't enter
- [ ] Drag the castle to move it (grab it or just above it); dragging elsewhere still pans; tapping the map moves the castle there
- [ ] The panel shows X/Y, why it's red, Cancel and Teleport (📍 count, or 💎 1,500); Teleport is greyed while anything is red
- [ ] Teleport lands the castle on the shown squares
## Locked internal functions (SQL 129)
- [ ] Run SQL part 129; it ends with anon_still_open = 0
- [ ] Play normally for a few minutes: marches resolve, the Wyrm and chat rooms still work, rallies show their cap

## Train every troop type at once (SQL 130, app + SQL)
- [ ] Start training in the Barracks, then the Stables and the Archery Range: all three run together; a 2nd batch in the same building is refused
- [ ] A timer pill per building top-left; each building shows its own Training… bubble and countdown
- [ ] Speed Up on one building only shortens that one; finished batches join the garrison by themselves
- [ ] A phone alert for each building when it finishes; daily quests / Duel still count training

## Daily tasks, help bubbles (SQL 131, app + SQL)

1. Donate to alliance tech 10 times. **Quests → Daily**: "Alliance Donation" goes up by 1 each time and completes at 10 (#184).
2. "Collect Resources" is no longer in the daily task list (#187).
3. In an alliance, start a building upgrade. A **"Ask for help"** bubble shows over the building (estate plots too, and the Academy while researching). Tap it: "Your alliance has been asked for help." and the bubble goes away (#186).
4. With the 2nd builder busy, its building gets its own bubble.

## Teleport anywhere the map shows green (SQL 132, app + SQL)

1. Realm 1: tap open ground → **Teleport**. Wherever the castle shows green, **Teleport** works (no "You can't land there").
2. Drag it next to the Black Soil: squares 137–165 around the Citadel now show red in the app, as the server says.

## Lord talent trees (SQL 133, app + SQL)

1. Profile → **Talents**: three tabs, Warfare (18 nodes), Economy (11), Balance (10), with points per tree. Header shows `★ TP: free / earned`.
2. Lords who had old talents got a "New talent trees" mail and all their points back.
3. Tap **March Capacity I** → inspector: Now / Next (green) / Max. **+1 Point** spends 1; **Max (+N)** fills it.
4. Tap a locked node (e.g. Vanguard Might): red "Requires Immediate Return Lv 1/1", no buttons.
5. Lines turn the tree colour when a prerequisite is met, gold when both ends are maxed.
6. Warfare bottom: Rescue **OR** Arcane Cataclysm. Learn one; the other shows a red lock and can't be learned.
7. Row 4 of Warfare fits five medallions side by side on a 360dp phone.
8. Active skills (SKILL banner) can be learned; casting arrives in the next stage.
9. Stats: Cavalry Charge 10/10 → Cavalry ATK +15% on the stat sheet; Expanded Infirmary adds beds; Timber & Harvest raises Food and Wood output only.
10. Page 1/2/3: tap → save current / activate. Page 3 shows 🔒 under VIP 9. **Reset** asks first (Tome or 1,000 gems).

## Lord active skills (SQL 134, app + SQL)

1. City or realm screen: a 👑 button above the zoom buttons. Gold badge = skills ready to cast; green pulsing ring while a buff runs.
2. Tap it: "Lord Active Skills" drawer slides up. Filters All / Combat / Economy / Support. Unlearned skills sit under "Locked in Talent Tree"; tapping one opens the tree on that node. **Talents** opens the tree.
3. **Bumper Harvest**: CAST → message with Food/Wood/Stone/Gold gained; card shows a dark sweep and a live countdown (12h).
4. **Total Mobilization**: green border, "ACTIVE: 59m 59s" ticking; march capacity +10% in Dispatch.
5. **Immediate Return** (asks first): every march out (not rallies) is home at once; gatherers bring what they had.
6. **Instant Gather** (asks first): gatherers finish with a full load.
7. **Rescue** / **Arcane Cataclysm**: card says "READY FOR YOUR NEXT BATTLE"; after the battle it goes to cooldown. Rescue: the dead of that battle show up as wounded (beds allowing).
8. **Energetic Surge**: +50 stamina (can pass 100, up to 200). **Trap & Mana Surge**: +500 traps (room allowing), training +20% for 1h.
9. **Sovereign's Sanctuary**: storehouse protection doubles for 2h.
10. Casting a skill on cooldown or not learned shows the reason.

## Command Sanctum (SQL 135, app + SQL)

1. City: the round plaza in the middle of the castle shows an empty pad. Under Castle 6 it says "Castle 6"; tapping it says it opens at Castle 6.
2. Castle 6+: the pad says "Build Command Sanctum"; tap → the upgrade screen; build it. The Command Sanctum stands on the plaza (its own art from PR #194: 4 stages, 1-5, 6-12, 13-20, 21-25).
3. Tap it: Info / Upgrade / **Skills** bubbles. **Skills** opens the Command Sanctum: level, "Skill cooldowns: -0.4%", next level, Upgrade, "Open Lord Talent Trees", Page 1/2/3.
4. **Skills** tab = the same cast grid as the 👑 drawer. Cooldowns there show the cut (Lv 25: Bumper Harvest 10h 48m instead of 12h).
5. **Skill Book** tab: filters All [39], Offensive & Active [10], Passive [29], Mage Skills; "Your passive bonuses" adds up what you have; each entry shows Now / Max and **Jump ›** opens the tree on that node.
6. The 👑 drawer header says "Command Sanctum Lv N: -x% Skill CD".
7. Power goes up when the Sanctum levels.

## Stamina bar and the last talent passives (SQL 136, app + SQL)

1. City HUD: under the Lv / XP bar by your portrait, a green ⚡ bar and "N/100" (issue #189).
2. Your Lord profile: a ⚡ row under the honor bars: "Stamina N / 100 • full in …", plus "+x% recovery" with VIP 3+ or Stamina Recovery I. Other lords' profiles don't show it.
3. Learn Stamina Recovery I (5 ranks = +15%): a point comes every ~4m 21s instead of 5m; the hunt panel's "+1 in" and the profile's "full in" agree.
4. Talent tree: no node says "arrives in a later update" any more.
5. Caravan Load Capacity: the gather picker's load and the amount brought home grow by 2% per rank.
6. Monster Slayer March: marches to monsters and dragons are faster; hunts and boss rallies hit harder (the report's attacker power).
7. Expanded Infirmary: healing food/gold drop 1% per rank. Field Medic: heals finish 1.75% faster per rank.
8. Bastion Engineer: trap building time drops.
9. Garrison Arcane Watch: defending your own castle, every troop class gets +1.2% DEF per rank (not when you attack).
10. Siege Demolition: your siege breaks more wall and wall traps when you attack a castle.
11. Sovereign's Sanctuary: while it runs, Mages hit 20% harder when your castle is attacked.

## Main & Growth Quests (SQL 137, app + SQL)

1. Quests (top-right) now has three tabs: MAIN, GROWTH, DAILY, each with a red badge for rewards ready.
2. MAIN: the chapter title, the Core Quest (Castle level) highlighted, side quests below; each shows progress, rewards (gems / food / wood / speed-ups) and Go or Claim.
3. Claim a finished quest: rewards arrive (crates in the bag, speed-ups, gems); it turns to "✓ Claimed".
4. Chapter Rewards: once every quest is done, "Claim & open Chapter N+1" pays the chapter reward plus any quest rewards you didn't claim.
5. GROWTH: tracks by category (Troops & Combat, Economy, Power & Heroes, Alliance), ready ones first; claiming moves the track to its next tier.
6. Go buttons: buildings open on the city, troops open their hall, research opens the Academy, monsters/gathering go to the realm, alliance/heroes/arena/tavern open their screens.
7. City: a quest bar at the bottom-left shows the next Main Quest (or one to claim); Go / Claim work from it, tapping its text opens Quests.

## Loot Engine (SQL 138, app + SQL)

1. Tap a monster on the realm map: the sheet lists **Possible drops** with amounts, chances and rarity colours; a level you've never beaten shows a gold "First kill" block on top.
2. Beat it: the battle report shows every drop (and the first-kill bonus). Beat the same level again: no first-kill block.
3. Family materials: Lv 1/6/11.. drop Beast Hide, Lv 2/7/.. Stolen Silver, Lv 3/8/.. Harpy Feather, Lv 4/9/.. Golem Ore, Lv 5/10/.. Outpost Rune.
4. Armory → Forge: grade 2+ shows the slot's family material cost (2/4/6/8); without enough, forging says which monster to hunt. Grade 1 needs none.
5. Grade 5 asks for a Sovereign Sigil (tier-5 boss only).
6. Boss sheet lists each member's drops plus the MVP extras; after a win, alliance chat names the MVP.
7. Items → Loot Log shows your last 50 drops, newest first, coloured by best rarity.
8. A lucky Legendary/Sovereign drop (e.g. grade-4 material from a Lv 21+ monster) posts a Herald line in realm chat and alliance chat.
9. Empty a resource tile: sometimes a material and/or a random family material (shown in the Loot Log).

## Production & Training Boosts (SQL 139, app + SQL)

1. Gem Shop: a new Boosts section at the top lists Production Boost (1 day 400, 7 days 2,000) and Training Boost (1 day 600, 7 days 3,000).
2. Buy a Production Boost: the buff strip shows "+25% production" with a countdown, and the estate's hourly rates go up by 25 points.
3. Buy a Training Boost: "+30% training" appears; a new training batch takes noticeably less time (also for a lord already at the training-speed cap).
4. Use a second one while the first runs: the countdown grows by 1 or 7 days.
5. Stock one into the bag, then use it from Items → Others.
6. Alliance Store (Honor Coins) sells the 1-day boosts for 20,000 / 30,000.

## Turf, banners and the Alliance Mine (SQL 140, app + SQL)

1. As leader or officer, long-press inside your stronghold's drawn land (up to 6 squares out): the dialog now offers the four Alliance Mine buttons; build one and it appears there.
2. Send a gather march to the mine: troops bring resources home and the mine never runs dry.
3. Plant a banner just outside the stronghold's land (up to 9 squares from it): it costs 25,000 Stone and its 5 x 5 squares turn your colour on the map.
4. Try a spot far from your land: the dialog says it's too far and the button is off; the server refuses it too.
5. Try planting on top of one of your banners: refused with "plant further out".
6. A banner next to another alliance's land is refused.
7. Your castle on your turf gets the +15% output; tiles on your turf gather +20%.

## Upgrade requirements: Go buttons (app)

1. Open the Castle's upgrade page while a required building is too low (e.g. Castle 4 → 5 with Barracks Lv 3): each building in the way has its own line with a gold Go button.
2. Tap Go: the page switches to that building's upgrade page.
3. On a building capped by the Castle (building level = Castle level), Go opens the Castle's upgrade page.
4. With nothing in the way, the line reads "All buildings required are ready" with no button.

## Alliance Citadel (SQL 141, app + SQL)

1. Alliance → Alliance Hall: a new wide "Alliance Citadel" tile opens the citadel. Tapping your own stronghold on the realm map shows "Enter the Citadel".
2. The citadel shows the courtyard art with the Grand Granary and Quarry Works open, and Royal Mint, Lumber Hall, Drill Yard and Scouts' Lodge greyed out with "Opens at Lv N". Drag to move around, pinch to zoom.
3. Header: Stronghold level, Pearls, and the Treasury (Food, Wood, Stone, Gold).
4. Tap the Granary: pick 1 / 4 / 8 hours and troops; the sheet shows how full the job is and what it pays (Treasury Food, your Pearls and box). Send: the troops leave home and the job appears under My Jobs with a countdown.
5. A member who joined less than 24 hours ago sees the wait and can't send. A third job (second for most) is refused when both slots are busy.
6. When the job ends (within a minute): a dialog shows Treasury +Food, Pearls (first job +50 bonus) and the box contents; the troops are home. Recall ends a job early: pay for the time worked, no box.
7. Officer: Upgrades → "Queue Stronghold Lv 2" adds it to Pending Upgrades with a progress bar and what's still needed. With 300K Food and 300K Stone in the Treasury, Start spends them (posted in alliance chat) and builds for 4 hours; at level 2 the Royal Mint opens.
8. Officer: in a building, "★ Treasury needs this" makes it glow on the map and top the Jobs list; "Queue Lv 2" adds a building upgrade (needs the stronghold at that level).
9. While the stronghold is under siege, no new jobs start. If it falls, running jobs end and pay for the time worked.
10. Production buffs: each open building adds +1% per level to its resource for every member (Drill Yard: training speed).

## Decorate (SQL 142, app + SQL)

1. Tap your Castle in the estate: a new Decorate bubble sits next to Heroes. It opens the Decorate window.
2. Testing build: every lord owns every piece for free (a note at the bottom says so). The header shows your Overall Score.
3. Tabs: Frames, March, Castle, Wings, each with owned / total. Tap a piece: preview at the top, its own and use bonuses below.
4. Frames: the preview shows your portrait inside the frame. Press Use: the button turns to "In use" and the tile gets a tick.
5. Send a message in kingdom or alliance chat: your portrait in chat now wears the frame (new messages only).
6. Use a march look, castle skin or wings: it's saved and its use bonus counts (the realm map art comes in phase 2).
7. Bonuses: owning pieces adds up to +5% per stat; the piece in use in each slot adds its use bonus (e.g. Moonlit Silver +3% march speed). Check march times get a little shorter with Moonlit Silver or Phantom Riders in use.
8. Pick the default piece (Iron Oath, Standard Host, Classic Keep) to go back to no decoration.

## Decorate on the realm map (app)

1. Decorate → Castle: the preview now shows the realm-map art. Use Frost Citadel, Obsidian Bastion or Rise of the Citadel.
2. Go to the realm map: your castle is drawn with that skin, larger than a normal castle, with a coloured glow ring (ice blue, red or gold).
3. Decorate → Wings: Use Ember Wings or Silver Seraph; on the map the wings spread behind your castle and gently pulse.
4. Another lord's phone sees your skin and wings too (within a few seconds, when their map refreshes).
5. Pick Classic Keep / no wings: the usual castle comes back.

## Admin panel and admin chat bubble (SQL 143, app + SQL)

1. On the admin account (set by account id on the server), tap your Castle: a red Admin bubble appears next to Decorate. Other accounts never see it.
2. Admin → Announcement: post a message. It shows in kingdom chat as a crimson and gold Announcement and stays pinned at the top for 24 hours.
3. Find a lord by name (or paste an account id), tap them.
4. Give: Gems, a resource, an item (speed-ups, materials, shards...) or a decoration (days, or empty for permanent). They get it at once with a mail saying so; it shows in the Log.
5. Moderate: send a warning (mail), or mute for 1 h / 1 day / 3 / 7 days. A muted lord gets "You are muted in chat until …" in kingdom and alliance chat. Lift mute works.
6. Decorate → Bubbles: the admin account sees Royal Herald (admin only) and can Use it; its chat messages then show the gold and crimson bubble with the ADMIN tag. Other accounts don't see Royal Herald at all.

## Bullishness set (SQL 144, app + SQL)
1. Decorate → Castle, Wings, Frames and Bubbles each show a **Bullishness** piece, locked, "Get it from: Admin gift". Free testing does not unlock them.
2. Admin panel → Give → Decoration → pick a Bullishness piece (days, or 0 for permanent) for a lord. They get a mail and the piece unlocks.
3. Castle: Use it. The preview plays the fire-breathing bull. On the realm map the castle animates (fire, torches) with an orange glow ring, and the map keeps redrawing smoothly.
4. Wings: Use them. They split around the castle and beat forward and back with no jump.
5. Frame: Use it, then post in kingdom chat. Your portrait sits inside the flaming chain ring with the bull skull above it.
6. Bubble: Use it and post a short and a long message. The bubble stretches to fit; corners, the bull head and the tail keep their shape. Your own message is mirrored.
7. Someone without the pieces sees your castle, wings, frame and bubble the same way.

## Admin set gift and full-look preview (SQL 145, app + SQL)
1. Admin panel → Give → Decoration: the choices wrap onto several lines, with "★ Bullishness set (all 4)" first. Send it to a lord: one mail, and all four pieces unlock.
2. Decorate → tap any Bullishness piece (Castle, Wings, Frames or Bubbles tab). The preview shows "Bullishness set": the animated castle with its wings, and below it your portrait in the flaming frame next to a chat line in the Bullishness bubble.
3. Tap another piece (for example Frost Citadel). The preview shows that piece with the rest of what you're wearing.

## Frames and bubbles in Alliance chat (SQL 146, app + SQL)
1. With a frame and bubble in use (for example Bullishness), post in Alliance chat. Your portrait shows the frame and your line uses the bubble, as in Kingdom chat.
2. Lines written before this change keep the plain look.

## Private chats from Mail, and chat looks everywhere (SQL 147, app + SQL)
1. Mail → open a letter from (or to) another lord → **💬 Chat**. Chat opens on that private chat with a note "… opened a private chat about "<subject>"". Write back and forth; it scrolls like any room.
2. Open the same letter's Chat again: it goes to the same private chat, not a new one. It shows in Chat → Rooms with ✉ and the other lord's name, with no "＋ Add".
3. A lord who blocked you (or whom you blocked) can't be opened in a private chat.
4. With Bullishness (or the Royal Herald bubble) in use, post in World, Kingdom, a Room, a private chat, Alliance chat, and the Alliance hall's chat panel: each shows your frame and bubble.

## Newest message first, and chosen portraits in chat (SQL 148, app + SQL)
1. Open any chat (World, Kingdom, Alliance, a Room, a private chat): it opens on the newest message at the bottom.
2. Stay at the bottom while someone writes: the new line scrolls into view. Scroll up into the history, then have someone write: you stay put and a "↓ 1 new" button appears; tap it to jump down.
3. Your own message always scrolls into view.
4. A lord with a chosen photo (custom or Google portrait) shows that photo next to all their lines, old and new; change it and it updates in chat within a few minutes.
5. The Alliance hall's chat panel also opens on the newest message.

## Hunt sheet fits the screen (issue #221, app)
1. Tap a monster on the realm map. The sheet shows the art, power, "Possible drops (N)" folded into one line of icons, and the **Hunt** button, all on screen.
2. Tap "Possible drops" to unfold the full list (and again to fold it). The sheet scrolls if it's taller than the screen.
3. Same for a boss (Rally buttons) and a resource tile (Gather).


## Private chats in Mail, Chat from profiles, coordinates in chat (SQL 151, app + SQL)
1. Mail → Message: "💬 Private chats" lists one row per lord (portrait, frame, tag + name, last line, time, red unread count), newest first; letters follow under "✉ Letters".
2. Tap a row: the live chat opens on the newest message with the reply bar. Back to Mail: the unread count is gone, and the Mail badge on the bottom bar drops too.
3. "＋ Chat" → type a lord's name → the chat opens (the same one if it already exists).
4. Tap another lord's portrait anywhere → profile → **💬 Chat** opens the private chat.
5. In a private chat: 👤 opens their profile; **Hide** removes it from your list until they write again (it comes back with the new line unread).
6. If either lord blocks the other, new lines in their private chat are refused.
7. In any chat, tap 📍 to add your castle's coordinates; coordinates in a line (X:142 Y:88 or (142, 88)) show as gold 📍 chips. Tapping one closes Chat and centres the realm map on that spot.

## Shared reports and spots in chat, quick menu, slow mode (SQL 152, app + SQL)
1. Mail → Battle Report → open one → **📣 Share** (top right) → add a note → pick Alliance, Kingdom or World. The chat shows a card: VICTORY / DEFEAT banner, [TAG] attacker vs [TAG] defender, losses and loot, and a 📍 badge when the battle has a spot.
2. Tap the card: the full report opens over Chat (no star/delete); Back returns to the same place in the chat. Another lord who wasn't in the battle can open it too.
3. Tap the card's 📍 badge: Chat closes and the realm map centres on that spot.
4. Scout reports: open one → 📣 Share → same, with a SCOUT REPORT card.
5. Realm map: tap a castle, field or monster → 📣 Share → a LOCATION card with its name and 📍.
6. Sharing twice within 10 s is refused ("Wait a few seconds between shares").
7. In chat, tap another lord's portrait: View profile, Private chat (opens it in Rooms), Copy name, Block; admins also see Mute 1 h.
8. World chat: two lines within 3 s → "World chat is in slow mode". Any chat: the same line twice within a minute → "You just said that." Alliance chat: 1 s between lines.
9. Coordinates also work as 142:88 and [142, 88]; numbers off the map (over 299) stay plain text.

## Live rally cards in alliance chat (SQL 153, app + SQL; war rallies steps 1–2)
1. Sound a rally (boss or castle). Alliance chat (Chat → Alliance, and the Alliance hall's chat) shows a card from you: crimson ⚔ WAR RALLY or purple 🐉 BOSS RALLY, "Gathering 04:59" counting down every second, leader → target, 📍 target chip, fill bar "troops / cap • Joiners 0/5".
2. Another member taps **⚔ Join Rally**: their army joins; on everyone's card the bar and joiner count go up within a few seconds and their button reads "✓ Joined". Your own card reads "👑 Your rally".
3. When the cap or the joiner slots are full, the button reads "Rally full" and the server refuses more joins.
4. When it marches: "Marching 01:18" and **👁 Watch on map** (centres the map on the target). After the battle: **📜 View battle report** opens the report over Chat.
5. A cancelled rally's card dims to "Rally disbanded".

## War rallies: march to the leader, join sheet, War Hall (SQL 154, app + SQL; steps 3–4)
1. Realm map → enemy castle / bastion / Citadel → Declare War: pick 5, 10, 30 or 60 minutes (a war rally warns it drops your shield).
2. Another member taps ⚔ Join Rally (chat card or Alliance → War): the join sheet shows march time to the leader next to the muster time left (red + "⚡ … speed up" if late), room left and march cap, sliders only for the classes the leader allows, capped at min(march cap, room). A war rally with your shield up needs the "drops your Peace Shield" box ticked. Dispatch.
3. The card shows "🐎 1 on the way" and "Your army arrives in m:ss" (amber "⚠ … after it marches" if late).
4. Alliance → War: each rally lists everyone: 👑 leader, ✓ arrived, 🐎 m:ss, ⚠ late; troops by class. The leader sees **Send home** (troops and stamina back) and **🎯 Troop rules** (classes + lowest tier); a join that breaks the rules is refused.
5. When the muster ends, anyone still on the road is sent home and alliance chat says so; the rally fights with the leader's attack bonuses.

## Estate production overview and Stats & Bonuses (SQL 155, app + SQL)
1. Tap any resource on the top HUD: "Estate production" opens on that resource, with all four net rates on top. The amounts on the HUD now count up at the real rate (all bonuses, Food after upkeep).
2. Each resource: stock, 🛡 protected (Storehouse) vs ⚠ lootable with what a raid can carry off (30%), net /hr (green, or amber when upkeep beats farms); then Base (tap for your plots and levels) + Production bonus (+% and its sources) = Gross, − Troop upkeep (with the reduction) = Net. Locked Stone/Gold say from which Castle level.
3. Boost row: a running production boost shows its countdown; otherwise ⚡ Use (if you own one) or ⚡ Get boost (opens the Gem Shop).
4. 🔍 See bonus sources (or Profile → 📊 Stats & Bonuses): Economy & Production, Estate Development, Military & Combat. Tap a stat to see its sources; a source at 0 offers a shortcut (Talents, VIP, Decorate, Heroes, Alliance tech, Gem Shop).
5. Farm / Sawmill / Quarry / Gold Mine upgrade: "2,200/h → 2,600/h (+400 base)" and "(+656/h actual with your +64% bonus!)".

## Open Realm Migration (SQL 156, app + SQL)
1. Realm map → 🌍 Realms → **Browse realms & move castle**. Each realm shows "Realm #N — Name", its status (Open / New realm / Full / Maintenance, or Home), lords / cap, age, power cap, and 👑 sovereign. Tap a card for its 5 strongest lords and top 3 alliances.
2. 👁 View map opens that realm's map (as before). 🏰 Move here is greyed out for Full and Maintenance realms.
3. The checklist shows ✓ / ✗ for: 60,000 Gems or a Realm Passage, realm open (and power cap), Castle 6+, not in an alliance, every march / rally / garrison / camp / reinforcement home with no enemy march or rally coming and no War Frenzy, hospital kept, 7-day cooldown. Move castle stays greyed out until all pass.
4. With resources above Storehouse protection, an amber box lists what would be lost; Move castle needs the "I understand" box ticked. After the move, those amounts are gone and everything protected, bag items and Gems are kept.
5. Pay with 💎 Gems or 📜 Realm Passage (chips show what you have). After moving: new realm, outer lands, 8-hour shield, welcome mail with the new coordinates, the cooldown starts.
6. In an alliance: the move is refused ("Leave your alliance first"). It no longer auto-leaves.
7. Double-tapping Move only moves once (the second waits on the lock, then fails the cooldown).
8. Admin panel → Realm migration: change the Gem cost, minimum castle and cooldown (0 h allowed); set a realm's status, max lords and power cap; recent moves are listed. Give → Item → Realm Passage hands out a free move. Admins skip castle, power, population and cooldown limits (not price, alliance or marches).

## Faster battles (SQL 157, SQL only)
1. Attack a castle, a bastion and a stronghold: reports, losses, loot and wounded look as before (the battle numbers are identical; only the speed changed).
2. Research screens, Stats & Bonuses and Estate production show the same values as before.
3. An alliance can grow past 30 members (up to its cap of 50 + alliance tech).
4. Battles still resolve with the app open or closed (the 30 s server tick or any open app does the work, one at a time).

## Armies turn back when the target moves (SQL 158, SQL only)
1. Send a raid at a castle, then have that lord teleport before it lands: the army disappears from the map, its troops are home at once, and you get a "Target moved" letter with the old coordinates.
2. Same when the target's wall burns down and it is driven to the Outer Borderlands.
3. Reinforcements to an ally who teleports still arrive (they follow the castle).

## Resource top-up never blocks battles (SQL 159, SQL only)
1. Resources still tick up every few minutes with the app closed.
2. During a busy war (stress test), the `crownfall-accrue` job never fails with a deadlock.

## Bots: strength 1–5, fair information, bot count per realm (SQL 160, app + SQL)
1. Admin panel → Bots: tap 1–5 for every realm's default strength; the line under it explains the level.
2. Per realm: pick Default or 1–5, type a bot count, Apply. "N bots added, M retired" shows, and the realm's bot count updates. New bots have fresh names, castle levels near the realm's lords, and join small bot alliances (8 at most).
3. Lower the count: the weakest bots that are at home disappear; a bot leader hands the alliance to another member (or the empty alliance closes).
4. Level 1 bots act rarely and misjudge targets often (they sometimes lose); level 5 bots act about every 25 minutes and rarely misjudge.
5. Hermit bots never raid or fight for landmarks; they only gather.

## Bots sleep and play in sessions (SQL 161, app + SQL)
1. Admin → Bots: each realm shows "N bots (M awake)"; the awake share changes through the day (each bot has its own time zone).
2. A bot's actions come in bursts (a few marches minutes apart), then go quiet for hours; overnight in its time zone it does nothing.
3. The level line shows sleep hours (10 h at 1 down to 6 h at 5).

## Bots with personalities: moods, grumbles, alliance hopping (SQL 162, app + SQL)
1. Alliance settings (R4/R5): "AI lords may join" checkbox, saved at once; turning it off posts a notice in alliance chat.
2. With it on, alliance-free bots join an open human alliance (or ask to join a closed one; the request shows in Members). There are never more bots than humans (3 allowed at least).
3. Raid a bot in an alliance repeatedly with nobody reinforcing it: it grumbles in its alliance chat (at most once every 6 h), and may leave ("I am out. Good luck."); its alliance gets "X has left the alliance."
4. A bot never rejoins an alliance it left within 3 days; its unanswered request disappears after 24 h.
5. Admin → Bots: Social On/Off, Chat On/Off, Drama Calm/Normal/Dramatic; realms show how many bots are in human alliances.

## Bots work as a team and remember what they see (SQL 163, SQL + admin text)
1. Get raided while a bot is in your alliance: within its next session, the bot may send part of its army to reinforce you (Embassy); after ~6 quiet hours it takes them home.
2. Request alliance help: bots in your alliance tap help like players do.
3. Start an alliance rally with a long muster: bot members may join with about 40% of their army.
4. Attack a landmark held by a bot alliance: its members may send reinforcements to it within the hour.
5. March out near a strength-3+ bot rival: in the next half hour that bot is more likely to hit your castle.

## Closed realms and wing tips (SQL 165, app + SQL)
1. Admin → Realm migration: each realm has a grey "Closed" chip. Close a realm, Apply.
2. As a normal player: the closed realm is gone from the realm list and the realm browser; new sign-ups don't start there.
3. As admin: the closed realm still shows (grey) in the browser; "Move here" says "<realm> is not open yet."
4. Set it back to Open: players see it again and new lords can start there. Stress Test now shows as Closed.
5. Map: dragon castle wings fade out at the tips instead of ending in a straight cut.

## World care packs (SQL 166, app + SQL)
1. Admin panel → World care packs: pick a tier; its contents show under the chips.
2. Pick "Every realm" or one realm (each shows its count of real lords).
3. Saying: Random, or tap "Pick next ›" to step through the 12 sayings; optional note.
4. Send care pack → confirm dialog names the pack and how many lords → Send. "<Pack> sent to N lords in <realm>."
5. Each lord gets mail "🛡️ Knight's Provision" opening with the saying in quotes, "— The Final Oath", the contents and the note; crates, speed-ups and gems are in their bag. Bots get nothing.
6. Sending the same pack to the same realm again within a minute is refused; the Log shows the send.

## Gifts to claim in mail (SQL 167, app + SQL)
1. Send yourself a care pack (Admin → World care packs → your realm). Your bag and gems don't change yet.
2. Mail → System: the letter shows 🎁 and stays bold until claimed.
3. Open it: the saying, then a 🎁 Gift box listing everything, and a gold Claim button. No Delete button yet.
4. Tap Claim: "Claimed! Everything is in your bag."; crates, speed-ups and gems arrive; the box shows ✓ Claimed and Delete comes back.
5. Claiming again (e.g. a second phone) says "You already claimed this gift."

## Auto-join rallies (SQL 168, app + SQL)
1. Settings (profile ⚙) or Alliance → War: "⚔ Auto-join rallies" switch, off by default. Turn it on; pick 10/25/50/75/100%.
2. Another member sounds a rally with a muster of a minute or more: you're in it right away with that share of each troop type at home, and get a mail "⚔ You answered a rally".
3. A castle rally while your shield is up: you're skipped, unless "Join castle rallies even if it drops my shield" is ticked.
4. A full rally, a rally with no room left, or a boss rally without stamina: skipped quietly.
5. Turn it off: new rallies leave you alone.

## The 900 x 900 realm (SQL 169, app + SQL)
1. Open the realm map: your castle and alliance are where they were relative to each other; the Citadel is in the middle (X:451 Y:451) with its turrets and the Black Soil around it.
2. Zoom all the way out: the whole realm shows (low-detail ground), no stutter or out-of-memory on a mid-range phone.
3. Pan far across the map: monsters and resource tiles appear around where you look within a few seconds; rally bosses show everywhere (also in the realm overview).
4. Send a march: the ETA matches the arrival time; a trip to a monster 30 squares away takes about as long as a 10-square trip used to x 1.5.
5. Precise teleport: squares 18-881 work; the edge and water are refused. Chat coordinates up to 899 are tappable.
6. Strongholds, banners and expeditions can be placed across the whole map; zone teleport passes still need Castle 10 / 16 / 22.
7. Everyone got the mail "The realm has grown" with their new X / Y.

## Districts, Step 1 (SQL 170, app + SQL)
1. Realm map: under X / Y the pill shows the district you're looking at (Northwatch, Frostcrag, Duskmarsh, Sunspire, The Crownlands).
2. Tap a castle: its ring and info show its district; your profile shows yours.
3. Anyone whose castle stood on a new wall got a mail "Your castle moved" with the new spot, in the same district.
4. Send a march into another district: it arrives later than a straight line would (it goes through the gates); same-district marches are unchanged.
5. Precise teleport onto a wall line (e.g. X:450 Y:100) is refused like water.
6. Admin (SQL): `UPDATE border_gates SET state='SEALED' WHERE realm_id='realm-1'` then a march across districts says "The way is shut…"; set them back to OPEN.

## Districts, Step 2 (app only, uses the live `realm_layout` RPC)
1. Realm map: the district walls show as rock ridges (lava ridges in the south), with dirt gaps at the 8 gates.
2. Zoom out: the five district names (NORTHWATCH, FROSTCRAG, DUSKMARSH, SUNSPIRE, THE CROWNLANDS) float over their districts.
3. Tap a gate or a capital keep / grand fortress: a box says what it is, which districts it joins, and who holds it ("Open" / "Unclaimed" for now).
4. Send a march into another district: the march line bends through the gate(s), and the avatar and timer follow that path.
5. Open the realm overview (minimap): wall lines, coloured gate dots (green open, gold held, red sealed) and district names; tap a gate to jump there.
6. Admin (SQL): seal a gate, wait ~2 minutes or reopen the map: its dot turns red and new marches route around it.

## Districts, Step 3: the District War engine (SQL 171, app + SQL)
Nothing changes until an admin launches a realm: `SELECT admin_district_launch('realm-1', true)` from the admin's account (or ask Claude).
1. Before launch: gates and capitals show on the map; tapping one opens its sheet with "The District Wars haven't begun". Attacking it is refused (Fortified Peace).
2. Launch: everyone gets the mail "The District Wars begin"; Kingdom and District chat get the Herald line; every gate turns red (sealed). Marching to another district says "The way is shut…".
3. Chat → District tab: only lords in your district see what you write there.
4. As R4/R5, tap your district's Capital Keep → "⚔ Declare a siege". Your alliance chat and the District chat announce it; a war banner shows on the map with "window opens in 59:xx". Another district's Keep is refused while gates are sealed.
5. Attacking before the window opens is refused. When it opens (1 h later), the banner turns red. Beat the guardians (60k), and the banner counts "held mm:ss / 30:00".
6. After 30 min held in a row the siege is won: Kingdom chat says "[TAG] is now the Ruling House of …". The district panel (tap the district name under X / Y) shows the ruler; the R5 can name a Marshal, Steward and Warden.
7. Members living in that district get +15% production and +5% attack (Stats screen, "title" line).
8. Another alliance gathering in your district adds 2% to the tax pool; it is shared among your members there every hour.
9. Day 8: "The Border Wars begin": border gates turn green and can be besieged; Grand Fortresses too. Day 22: Imperial Gates.
10. A brand-new lord (or one who migrated in) gets "Choose your district" with lords per district; the emptiest is suggested. "Decide later" keeps the offer for 24 h.
11. Undo: `SELECT admin_district_launch('realm-1', false)` cancels open sieges and reopens every gate.

## District War admin controls (SQL 172)
1. Admin panel → "District Wars (testing)": pick a realm; it shows the phase, day, open sieges and rulers.
2. Start (day 1) → confirm: every gate turns red on the map. No mail unless "Mail every lord" is ticked.
3. Declare a siege as an R4/R5, then "Open windows now": the war banner turns red at once.
4. "Attackers win" / "Defenders hold" ends it at once; Kingdom chat names the new Ruling House.
5. "Clear 24 h peace" lets the same Keep be besieged again right away.
6. Border Wars / Crownlands jump the phase; tap a gate chip to seal or open it.
7. "Reset to before launch" puts everything back: gates open, no rulers, garrisons home.

## Realm Wars (SQL 173)
1. Admin panel → "Realm War (testing)": pick Crownlands as A and Stress Test as B, rifts after 5 min, 1 day, Castle 1+ → Start. Kingdom chat says "War!".
2. Map: a new "⚔ War" button opens the Realm War screen with the score and "Rift Gates open in 4:xx". Chat gets a Coalition tab.
3. Attacking a lord of your own realm says "Civil truce". Realm Passage is closed.
4. "Open the rifts now" (or wait): everyone gets the mail "The Rift Gates are open". Tap "Cross (free)" on a Rift: your castle lands in that district of the enemy realm and the map follows.
5. Other lords see your castle with a red "INVADER · Crownlands" nameplate and a red glow.
6. Attack an enemy castle or gather there: your points and your realm's score go up.
7. Coalition chat: only lords from your own realm see it, wherever their castle is.
8. "Return home through the rift": back next to your old spot with a 1-hour shield and a mail. If your walls fall to 0 in the enemy realm, the same happens automatically within a minute.
9. "End now + rewards": every invader comes home; the winners get "Victory in the Realm War" and every scorer gets "Your share" (mail gifts to claim). The realm browser shows "🏆 Won the Realm War against …".

## Battle balance (SQL 174)
1. Attack a castle with siege in the army: the battle report shows siege damage to the defenders' troops (before, siege only broke traps while any were left).
2. Mages vs siege: mages now deal more damage to siege (x1.3) and siege no longer deals extra damage to mages. The counter guide in the app says the same.
3. Archers last longer in a fight (+15% HP; replaced by 176).
4. Everyone got the mail "Battle update: siege, mages and archers".

## Battle fix (SQL 175)
1. Battle report of a 50k-troop fight: "thresh" is 500 (1% of the army), not 250.
2. Small fights (under 25k troops) are unchanged.

## Archer scaling (SQL 176)
1. T4 archers (Marksmen) vs the same number of T4 cavalry in the open: archers now win (before, they lost).
2. A pure T1 archer army lasts longer and hits a little harder than before.
3. Everyone got the mail "Battle update: archers".

## Crowned Heart set (SQL 177)
1. Admin panel → Give → Decoration → "★ Crowned Heart set (all 4)" to yourself: one mail, all four pieces in Decorate.
2. Decorate: the castle (white and gold palace with a ruby heart) and the wings play their animations; "👁 Preview set" shows "Crowned Heart set (preview)".
3. Realm map: your castle shows the new skin with the wings on either side and a rose glow ring.
4. Chat: the frame glitters around your portrait; the bubble has the winged heart on top, the blade tail under the left side, and the text sits inside the border at any length (short and long messages). Your own messages show the tail on the right.

## Glimmerwood set (SQL 178)
1. Admin panel → Give → Decoration → "★ Glimmerwood set (all 4)" to yourself: one mail, all four pieces.
2. Realm map: your castle is replaced by the Glimmerwood fairy queen standing on her glowing pool, with a teal glow ring; with the set wings on, a large pair of dragonfly wings sits behind her.
3. Chat: the leaf ring frame has its lantern hanging over the top of your portrait; the bubble has the winged lantern on top, the vine tail at the bottom left and a dark green inside, at any message length.

## Jade Sky castle skin (SQL 179)
1. Admin panel → Give → Decoration → "Jade Sky dragon (castle)" to yourself, then use it in Decorate.
2. Realm map: your castle becomes a coiled jade dragon on a bed of clouds, breathing and swaying, with a pale jade glow ring.
3. (SQL 180) Admin panel → "★ Jade Sky set (all 4)": one mail with the dragon, wings, frame and bubble. Chat: the frame is the dragon curled around your portrait with its head on top; the bubble has the dragon head and pearl on top and the cloud tail at the bottom left, with a dark teal inside.

## Realm map HUD tidy (app only)
1. World / Search / Realms are icon-only buttons, grouped tight just above the location bar.
2. The location bar is one small line ("🔍 X:605 Y:375 · Frostcrag ›"): tap the coordinates to go to a spot, the district name for its panel.
3. Return is small and shows how far your castle is from the middle of the screen ("34 away", or "Home" when you're there).
4. The Lord skill crown sits at the right end of that row on the realm map (the city keeps it where it was).
5. The Ancient Wyrm countdown is gone from the map; it's in the Event Center. While the Wyrm is awake, the Events button shows a badge.
6. With armies out, a "⚔ Marches N  timer ▴" tab sits top left: tap it to hide or show every march with its timer and Speed up.

## Requirement Go buttons (app only)
1. Open an upgrade whose requirement isn't met (e.g. "Needs Academy Lv 5"): tap Go. The upgrade page closes, the city glides to the Academy and its bubbles (Info, Upgrade, Research…) open.
2. Research: a locked research shows "✗ Research Academy Lv N" with a Go: same as above for the Academy.
3. A missing earlier research ("✗ Signal Runners Lv 2") has a Go that opens that research's page.

## Alliance territory part 1 (SQL 181)
1. Officer or leader: long-press open land touching your land → the dialog shows the banner cost from the Alliance Treasury (Stone + Wood). With an empty Treasury it refuses with the exact shortfall.
2. The map draws banners 15 × 15 and strongholds 21 × 21; land never shows on the far side of a district wall.
3. Try a banner just across a wall from your land: refused with "District gate locked …" or "Capture the … Gate to expand into …".
4. (Admin / SQL) give your alliance a gate next to your land while it's open: banners can now be planted on the far side; give the gate to another alliance: those banners go cut off (no land drawn) until you take it back.
5. Raising a stronghold costs nothing from your city; it's refused in the Crownlands and near gates / Capital Keeps.

## Banner construction (SQL 182)
1. Place a banner site (officer): chat says "placed a banner site … Send troops to build it!". The map shows no land for it yet.
2. Long-press the site: "🚧 Banner site … 0% built • no builders yet" with "🔨 Send builders". Send a march: when it arrives the dialog shows the % and "done in …" (about an hour for ~50k tier-1 troops; bigger armies faster, never under 10 minutes).
3. "Call mine back" returns your troops at once; the rest keep building.
4. When it finishes: chat "A banner … is built", its land appears, builders are home.

## Turrets and forward outposts (SQL 183)
1. Officer, long-press your own land: "🏹 Place a turret site" (Treasury cost shown, 4 max). Build it with "Send builders".
2. A finished turret: enemy marches passing within 10 squares lose 3% a minute (up to 5 times); your castle within 10 squares gets +10% defense (Stats).
3. In the Crownlands just inside an inner gate your alliance holds (while open): "🏕 Place a forward outpost site". Once built, banners can be chained from it even without a stronghold in this realm; losing the gate cuts the outpost and its banners off.

## Territory on the map (SQL 184)

1. As an officer, long-press empty land next to your stronghold: a green 15 × 15 square shows, the dialog lists the Alliance Treasury and says "This spot works".
2. Long-press across a district wall: the square is red and the dialog names the reason (gate locked, gate not captured, wall in the way, supply line cut, vault short).
3. Plant a banner: its land shows as a dashed square with a gold progress bar until builders finish it.
4. Hold an open border gate with land touching it: a 19 × 19 square of your colour covers the gate.
5. Lose that gate: banners past it turn dim and dashed, and the dialog on them says "⚠ Supply Line Cut (Gate Lost)".
6. Place a turret: a tower icon with a faint dashed 10-square range appears.

## Alliance Help pays Pearls (SQL 185)

1. Alliance tab → **Alliance Help** tile: the list of allies' build and research timers opens (not resource aid). The badge counts both.
2. The top card says "Each help pays 5 Pearls" and how many are left today out of 100.
3. Tap **Help** on one row: that ally's timer drops, the row leaves the list, and a message says "+5 Pearls".
4. Tap **Help All**: the button shows the Pearls it will pay; afterwards the message says how many allies you helped and the Pearls earned.
5. After 20 helps in a day the card says today's Pearls are earned; helping still works and pays Honor Coins.
6. "Resource Aid requests →" at the bottom opens the old resource aid page.

## Quick-help bubble over the Alliance shield

1. Have an ally ask for help on a build or research.
2. Within about 30 seconds a bobbing green 🤝 bubble shows just above the Alliance shield, with a red count and the Pearls it pays.
3. Tap it: every open request is helped at once (same as Help All), a message shows the helps and Pearls, and the bubble goes away.
4. With no one asking, or with no alliance, there is no bubble.

## Unread vs read mail

1. Get a new letter, battle report or scout report. Open its folder: the new row is bright with a gold edge, a bold title and a red dot under the time.
2. Rows you've already read are darker grey and faded.
3. Open the letter (or tap the report): back in the list, that row is now darkened with no dot.
4. Leave the folder and come back: reports that were new on the last visit are now darkened too.
5. Private chats under Messages: unread ones are bright with the red count; read ones are darkened.

## District spawns, map search and Storehouses (SQL 186)

1. Pan round an outer district: monsters and fields are spread evenly; monsters go up to Lv 20 there, Lv 15–25 in the Crownlands.
2. Map search → Monster → pick a level you can't see near the camera → Search: the map jumps to the nearest one, in the district you're looking at when there is one.
3. Each district has a **Storehouse** (Northwatch, Frostcrag, Duskmarsh, Sunspire, Crownlands). Tap one: it shows "1.2K Food • 1.2K Wood • 900 Stone • 420 Gold / hour, paid into the holding alliance's Stronghold Treasury" (Crownlands double).
4. Capture a Storehouse: within about 5 minutes the alliance's Treasury (banner dialog / Alliance Citadel) goes up.
5. The Ancient Shrine still pays alliance tech XP.

## Faster healing (SQL 187)

1. Get troops wounded, open the Hospital and pick them: the time shown is about 0.3 s per T1 troop, 0.5 s T2, 0.8 s T3, 1.2 s T4, less 3% per hospital level.
2. Start the heal: the timer matches what the screen showed (within a second or two).
3. Example: 3,550 T1 troops on a Lv 5 hospital with 15% heal research ≈ 13 minutes (was about 1 h 30).

## Open crates from the bag when short (part 188)

For each of: start a research, train troops, quick-train, unlock a troop tier, upgrade troops to a higher tier, heal (Heal and Heal + Speed Up), upgrade a 2nd–4th building plot:
1. Have too little loose Food / Wood / Stone / Gold, but enough resource crates in the Bag to cover it.
2. The screen says "🎒 Short …: you'll be asked to open crates from your bag" and the button stays tappable.
3. Tap it: a "🎒 Open crates from your bag?" box lists what's missing. **Cancel** does nothing; **Open & continue** opens just enough crates and starts the action.
4. With not enough even in the Bag, the button stays disabled / says "Not enough resources" as before.

## Smaller tap ring, share coordinates, bookmark book (SQL 188)

1. Tap open ground: the ring is smaller (buttons sit on its edge), so the map around it stays tappable. Same for a castle or camp.
2. Under the coordinates: 📖 on the left, 📤 on the right.
3. 📤 → pick Alliance / Kingdom / World chat (+ note): the spot is posted as a card; tapping its 📍 jumps there.
4. 📖 → name it, pick 👍 Friendly or 💀 Enemy (an enemy castle starts on Enemy) → Save: "📖 Bookmarked …".
5. Left map tools → 📖 book: Friendly / Enemy tabs with counts; tap a coordinate to jump there; ✕ asks, then removes it.
6. Sign in on another phone: the same bookmarks are there.

## Occupy a square (SQL 189)

1. Tap open ground on the realm map → **🚩 Occupy** → pick troops → March.
2. When they arrive, a notice says "My troops are holding X:… Y:…" and a green flag stands on the square (no march line).
3. Tap your flag: the ring offers **Recall**; recall brings the troops home.
4. On another account (not an ally), tap the red flag: **Attack** sends a march; the battle report shows up in Mail. Win and the holders go home.
5. Allies see a blue flag and get no Attack button. Nobody can build, teleport or land on a held square.

## Citadel work uses march slots (SQL 190, GitHub #283)

1. Start a job in the Alliance Citadel.
2. Quick Find → Dispatches: one slot shows "⚒ Working in the Alliance Citadel"; Troop Details counts it in Dispatches (e.g. 1/3).
3. Fill the remaining slots with marches: a new march (or another citadel job) is refused with "All N march slots are busy".

## Rally pop-up (GitHub #278)

1. On account A, start a rally. On account B (same alliance, app open), a "📯 Rally!" box appears: leader, target, time to march, joined count and power.
2. **Join** opens the usual join sheet; **Later** closes it. Each rally pops up once; your own rallies, ones you've joined, full ones and ones about to march never pop up.

## March pills: recall and fold (part 194)

1. Send a march: the top-left "⚔ Marches 1 … ▼ Show" header starts folded; tap it to show the pills ("▲ Hide" folds them again).
2. While marching, the pill has **Speed up**; once it's there (holding a square, gathering, reinforcing) it has **↩ Recall** instead.
3. An occupation reads "🚩 Holding X:… Y:…" and "Holding" (not "Arriving").
4. Tap a pill anywhere else: its speed-up / recall box opens.

## Move the stronghold (SQL 194)

1. As the leader, tap open ground in an outer district → **Build** → **Move Stronghold here** → **Move it**.
2. The stronghold jumps to the spot, alliance chat says so, the Treasury drops by 50K Food / Wood / Stone + 25K Gold, and garrisoned troops come home.
3. Try again straight away: "The stronghold moved recently: it can move again in 6d 23h."
4. Officers (R4) don't see the option; the Crownlands, walls and gate approaches are refused with the same reasons as founding.

## Update highlights (part 195)
1. Merge a PR whose description has a **Player notes:** list. When the main build finishes, the "latest" release says **What's new** with those lines, and #updates gets the post (if the webhook secret is set).
2. On an older sideload build, open the game: the update box lists **What's new** above Download update.

## Tappable report coordinates (part 196, SQL 196)
1. Open a scout report from the Watchtower: the target's coordinates are gold-blue, underlined, with 📍, and read like map coordinates (0–899), not big numbers. Tap them: the report closes and the map opens on that castle.
2. Open a battle report in Mail: tap **Battle Position**, or either side's X/Y under the names: the map opens on that spot.
3. Share a battle report and a scout report to chat: both cards now show the 📍 badge; tap it to jump. Open the shared report from chat and tap its coordinates: chat closes and the map shows the spot.

## Hero Store (part 197, SQL 197)
1. Heroes → **🏅 Store**. The top shows your Hero Badges. Do a Silver pull in the Tavern: badges go up by 1 (Gold 10, Ember 25).
2. **Today's deals**: three heroes (Rare, Epic, Legendary). Buy one: badges drop by its price, the hero's shards go up, and its button says **Bought**. The same three show all day; new ones after midnight UTC.
3. **Daily**: buy Skill Medals: "4 of 5 left this day"; medals in the Heroes header go up by 200. After 5 buys it says **Sold out**.
4. **Weekly**: Gold Key adds a Gold key in the Tavern. Ember Key says **Locked** until the Ember banner opens.
5. **Spare shards**: a hero with more shards than it needs for 5★ shows here; **Trade all** turns them into badges.

## Arena Store (part 198, SQL 198)
1. Arena → **Shop** opens the full Arena Store: your coins and tier at the top, then Daily, Weekly and Cosmetics.
2. Items above your tier say **Locked** with "Needs Gold tier" (etc.) and can't be bought.
3. **Legendary shard (your pick)**: tap a hero chip, then buy; that hero's shards go up by 1. Without a pick the button stays grey.
4. **Family materials (your pick)**: pick a family; that family material goes up by 3 (see Armory → Materials).
5. Buy a daily item until it says **Sold out**; the counter says how many are left this day / week.
6. **Gladiator title** (Gold tier): after buying it says **Owned**, and the title can be picked in your profile's cosmetics.

## Hero talent trees (part 199, SQL 199)
1. Heroes → open a summoned hero → **🌳 Talents & hidden abilities**. You start with 20 🔮 Insight Scrolls.
2. Three branch tabs; each shows 3 talents and a purple **HIDDEN ABILITY** at the bottom. Learn the first talent: scrolls drop by its cost and "Rank 1 / 5" shows what it adds now.
3. The 2nd talent says "Needs 3 ranks in …" until the branch has 3 ranks (6 for the 3rd, 9 for the ability).
4. "Ranks x / 10" at 1★: at the cap every button greys out with "All 10 ranks used". Ascending adds 4 a star.
5. **From talents** lists the total; while this hero leads, those numbers show up in My Stats (e.g. monster damage, gathering).
6. **Reset (free)** → confirm: all scrolls come back; the next reset costs 200 Gems.
7. Hero Store and Arena Store each sell Insight Scrolls.

## Zombie Golem castle skin (part 200, SQL 200)
1. Decorate → Castle: **Zombie Golem** shows (locked, "Admin gift") with its bonuses: +2% Troop attack owned; +4% attack, +3% defense equipped.
2. Admin panel → give **Zombie Golem (castle)** to yourself (0 days = permanent). Equip it.
3. Realm map: your castle is the golem fortress with a green glow ring; the golem swings and flings zombies on a ~3 s loop with no jump at the loop point.

## Zombie Golem set (part 201, SQL 201)
1. Admin panel → **★ Zombie Golem set (all 4)** to yourself: one mail; Decorate shows the castle, wings, frame and bubble owned.
2. Equip the wings: on the realm map the torn green wings flap behind the castle, smoothly (forward then back, no jump).
3. Equip the frame: your chat portrait sits in the stone-and-skull ring with no black showing in the hole, the crowned skull on top.
4. Equip the bubble and send a short and a long message: the skull corner and the chain tail keep their shape, the middle stretches, and the text sits on the dark stone, readable.

## Teleport landing (part 202, SQL 202)
1. Decorate has a new **Teleport** tab with **Arcane Landing** (everyone has it); its preview replays a blue beam, a flash and rings, and the castle appears at the flash.
2. Teleport (any kind). On your map: a beam of light falls on the spot, flashes, rings spread, and your castle appears at the flash; it plays once.
3. A second phone near the spot sees the same landing when its map next refreshes (within 30 s of the teleport), once.
4. Older app builds: nothing changes (they skip the Teleport tab).

## Meteor Strike landing (part 203, SQL 203)
1. Admin panel → **Meteor Strike (teleport landing)** to yourself; Decorate → Teleport → equip it. The preview replays the meteor over a castle.
2. Teleport: a blazing meteor streaks down onto the spot, a white flash, a ring of fire spreads, and your castle stands in the burning crater as it fades (about 3 s, once).

## March armies (part 204, SQL 204)
1. Send any march: on the realm map a column of knights and spearmen under a blue-and-gold banner walks along the line (not the arrow), with your colour as a ring at their feet; heading left they face left.
2. Decorate → March: each skin's preview shows its army walking.
3. Admin panel → give yourself **Zombie Horde**, **Infernal Legion** or **Royal Vanguard**; equip it and send a march: that army walks instead. Marches already on the road keep the army they set out with.
4. Phantom Riders, Banner Guard and Bone Legion (no art yet) walk as the Standard Host.

## Music and sounds (part 205, app only)
Audio files go in `app/src/main/assets/audio/music/` (castle, realm, war) and `app/src/main/assets/audio/sfx/` (build_done, victory, defeat, march, teleport, summon, collect, notify), as .mp3, .ogg or .wav. A missing file is silent.
1. Settings → **Sound**: Music and Sound effects switches with volume sliders; moving the effects slider plays a coin clink.
2. In the castle the castle theme fades in; open the realm map and it crossfades to the realm theme; while an enemy march is coming, the war theme.
3. Leave the app: the music pauses; come back: it fades back in.
4. Effects: building finished (chime), march sent (horn), Tavern summon (shimmer), daily chest (coins), a new battle report of yours (fanfare or low drum), a castle landing nearby (whoosh and impact).

## Graphics quality (part 206, app only)
1. Settings → **Graphics**: Low / Medium / High with a line on what each does. A low-memory phone (under 3 GB) starts on Low, others on Medium.
2. **Low**: animated castle skins, wings and marching armies stand still (first frame), the map's trees and rocks are gone, and moving armies redraw at 30 fps.
3. **Medium**: as before.
4. **High**: zoom in on castles, armies and the ground: edges are smoother and sharper than Medium.

## Arena / Expedition fix (SQL 207)
1. Heroes → Arena opens (rating, three rivals, your team's power); fight one: the result shows and the rating moves.
2. Heroes → Expedition opens and a stage can be fought.

## Teleport rules (SQL 219)
1. Precise teleport with a low castle (e.g. Castle 1): pick open ground near the Citadel or in another district: it lands. No "needs Castle level" message.
1b. Once realm wars launch, a precise teleport into another district needs a gate your side can pass ("Your side holds no gate into …" when they're sealed or held by others).
2. Water, mountains, another castle or the Black Soil still can't be picked.
3. Random teleport, several times: you always land in the district you were in (also when you're in the capital district).
4. Alliance teleport works as before.

## Oathsworn Bastion (SQL 224)
1. Decorate → Castle: Oathsworn Bastion shows (locked for most lords, "Admin gift").
2. Admin panel → give DECOR "Oathsworn Bastion (castle)" → equip it: on the realm map your castle becomes the animated black fortress with the sword-raising knight, braziers and banners, with a gold glow ring.

## Food Rations (SQL 225)
1. Gem Shop → Boosts: six Food Rations (25% and 50%, for 1, 3 and 7 days); the 1-day ones can also be bought with Honor Coins.
2. Buy "Food Ration 25% (1 day)": the buff strip shows "🍖 -25% upkeep 23:59:…"; tap a resource on the top bar → Food: troop upkeep shows the extra 25% cut and the hourly Food loss drops.
3. Buy another 25% one: its timer grows by a day. Buy a 50% one: the strip shows "🍗 -50% upkeep" instead (only the strongest counts); when it ends, the 25% one is still running.
4. Buy one into the bag (Stock), then use it from My Items: same effect.
5. Stats & Bonuses → Troop upkeep reduction: the "boost" line shows 25 or 50.


## Storehouse Food safe from upkeep (SQL 226)
1. With more upkeep than farm output, your Food drains only down to the Storehouse's safe amount (Storehouse → safe Food), then stops.
2. Below that amount, upkeep takes nothing; farms keep adding Food.
3. The HUD Food counter doesn't tick below the safe amount between refreshes.
## Storehouse Exchange (SQL 227)
1. Storehouse → **⚖ Open Exchange**. The top row shows each open resource and how much is exposed above the Storehouse's safe amount.
2. Pick Give and Receive (the same resource can't be picked twice); the ratio line shows e.g. "8.3 Food : 1 Gold".
3. Slide or tap 25% / 50% / Clean max / Exposed only; the preview shows before fees → fee → you receive, and matches what arrives.
4. Past the daily clean quota the badge turns amber "40% surcharge"; at 250% it's red "Daily limit reached" and Exchange is refused until 00:00 UTC.
5. While an enemy march or rally heads for your castle, a red "Storehouse sealed" banner shows and Exchange is disabled (also refused by the server).

## Quartermaster crates (SQL 228)
1. Storehouse → Open Exchange → **📦 Quartermaster Crates**: up to 5 deal cards and "Next caravan in HH:MM:SS".
2. Buy a deal: the cost leaves your top bar, the crate appears in the Bag, and Stock drops (e.g. 2/3); at 0 it shows Sold out.
3. Slot 4 is locked below Storehouse Lv 5 and slot 5 (gold border, Bargain) below Lv 12.
4. During War Frenzy or with an enemy march incoming, a red banner shows and Buy is disabled.
5. Crate spending counts toward the Transmute tab's daily quota.

## What's still out (SQL 229)
1. Garrison troops at a landmark, then try to teleport: the message ends "Still out: garrison at <landmark> (withdraw it there)."
2. Same with a march out ("a march heading to …"), a rally, or troops reinforcing an ally ("reinforcing Lord … (recall from your Embassy)").
3. Realm migration's "All troops home" check shows the same list.

## Troops at posts in the march log (SQL 230)
1. Garrison a landmark (or reinforce an ally). On the realm map the top-left log shows "⚔ Marches 1 Holding".
2. Open it: "🏰 Garrison: <landmark> • 26.0K  Guarding" (or "🛡 Reinforcing <lord>  Defending") with ↩ Recall.
3. Recall: the troops march home and the row disappears.

## Admin player detail (SQL 231)
1. As an admin, `select admin_player_detail('<lord id>')` (or Oath Command → Players → tap a lord): castle, resources with safe amounts, troops, away posts, shield / Frenzy, last seen.
2. As anyone else: "Admins only."

## Admin edit (SQL 232)
1. Oath Command → Players → a lord → tap any value (resource, troop tier, building level, item, crate, counter, shield): set a new number, or "Take away" for 0.
2. The change shows "before → after" with Undo; Undo puts the old value back.
3. Log & announce shows each edit with before → after.
4. Out-of-range values are refused (Castle 1-25, buildings 0-25, stamina ≤ 1,000, troops ≤ 10M per tier).

## Bug reports (SQL 233)
1. Settings → Report a bug: type what happened (5+ characters), optionally Add screenshot from the gallery, Send → "Thanks! Report #N sent."
2. Oath Command → Reports: the report shows with name, phone, version and the screenshot; reply → the player gets a mail "About your bug report"; mark Fixed / Won't fix.
3. A sixth report in a day is refused.

## Admin Live and Balance (SQL 234)
1. Oath Command → Live: online now / today / this week, newest lords, top power, rallies, dragon and wyrm per realm, "worth a look".
2. Oath Command → Balance: troop table per class and tier (cost, time, power, upkeep), level tables, a lord's economy with what-if sliders.
3. Non-admins: "Admins only."

## Royal Army march skin (SQL 235, Part 242)
1. Decorate → March: "Royal Army" is in the list for every lord; its preview shows a royal knight walking. Equip it.
2. Send a march: on the realm map it walks as the hero in front, 4 rows of 5 small soldiers (knights, archers, horsemen, catapults by the troops sent) and a war rhino at the back.
3. From a second account: the first lord's march shows the same Royal Army; your own march keeps your own skin.
4. Oath Command → Give → Decorations lists "Royal Army march".

## Training battle cries (Part 246, no SQL)
1. Settings → Sound effects on. Open any training hall (Barracks, Archery Range, Stables, Siege Workshop, Mage Spire): a war horn, then the company shouts "Hoo-rah!".
2. Press Train or Quick Train: three shield-bangs and a rising roar.
3. Sound effects off: both are silent.

## Bottom farms: bubbles clear of the bars (Part 245, no SQL)
1. Citadel, zoomed out as far as it goes: tap the lowest farm (and the one beside it). The map slides up so its bubbles sit well above the chat bar and buttons.
2. Close the bubbles: the map settles back to its normal limit.

## Citadel: working cranes, livelier water (Part 244, no SQL)
1. Citadel, quarry district (west side): the two big wooden cranes hoist and lower their loads (the crate on the lower one is the easiest to see).
2. Each built quarry: the stone block on its small crane rises and lowers; the four quarries are out of step with each other.
3. The river: brighter glints with a second set of ripples crossing the first.
4. Panning and zooming stay smooth; tapping a quarry still opens its menu.

## Tap a march, open-order rows (Part 243, no SQL)
1. Send a Royal Army march: the rows stand about twice as far apart as before, the hero clear in front and the war rhino clear behind.
2. Tap your own marching army on the realm map: its march box opens (the same one as tapping its march line at the top left).
3. From a second account, tap that army: a tag shows "[TAG] Name", whether it is an ally or an enemy, and where it is going; User Info opens the profile.
4. Tapping open ground, castles and held squares works as before.

## The war rhino walks (Part 247, no SQL)
1. Send a Royal Army march: the war rhino at the back walks (legs stepping one at a time, head bobbing) instead of gliding as a still picture.
2. It turns to every heading like before; the soldiers in the rows stay still pictures, the hero in front still walks.

## The Royal squad is everyone's march (Part 248, no SQL)
1. With the default Standard Host equipped, send a march: it walks as the Royal squad (hero in front, rows by the troops sent, war rhino at the back).
2. From a second account (also on the default): their marches look the same. Zombie Horde, Infernal Legion and Royal Vanguard still show their own armies.
3. Settings → Graphics → Low: marches still show (one still frame each) and the map stays smooth.

## The march, laid out like the reference (Part 249, no SQL)
1. Send a mixed march (some cavalry, infantry and archers): each kind marches in its own lines across the path, close side by side, with a clear gap before the next kind.
2. The hero leads in front, the war rhino walks well behind the last line and is drawn bigger.
3. A march of one kind: four lines of five, close side by side.

## Heroes level on their own, XP items (SQL 236, Part 251)
1. Run `236_hero_leveling.sql`. Open a hero: the "Lv x / max" line shows the rarity's max (40 or 50), not your Lord level, and "Your Lord level caps this hero" is gone.
2. A hero below max shows "Level bonus: +x% <class> ATK, DEF & HP". Feed it XP Tomes: the level and the bonus go up, and Power rises.
3. Feed a hero past your Lord's level with tomes, and win a monster fight with it leading: it keeps gaining XP above the Lord's level.
4. Hero Store: Greater XP Tomes (3 for 25 badges, daily) and a Royal XP Tome (90 badges, weekly) are on sale. Arena Store: Greater (Silver tier) and Royal (Gold tier).
5. Buy one of each, then use them from the hero screen: 📗 Greater +10,000 XP each, 📕 Royal +100,000 XP each. "Max → Lv N" uses only as many as the hero needs.
6. Kill monsters Lv 11+ or join a boss rally: Greater XP Tomes (and now and then a Royal) show up in the loot log.

## Traps train like troops; crates offered for upgrades (Part 252, no SQL)
1. Citadel: tap the Castle Wall, then "Open the Trap Workshop" (or tap the Wall's Traps bubble). A full screen like the Training Hall opens: the trap on the dais, its stat banner, tiers I-IV along the bottom, the two traps of a tier as tabs on top.
2. Locked tiers are grey with a padlock and say which Wall / Workshop levels they need.
3. Move the slider, use − / + / ⇈ (most you can afford): the cost grid and Build time follow; the batch never goes past the wall's free room.
4. Build: the screen switches to a timer with Speed Up, and the Wall shows a "Building… N" bubble with the countdown. When it runs out the bubble says "Tap to collect"; Collect sets the traps on the wall.
5. Build + Speed Up: the traps are finished at once with speed-ups (or as far as your speed-ups go).
6. Short of a resource but crates in the bag cover it: the "Open crates from your bag?" box asks first; Open & continue builds them, Cancel opens nothing.
7. Upgrades: with too little loose resources but enough crates, the city's upgrade arrow shows, and Upgrade (drawer or upgrade page) asks "Open crates from your bag?" before any crate is opened. Cancel leaves the bag untouched.
8. Broken traps: the Workshop shows a Repair line with its cost; tapping it starts the repair.

## Story to the end game (Part 253, SQL 237)
1. Quests → Main Quests: the chapter page shows "CHAPTER N / 30" and a short story in italics under the title (every chapter, old and new).
2. A lord who had finished chapter 15 now sees Chapter 16 "Embers of the Order" (Castle 19, Lord 26, Campaign stage 33, Hospital 10) instead of "Every chapter is complete".
3. New quest types show and their Go buttons work: Reach Lord Lv N (Talents), Clear Campaign stage N (Campaign), Learn N research levels (Research), Raise N heroes to N★ (Heroes), Forge Legendary / Sovereign gear.
4. Claim chapter 18: 20 Legendary shards, a 7-day Training Boost and 3,000 Gems arrive.
5. Campaign: "N / 60 stages conquered"; past The Obsidian King come six new acts (The Traitors' Road ... The Usurper's Court) ending at The Lord Chancellor.

## Lord level badge (Part 254)
- [ ] Lord level under the avatar shows in full (e.g. "Lv 25") on a dark pill, easy to read, with the blue XP line along its foot
