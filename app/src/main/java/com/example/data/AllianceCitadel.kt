package com.example.data

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull

/** The six Alliance Citadel buildings (part 141), in the order they open. */
enum class CitadelKind(val key: String, val title: String, val icon: String, val res: String?, val blurb: String) {
    GRANARY("GRANARY", "Grand Granary", "🌾", "food", "Jobs fill the Treasury with Food. Every member: +1% Food production per level."),
    QUARRY("QUARRY", "Quarry Works", "⛏", "stone", "Jobs fill the Treasury with Stone. Every member: +1% Stone production per level."),
    MINT("MINT", "Royal Mint", "🪙", "gold", "Jobs fill the Treasury with Gold. Every member: +1% Gold production per level."),
    LUMBER("LUMBER", "Lumber Hall", "🪵", "timber", "Jobs fill the Treasury with Wood. Every member: +1% Wood production per level."),
    DRILL("DRILL", "Drill Yard", "⚔", "xp", "Jobs train the worker: Lord XP instead of Treasury resources. Every member: +1% training speed per level."),
    SCOUTS("SCOUTS", "Scouts' Lodge", "🔭", null, "Jobs pay Pearls and boxes only.");

    companion object {
        fun of(key: String): CitadelKind? = entries.firstOrNull { it.key == key }
    }
}

/** What a job pays (cf_cit_pay). [box] 0 none, 1 Wooden, 2 Iron, 3 Gold. [share] how much of the troop cap was filled. */
data class CitadelPay(val res: String?, val amount: Long, val pearls: Long, val box: Int, val share: Double)

data class CitadelBuilding(
    val kind: CitadelKind,
    val unlock: Int,
    val open: Boolean,
    val level: Int,
    val effective: Int,
    val powerCap: Long,
    val pay: Map<Int, CitadelPay>,
    val buffPct: Int,
    val workers: Int
)

data class CitadelUpgrade(
    val id: String,
    val target: String,              // STRONGHOLD or a CitadelKind key
    val toLevel: Int,
    val cost: Map<String, Long>,
    val status: String,              // PENDING or BUILDING
    val finishesMs: Long?,
    val by: String
)

data class CitadelReward(val pearls: Long, val xp: Long, val box: Int, val boxName: String, val items: List<LootDrop>,
                         val firstBonus: Boolean, val capped: Boolean)

data class CitadelJob(
    val id: String,
    val kind: CitadelKind,
    val hours: Int,
    val troopPower: Long,
    val startedMs: Long,
    val endsMs: Long,
    val status: String,              // RUNNING or DONE
    val worked: Double,
    val treasury: Map<String, Long>,
    val reward: CitadelReward?,
    val expected: CitadelPay
) {
    val running: Boolean get() = status == "RUNNING"
}

data class CitadelWorker(val name: String, val total: Long)
data class CitadelActivity(val name: String, val kind: CitadelKind?, val hours: Int, val atMs: Long)

data class CitadelState(
    val hasStronghold: Boolean = false,
    val level: Int = 0,
    val maxLevel: Int = 5,
    val underSiege: Boolean = false,
    val isOfficer: Boolean = false,
    val treasury: Map<String, Long> = emptyMap(),
    val preferred: CitadelKind? = null,
    val pearls: Long = 0,
    val pearlsToday: Long = 0,
    val pearlsCap: Long = 250,
    val jobSlots: Int = 2,
    val canWorkAtMs: Long? = null,
    val troopPowerHome: Long = 0,
    val buildings: List<CitadelBuilding> = emptyList(),
    val upgrades: List<CitadelUpgrade> = emptyList(),
    val myJobs: List<CitadelJob> = emptyList(),
    val topWorkers: List<CitadelWorker> = emptyList(),
    val activity: List<CitadelActivity> = emptyList()
) {
    val running: List<CitadelJob> get() = myJobs.filter { it.running }
    val finished: List<CitadelJob> get() = myJobs.filter { !it.running }
    val freeSlots: Int get() = (jobSlots - running.size).coerceAtLeast(0)
    val building: CitadelUpgrade? get() = upgrades.firstOrNull { it.status == "BUILDING" }
    fun building(kind: CitadelKind): CitadelBuilding? = buildings.firstOrNull { it.kind == kind }
}

