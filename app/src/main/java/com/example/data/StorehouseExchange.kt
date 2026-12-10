package com.example.data

import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Storehouse Exchange, phase 1 (SQL 227): turn one open resource into another.
 * Weights follow the gathering rates: Food 1, Wood 1, Stone 20/9, Gold 25/3 (Food-equivalent value).
 * Fee by Storehouse level (30% at Lv 1 to 15% at Lv 25) up to the daily clean quota, then 40% up to 250% of it,
 * then refused until 00:00 UTC. Locked while a hostile march or rally is on its way.
 */
object Exchange {
    fun weight(r: ResourceType): Double = when (r) {
        ResourceType.FOOD, ResourceType.TIMBER -> 1.0
        ResourceType.STONE -> 20.0 / 9.0
        ResourceType.GOLD -> 25.0 / 3.0
    }

    const val SURCHARGE_BPS = 4000
    const val HARD_CAP_MULT = 2.5

    /** Mirrors cf_exchange_net: net Food-equivalent value after fees, or null past the 250% cap. */
    fun netValue(used: Long, value: Double, quota: Long, baseBps: Int): Double? {
        if (used + value > quota * HARD_CAP_MULT) return null
        val clean = (minOf(used + value, quota.toDouble()) - used).coerceAtLeast(0.0)
        val over = (used + value - maxOf(used.toDouble(), quota.toDouble())).coerceAtLeast(0.0)
        return clean * (1 - baseBps / 10000.0) + over * (1 - SURCHARGE_BPS / 10000.0)
    }

    data class Preview(val value: Double, val net: Double, val output: Long, val feePct: Double, val surcharged: Boolean)

    /** What the server will give for [amount] of [src] turned into [dst]; null when over today's cap. */
    fun preview(st: ExchangeState, src: ResourceType, dst: ResourceType, amount: Long): Preview? {
        if (amount <= 0 || src == dst) return Preview(0.0, 0.0, 0L, st.baseTaxBps / 100.0, false)
        val value = amount * weight(src)
        val net = netValue(st.quotaUsed, value, st.quotaMax, st.baseTaxBps) ?: return null
        return Preview(value, net, kotlin.math.floor(net / weight(dst) + 1e-9).toLong(),
            if (value > 0) (1 - net / value) * 100 else 0.0, st.quotaUsed + value > st.quotaMax)
    }

    /** Most of [src] that still fits under today's 250% cap (whole units). */
    fun maxByCap(st: ExchangeState, src: ResourceType): Long =
        kotlin.math.floor(((st.hardCap - st.quotaUsed).coerceAtLeast(0L)) / weight(src) + 1e-9).toLong()

    /** Most of [src] that stays inside the clean quota (base fee only). */
    fun maxClean(st: ExchangeState, src: ResourceType): Long =
        kotlin.math.floor(((st.quotaMax - st.quotaUsed).coerceAtLeast(0L)) / weight(src) + 1e-9).toLong()

    /** "1 Gold : 8.3 Food"-style ratio badge. */
    fun ratio(src: ResourceType, dst: ResourceType): String {
        val r = weight(dst) / weight(src)
        return if (r >= 1) "${fmt(r)} ${n(src)} : 1 ${n(dst)}" else "1 ${n(src)} : ${fmt(1 / r)} ${n(dst)}"
    }

    private fun n(r: ResourceType) = if (r == ResourceType.TIMBER) "Wood" else r.displayName

    private fun fmt(d: Double): String = if (kotlin.math.abs(d - Math.round(d)) < 0.05) "${Math.round(d)}" else String.format("%.1f", d)

    /** Server errors start with a code ("INCOMING_ATTACK_LOCKOUT: ..."); players see the sentence. */
    fun cleanError(msg: String?): String =
        msg.orEmpty().replaceFirst(Regex("^[A-Z_]+: "), "").ifBlank { "Exchange failed." }
}

