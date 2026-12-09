package com.example.data

/**
 * Alliance Gifts (server table alliance_chests, part 57): when your alliance's rally kills a rally boss,
 * every member gets one gift. The boss sets the tier; contents mirror cf_chest_row. Since part 79 the
 * resources arrive as resource crates in your bag.
 */
object AllianceGifts {
    data class Tier(val name: String, val boss: String, val food: Long, val wood: Long, val stone: Long, val gold: Long,
                    val speedups: String, val material: String)

    val TIERS = listOf(
        Tier("Bronze", "Dreadfang Alpha", 15_000, 15_000, 0, 0, "1× 5m", ""),
        Tier("Iron", "Cursed Warlord", 40_000, 40_000, 10_000, 0, "1× 15m", "1 Common material"),
        Tier("Silver", "Abyssal Wyrm", 100_000, 100_000, 30_000, 5_000, "2× 15m", "1 Rare material"),
        Tier("Gold", "Runebound Colossus", 250_000, 250_000, 80_000, 15_000, "1× 60m", "1 Epic material"),
        Tier("Sovereign", "Sovereign Behemoth", 600_000, 600_000, 200_000, 40_000, "2× 60m", "1 Legendary material")
    )

    /** One-line contents, e.g. "40K Food · 40K Wood · 10K Stone · 1× 15m speed-up · 1 Common material". */
    fun contents(t: Tier): String = buildList {
        add("${formatCompact(t.food)} Food"); add("${formatCompact(t.wood)} Wood")
        if (t.stone > 0) add("${formatCompact(t.stone)} Stone")
        if (t.gold > 0) add("${formatCompact(t.gold)} Gold")
        add("${t.speedups} speed-up" + if (t.speedups.startsWith("1×")) "" else "s")
        if (t.material.isNotBlank()) add(t.material)
    }.joinToString(" · ")

    fun label(n: Long): String = "$n Alliance Gift" + if (n == 1L) "" else "s"
}