object AllianceCitadel {
    val RESOURCES = listOf("food", "timber", "stone", "gold")
    val HOURS = listOf(1, 4, 8)

    /** Stronghold upgrade costs (cf_sh_cost), so the panel can show what the next level needs. */
    fun strongholdCost(level: Int): Map<String, Long> = when (level) {
        2 -> mapOf("food" to 300_000L, "stone" to 300_000L)
        3 -> mapOf("food" to 600_000L, "stone" to 800_000L, "gold" to 200_000L)
        4 -> mapOf("food" to 1_500_000L, "timber" to 1_000_000L, "stone" to 2_000_000L, "gold" to 500_000L)
        5 -> mapOf("food" to 3_000_000L, "timber" to 2_000_000L, "stone" to 4_000_000L, "gold" to 1_000_000L)
        else -> emptyMap()
    }

    /** A building level costs a fifth of the same stronghold level (cf_cit_cost). */
    fun buildingCost(level: Int): Map<String, Long> = strongholdCost(level).mapValues { Math.round(it.value * 0.2) }

    /** Hours to build (cf_cit_secs): stronghold 4 / 8 / 16 / 24, buildings half that. */
    fun buildHours(target: String, level: Int): Int {
        val h = when (level) { 2 -> 4; 3 -> 8; 4 -> 16; 5 -> 24; else -> 0 }
        return if (target == "STRONGHOLD") h else h / 2
    }

    fun resName(res: String?): String = when (res) {
        "food" -> "Food"; "timber" -> "Wood"; "stone" -> "Stone"; "gold" -> "Gold"; "xp" -> "Lord XP"; else -> ""
    }
    fun resIcon(res: String?): String = when (res) {
        "food" -> "🌾"; "timber" -> "🪵"; "stone" -> "🪨"; "gold" -> "🪙"; "xp" -> "✨"; else -> ""
    }
    fun boxName(tier: Int): String = when (tier) { 1 -> "Wooden box"; 2 -> "Iron box"; 3 -> "Gold box"; else -> "" }
    fun targetName(target: String): String =
        if (target == "STRONGHOLD") "Stronghold" else CitadelKind.of(target)?.title ?: target

    /** What the Treasury still lacks for [cost], by resource (only the short ones). */
    fun missing(cost: Map<String, Long>, treasury: Map<String, Long>): Map<String, Long> =
        cost.mapNotNull { (k, v) -> (v - (treasury[k] ?: 0L)).takeIf { it > 0 }?.let { k to it } }.toMap()

    /** 0..1: how much of [cost] the Treasury already holds, counting each resource up to what it needs. */
    fun progress(cost: Map<String, Long>, treasury: Map<String, Long>): Float {
        val total = cost.values.sum()
        if (total <= 0L) return 1f
        val have = cost.entries.sumOf { (k, v) -> minOf(v, treasury[k] ?: 0L) }
        return (have.toFloat() / total).coerceIn(0f, 1f)
    }

    fun canAfford(cost: Map<String, Long>, treasury: Map<String, Long>): Boolean = missing(cost, treasury).isEmpty()

    /** Share of a building's troop cap that an army fills (the server caps pay at 1.0). */
    fun share(power: Long, cap: Long): Double = if (cap <= 0) 0.0 else (power.toDouble() / cap).coerceIn(0.0, 1.0)

    /** Scale a full-load [pay] to the troops actually sent. */
    fun scaled(pay: CitadelPay, share: Double): CitadelPay =
        pay.copy(amount = Math.round(pay.amount * share), pearls = Math.round(pay.pearls * share), share = share)

    /** The army to send so a job is just full: everything at home if that is below the cap. */
    fun fillTo(home: Army, cap: Long): Army {
        val p = home.power
        return if (p <= 0 || p <= cap) home else home.scaled((cap.toDouble() / p).toFloat())
    }