data class ExchangeState(
    val storehouseLevel: Int = 1,
    val baseTaxBps: Int = 3000,
    val quotaUsed: Long = 0L,
    val quotaMax: Long = 250_000L,
    val hardCap: Long = 625_000L,
    val resetsAtMs: Long = 0L,
    val lockedIncoming: Boolean = false,
    val safe: Map<ResourceType, Long> = emptyMap()
) {
    companion object {
        fun parse(o: JsonObject): ExchangeState {
            fun l(k: String) = (o[k] as? JsonPrimitive)?.longOrNull ?: 0L
            val s = o["safe"] as? JsonObject
            return ExchangeState(
                storehouseLevel = l("storehouse_level").toInt().coerceAtLeast(1),
                baseTaxBps = l("base_tax_bps").toInt(),
                quotaUsed = l("quota_used"), quotaMax = l("quota_max"), hardCap = l("hard_cap"),
                resetsAtMs = (o["resets_at"] as? JsonPrimitive)?.contentOrNull.toEpochMs(),
                lockedIncoming = (o["locked_incoming"] as? JsonPrimitive)?.booleanOrNull == true,
                safe = ResourceType.entries.associateWith { r -> (s?.get(r.name.lowercase()) as? JsonPrimitive)?.longOrNull ?: 0L }
            )
        }
    }
}

/** Part 228: one Quartermaster deal for this 6-hour window. */
data class CrateDeal(
    val slot: Int, val unlockLevel: Int, val locked: Boolean, val cost: Map<ResourceType, Long>,
    val rewardRes: ResourceType, val rewardSize: Long, val feePct: Int, val stock: Int, val left: Int
) {
    val title: String get() = when (slot) { 1, 2 -> "Cross-Resource Crate"; 3, 4 -> "Dual Bundle"; else -> "Quartermaster Bargain" }
}

data class CrateShop(val slots: List<CrateDeal> = emptyList(), val nextAtMs: Long = 0L, val lockedIncoming: Boolean = false, val frenzyUntilMs: Long = 0L) {
    companion object {
        private fun res(k: String) = when (k.lowercase()) { "food" -> ResourceType.FOOD; "timber" -> ResourceType.TIMBER; "stone" -> ResourceType.STONE; else -> ResourceType.GOLD }
        fun parse(o: JsonObject): CrateShop {
            fun JsonObject.l(k: String) = (this[k] as? JsonPrimitive)?.longOrNull ?: 0L
            val slots = (o["slots"] as? kotlinx.serialization.json.JsonArray).orEmpty().mapNotNull { it as? JsonObject }.map { d ->
                CrateDeal(
                    slot = d.l("slot").toInt(), unlockLevel = d.l("unlock").toInt(),
                    locked = (d["locked"] as? JsonPrimitive)?.booleanOrNull == true,
                    cost = (d["cost"] as? JsonObject).orEmpty().map { (k, v) -> res(k) to ((v as? JsonPrimitive)?.longOrNull ?: 0L) }.toMap(),
                    rewardRes = res((d["reward_res"] as? JsonPrimitive)?.contentOrNull ?: "food"), rewardSize = d.l("reward_size"),
                    feePct = d.l("fee_pct").toInt(), stock = d.l("stock").toInt(), left = d.l("left").toInt()
                )
            }
            return CrateShop(slots, (o["next_at"] as? JsonPrimitive)?.contentOrNull.toEpochMs(),
                (o["locked_incoming"] as? JsonPrimitive)?.booleanOrNull == true,
                (o["frenzy_until"] as? JsonPrimitive)?.contentOrNull.toEpochMs())
        }
    }
}

class StorehouseExchangeRepository {
    private val client get() = SupabaseProvider.client

    suspend fun state(): Result<ExchangeState> = supabaseResult {
        ExchangeState.parse(client.postgrest.rpc("rpc_get_storehouse_exchange_state").decodeAs<JsonObject>())
    }

    /** Returns how much of [dst] arrived. */
    suspend fun transmute(src: ResourceType, dst: ResourceType, amount: Long): Result<Long> = supabaseResult {
        val o = client.postgrest.rpc("rpc_transmute_resources", buildJsonObject {
            put("p_source_res", src.name.lowercase()); put("p_target_res", dst.name.lowercase()); put("p_input_amount", amount)
        }).decodeAs<JsonObject>()
        (o["received"] as? JsonPrimitive)?.longOrNull ?: 0L
    }

    suspend fun crateShop(): Result<CrateShop> = supabaseResult {
        CrateShop.parse(client.postgrest.rpc("rpc_get_crate_shop").decodeAs<JsonObject>())
    }

    suspend fun buyCrate(slot: Int, quantity: Int): Result<Unit> = supabaseResult {
        client.postgrest.rpc("rpc_buy_crate_slot", buildJsonObject { put("p_slot_index", slot); put("p_quantity", quantity) }); Unit
    }
}
