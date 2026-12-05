package com.example.data

import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Part 155: estate production and bonus stats. Every number comes from the server (my_economy, my_bonus_stats), which
 * reads the same functions the resource tick and battles use, so the overview can never disagree with the game.
 */

/** Where a bonus comes from, in the order the screens list them. */
enum class StatSource(val key: String, val label: String, val upgrade: String?) {
    RESEARCH("research", "Academy research", "Academy"),
    TALENTS("talents", "Lord talents", "Talents"),
    GEAR("gear", "Lord gear", "Forge"),
    VIP("vip", "VIP privileges", "VIP"),
    ALLIANCE("alliance", "Alliance tech & territory", "Alliance"),
    HEROES("heroes", "Heroes", "Heroes"),
    TITLE("title", "Titles & decorations", "Decorate"),
    LOOKS("looks", "Castle skin", "Decorate"),
    BOOST("boost", "Boosts & skills", "Items"),
    BUILDINGS("buildings", "Buildings", null),
    LORD("lord", "Lord level", null),
    OTHER("other", "Other", null);

    companion object {
        fun of(key: String): StatSource = entries.firstOrNull { it.key == key } ?: OTHER
    }
}

data class ResourceProduction(
    val res: ResourceType,
    val works: Boolean,
    val unlockKeep: Int,
    val plots: List<Int>,
    val base: Long,
    val bonusPct: Double,
    val parts: Map<StatSource, Double>,
    val bonus: Long,
    val gross: Long,
    val upkeep: Long,
    val net: Long,
    val stock: Long,
    val protectedAmount: Long,
    val safeCap: Long,
    val lootable: Long,
    val raidTakes: Long,
    val sinceMs: Long
) {
    /** "2 Farms (Lv 18–22)". */
    fun plotsText(name: String): String = when {
        plots.isEmpty() -> "No $name yet"
        plots.size == 1 -> "1 $name (Lv ${plots[0]})"
        else -> "${plots.size} ${name}s (Lv ${plots.min()}–${plots.max()})"
    }
}

data class Economy(
    val resources: List<ResourceProduction>,
    val upkeepRaw: Long,
    val upkeepCutPct: Double,
    val upkeep: Long,
    val boostUntilMs: Long,
    val boostPct: Int,
    val inTurf: Boolean,
    val storeHours: Int,
    val raidPct: Int
) {
    fun of(res: ResourceType): ResourceProduction? = resources.firstOrNull { it.res == res }
    /** Hourly rate the HUD counts up with: gross, and Food after upkeep. */
    fun hudRates(): Map<ResourceType, Long> = resources.associate { it.res to it.net }
}

data class StatRow(val key: String, val label: String, val total: Double, val unit: String, val parts: Map<StatSource, Double>)
data class StatGroup(val key: String, val title: String, val stats: List<StatRow>)
data class BonusStats(val groups: List<StatGroup>, val vip: Int)

object EconomyFormat {
    /** +145.5% / -8% / +0%. */
    fun pct(v: Double): String {
        val r = Math.round(v * 10) / 10.0
        val s = if (r == Math.floor(r)) "%.0f".format(r) else "%.1f".format(r)
        return (if (r >= 0) "+" else "") + s + "%"
    }
    /** 1,245,000 with a sign when asked. */
    fun full(v: Long, sign: Boolean = false): String = (if (sign && v > 0) "+" else "") + "%,d".format(v)
}

object Economies {
    private fun JsonElement?.str(): String? = (this as? JsonPrimitive)?.takeUnless { it is JsonNull }?.content
    private fun JsonElement?.num(): Double = str()?.toDoubleOrNull() ?: 0.0

    private fun parts(o: JsonElement?): Map<StatSource, Double> = (o as? JsonObject).orEmpty()
        .map { (k, v) -> StatSource.of(k) to v.num() }
        .groupBy({ it.first }, { it.second }).mapValues { it.value.sum() }
        .toSortedMap(compareBy { it.ordinal })

    private fun resOf(s: String?): ResourceType? = when (s) {
        "food" -> ResourceType.FOOD; "timber" -> ResourceType.TIMBER; "stone" -> ResourceType.STONE; "gold" -> ResourceType.GOLD; else -> null
    }

    fun parseEconomy(o: JsonObject): Economy = Economy(
        resources = (o["resources"] as? JsonArray).orEmpty().mapNotNull { el ->
            val r = el as? JsonObject ?: return@mapNotNull null
            val res = resOf(r["res"].str()) ?: return@mapNotNull null
            ResourceProduction(
                res = res, works = r["works"].str() == "true", unlockKeep = r["unlock_keep"].num().toInt(),
                plots = (r["plots"] as? JsonArray).orEmpty().map { it.num().toInt() },
                base = r["base"].num().toLong(), bonusPct = r["bonus_pct"].num(), parts = parts(r["parts"]),
                bonus = r["bonus"].num().toLong(), gross = r["gross"].num().toLong(), upkeep = r["upkeep"].num().toLong(),
                net = r["net"].num().toLong(), stock = r["stock"].num().toLong(), protectedAmount = r["protected"].num().toLong(),
                safeCap = r["safe_cap"].num().toLong(), lootable = r["lootable"].num().toLong(), raidTakes = r["raid_takes"].num().toLong(),
                sinceMs = r["since"].str().toEpochMs()
            )
        },
        upkeepRaw = o["upkeep_raw"].num().toLong(), upkeepCutPct = o["upkeep_cut"].num(), upkeep = o["upkeep"].num().toLong(),
        boostUntilMs = o["boost_until"].str().toEpochMs(), boostPct = o["boost_pct"].num().toInt(), inTurf = o["in_turf"].str() == "true",
        storeHours = o["store_hours"].num().toInt().takeIf { it > 0 } ?: 10, raidPct = o["raid_pct"].num().toInt().takeIf { it > 0 } ?: 30
    )

    fun parseStats(o: JsonObject): BonusStats = BonusStats(
        groups = (o["groups"] as? JsonArray).orEmpty().mapNotNull { gEl ->
            val g = gEl as? JsonObject ?: return@mapNotNull null
            StatGroup(g["key"].str().orEmpty(), g["title"].str().orEmpty(), (g["stats"] as? JsonArray).orEmpty().mapNotNull { sEl ->
                val s = sEl as? JsonObject ?: return@mapNotNull null
                StatRow(s["key"].str().orEmpty(), s["label"].str().orEmpty(), s["total"].num(), s["unit"].str() ?: "%", parts(s["parts"]))
            })
        },
        vip = o["vip"].num().toInt()
    )
}

/** The latest economy, shared by the HUD, the overview and the upgrade screens (refreshed by the view model). */
object EconomyStore {
    internal val state = MutableStateFlow<Economy?>(null)
    val economy: StateFlow<Economy?> = state
}

class EconomyRepository {
    private val client get() = SupabaseProvider.client

    suspend fun economy(): Result<Economy> = supabaseResult {
        Economies.parseEconomy(client.postgrest.rpc("my_economy").decodeAs<JsonObject>())
    }

    suspend fun bonusStats(): Result<BonusStats> = supabaseResult {
        Economies.parseStats(client.postgrest.rpc("my_bonus_stats").decodeAs<JsonObject>())
    }
}