    // ------------------------------------------------------------ parsing
    private fun JsonElement?.str(): String = (this as? JsonPrimitive)?.takeUnless { it is JsonNull }?.contentOrNull.orEmpty()
    private fun JsonElement?.num(): Double = (this as? JsonPrimitive)?.doubleOrNull ?: 0.0
    private fun JsonElement?.bool(): Boolean = (this as? JsonPrimitive)?.booleanOrNull ?: false
    private fun JsonElement?.obj(): JsonObject? = this as? JsonObject
    private fun JsonElement?.arr(): List<JsonElement> = (this as? JsonArray).orEmpty()
    private fun JsonElement?.ms(): Long? = str().takeIf { it.isNotBlank() }?.toEpochMs()?.takeIf { it > 0 }
    private fun JsonElement?.resMap(): Map<String, Long> =
        obj()?.mapNotNull { (k, v) -> if (k in RESOURCES) k to v.num().toLong() else null }?.toMap().orEmpty()

    fun parsePay(e: JsonElement?): CitadelPay {
        val o = e.obj() ?: return CitadelPay(null, 0, 0, 0, 0.0)
        return CitadelPay(o["res"].str().ifBlank { null }, o["amount"].num().toLong(), o["pearls"].num().toLong(),
            o["box"].num().toInt(), o["share"].num())
    }

    private fun parseReward(e: JsonElement?): CitadelReward? {
        val o = e.obj() ?: return null
        return CitadelReward(o["pearls"].num().toLong(), o["xp"].num().toLong(), o["box"].num().toInt(), o["box_name"].str(),
            Loot.parseDrops(o["loot"].obj()?.get("items")), o["first_bonus"].bool(), o["capped"].bool())
    }

    fun parse(o: JsonObject): CitadelState = CitadelState(
        hasStronghold = o["has_stronghold"].bool(),
        level = o["level"].num().toInt(),
        maxLevel = o["max_level"].num().toInt().takeIf { it > 0 } ?: 5,
        underSiege = o["under_siege"].bool(),
        isOfficer = o["is_officer"].bool(),
        treasury = o["treasury"].resMap(),
        preferred = CitadelKind.of(o["preferred"].str()),
        pearls = o["pearls"].num().toLong(),
        pearlsToday = o["pearls_today"].num().toLong(),
        pearlsCap = o["pearls_cap"].num().toLong(),
        jobSlots = o["job_slots"].num().toInt().takeIf { it > 0 } ?: 2,
        canWorkAtMs = o["can_work_at"].ms(),
        troopPowerHome = o["troop_power_home"].num().toLong(),
        buildings = o["buildings"].arr().mapNotNull { el ->
            val b = el.obj() ?: return@mapNotNull null
            val kind = CitadelKind.of(b["kind"].str()) ?: return@mapNotNull null
            CitadelBuilding(kind, b["unlock"].num().toInt(), b["open"].bool(), b["level"].num().toInt(), b["effective"].num().toInt(),
                b["power_cap"].num().toLong(), b["pay"].obj()?.mapNotNull { (h, p) -> h.toIntOrNull()?.let { it to parsePay(p) } }?.toMap().orEmpty(),
                b["buff_pct"].num().toInt(), b["workers"].num().toInt())
        },
        upgrades = o["upgrades"].arr().mapNotNull { el ->
            val u = el.obj() ?: return@mapNotNull null
            CitadelUpgrade(u["id"].str(), u["target"].str(), u["to_level"].num().toInt(), u["cost"].resMap(), u["status"].str(),
                u["finishes_at"].ms(), u["by"].str())
        },
        myJobs = o["my_jobs"].arr().mapNotNull { el ->
            val j = el.obj() ?: return@mapNotNull null
            val kind = CitadelKind.of(j["kind"].str()) ?: return@mapNotNull null
            CitadelJob(j["id"].str(), kind, j["hours"].num().toInt(), j["troop_power"].num().toLong(), j["started_at"].ms() ?: 0L,
                j["ends_at"].ms() ?: 0L, j["status"].str(), j["worked"].num(), j["treasury"].resMap(), parseReward(j["reward"]),
                parsePay(j["expected"]))
        },
        topWorkers = o["top_workers"].arr().mapNotNull { el -> el.obj()?.let { CitadelWorker(it["name"].str(), it["total"].num().toLong()) } },
        activity = o["activity"].arr().mapNotNull { el ->
            el.obj()?.let { CitadelActivity(it["name"].str(), CitadelKind.of(it["kind"].str()), it["hours"].num().toInt(), it["at"].ms() ?: 0L) }
        }
    )
}
