package com.example.data

/**
 * Part 220: the Statue of Oath's Strategy Center, a guide to how The Final Oath works. Plain text only, written
 * from the game's own rules (building descriptions, troop counters, teleport and district rules), so keep it in
 * step when those change.
 */
object OathGuide {
    data class Entry(val title: String, val body: String)
    data class Topic(val key: String, val icon: String, val title: String, val blurb: String, val entries: List<Entry>)

    val TOPICS: List<Topic> = listOf(
        Topic(
            "START", "🏰", "First Steps", "Resources, building and your Castle",
            listOf(
                Entry("The four resources",
                    "Food, Timber, Stone and Gold pay for everything. Farms, Sawmills, Quarries and Gold Mines stand in the " +
                        "districts outside your walls; tap a full building to collect. More plots for each open at Castle 10, 15 and 20."),
                Entry("Your Castle comes first",
                    "No building can be higher than your Castle, and the Castle sets your march size and how many heroes can " +
                        "lead. Every Castle level needs the City Wall one level below it, so raise them together."),
                Entry("Never let a builder rest",
                    "Keep something upgrading at all times. Long timers are where alliance help pays off: ask for help on " +
                        "every build and research, and your Embassy level decides how many helps each timer can take."),
                Entry("Protect what you have",
                    "The Storehouse hides part of each resource from raiders. Spend before you log off, and keep a Peace " +
                        "Shield up when you'll be away: shields stack, up to 30 days.")
            )
        ),
        Topic(
            "TROOPS", "⚔️", "Troops & Counters", "Who beats whom, and where they stand",
            listOf(
                Entry("The battle line",
                    "Armies form up in rows: Infantry in front (row 1), then Cavalry (2), Mages (3), Ranged (4) and Siege at " +
                        "the back (5). A good army has a strong front so the back rows can work."),
                Entry("Infantry", "The front line. Strong against Cavalry, weak to Mages."),
                Entry("Cavalry",
                    "Charges the flank: a quarter of each hit lands on the enemy's Mages or Ranged. Strong against Mages and " +
                        "Ranged, weak to Ranged and Infantry."),
                Entry("Mages",
                    "Ignore part of the enemy's defence and splash onto the rank behind. Strong against Infantry, weak to " +
                        "Ranged, Cavalry and Siege."),
                Entry("Ranged", "Shoot the enemy's front stack. Strong against Cavalry and Mages, weak to Cavalry and Siege."),
                Entry("Siege",
                    "Fire every other round at double strength and break walls; they hit traps first. Unlock at Siege " +
                        "Workshop level 2."),
                Entry("Training faster",
                    "Each training hall trains its own class, a little faster and in bigger batches as it levels. The Drill " +
                        "Grounds make every hall's batches bigger still.")
            )
        ),
        Topic(
            "HEROES", "🛡", "Heroes", "Leaders, stars, talents and the Arena",
            listOf(
                Entry("Summoning", "Summon heroes in the Tavern. Extra copies become shards that raise a hero's stars."),
                Entry("Leading marches",
                    "Every march can be led by heroes; their skills and passives boost the troops they lead. Your Castle " +
                        "level decides how many can lead at once."),
                Entry("Talents",
                    "Each hero has their own talent tree, trained with Insight Scrolls: battle effects, big stat boosts and " +
                        "economy perks, with a hidden ability at the end. More stars allow more ranks."),
                Entry("Hero Store", "Spend Hero Badges on medals, tomes, Tavern keys and rotating daily deals."),
                Entry("Arena & Expedition",
                    "Fight other players' hero teams in the Arena for rating, coins and a weekly prize, and push through the " +
                        "Expedition's stages for its idle chest.")
            )
        ),
        Topic(
            "BATTLE", "🔥", "War & Sieges", "Scouting, attacking and staying alive",
            listOf(
                Entry("Scout first",
                    "Your Watchtower sends scouts. A higher tower reveals more of the enemy and guards you against theirs. " +
                        "Never attack blind."),
                Entry("Wounded, not dead",
                    "Troops that fall are carried to the Field Hospital wounded, up to its beds; heal them to fight again. " +
                        "Past the beds, they die. Keep your hospital big."),
                Entry("Walls and fire",
                    "A lost castle battle sets your wall burning. Your Wall's HP and traps hold the line, so repair it and " +
                        "keep it levelled."),
                Entry("Rallies",
                    "Join forces with your alliance to hit a target together. The Hall of War sets how many troops your " +
                        "rallies can hold."),
                Entry("Gear", "The Blacksmith Forge smiths your lord's six pieces of gear. Better gear, stronger troops.")
            )
        ),
        Topic(
            "REALM", "🗺", "The Realm", "Districts, gates, teleports and the wild",
            listOf(
                Entry("Districts",
                    "The realm is split into four outer districts (Northwatch, Frostcrag, Duskmarsh and Sunspire) around " +
                        "the Crownlands in the middle, with walls along every border. The Citadel and its Black Soil sit at the " +
                        "heart; nobody can settle on the Black Soil."),
                Entry("Gates",
                    "Gates are the only ways between districts. Once realm wars begin, your side can only pass the gates it holds."),
                Entry("Teleports",
                    "A precise teleport lands you on any open square you pick; the only limit is the gates during realm " +
                        "wars. A random teleport always keeps you in your district. An alliance teleport takes you near your " +
                        "alliance's stronghold or leader. Bring every march home first."),
                Entry("Monsters, bosses and tiles",
                    "Hunt monsters for loot and gather from resource tiles; both are spread through every district at all " +
                        "levels. The Red Dragon lands in each realm; when it falls or flees, another arrives two hours later."),
                Entry("Storehouses",
                    "Each district (and the Crownlands) has a Storehouse. The alliance that holds it is paid straight into " +
                        "its Stronghold Treasury every few minutes."),
                Entry("Keeping your castle hidden",
                    "From far away the map only marks your castle and your alliance's. Other castles show up when you zoom in.")
            )
        ),
        Topic(
            "ALLIANCE", "🤝", "Alliances", "Help, strongholds and war",
            listOf(
                Entry("Why join", "Alliance help speeds every timer, rallies beat what no one can alone, and territory is held together."),
                Entry("Strongholds & territory",
                    "Build strongholds to claim land. Your alliance's territory and storehouses feed its treasury."),
                Entry("Reinforcing",
                    "Send troops to defend an ally's castle; your Embassy sets how many reinforcements yours can host."),
                Entry("Auto-rally", "Turn on auto-rally to answer your alliance's rallies with a share of the troops at home."),
                Entry("Realm Wars", "When realm wars launch, realms fight each other through the Rift Gates.")
            )
        ),
        Topic(
            "LOOK", "✨", "Looks & Settings", "Decorate your castle and tune the game",
            listOf(
                Entry("Decorate",
                    "Tap your Castle, then Decorate: skins, frames, march armies, wings, chat bubbles and teleport landings. " +
                        "Some are gifts only."),
                Entry("Graphics",
                    "Settings → Graphics: Low for older phones and longer battery, Medium for animated castles and drifting " +
                        "clouds, High for the sharpest ground, sun rays and shadows."),
                Entry("Sound", "Settings → Sound: music and effect volumes, each on its own.")
            )
        )
    )

    /** Entries whose title or text mention every word of [query] (case ignored); empty query = none. */
    fun search(query: String): List<Pair<Topic, Entry>> {
        val words = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return emptyList()
        return TOPICS.flatMap { t -> t.entries.map { t to it } }.filter { (_, e) ->
            val text = (e.title + " " + e.body).lowercase()
            words.all { it in text }
        }
    }
}
