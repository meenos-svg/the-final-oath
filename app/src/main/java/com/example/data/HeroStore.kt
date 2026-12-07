package com.example.data

import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

/** Part 197: the Hero Store, paid with Hero Badges (from Tavern pulls and spare shards). */
data class HeroStoreItem(
    val key: String, val label: String, val qty: Int, val price: Int, val limit: Int, val period: String, val left: Int,
    val locked: String? = null
) {
    val weekly: Boolean get() = period == "W"
    val icon: String get() = when (key) {
        "MEDALS" -> "🎖"; "TOMES" -> "📘"; "SILVER_KEY" -> "🗝"; "GOLD_KEY" -> "🔑"; "EMBER_KEY" -> "🔥"; else -> "🎁"
    }
}

data class HeroStoreDeal(val key: String, val hero: String, val rarity: Int, val shards: Int, val price: Int, val left: Int)

data class SpareShards(val hero: String, val spare: Int, val badges: Int)

data class HeroStoreState(
    val badges: Long = 0,
    val items: List<HeroStoreItem> = emptyList(),
    val deals: List<HeroStoreDeal> = emptyList(),
    val spare: List<SpareShards> = emptyList(),
    val dayResetsInSec: Long = 0,
    val weekResetsInSec: Long = 0,
    val traded: Long = 0
) {
    val spareBadges: Int get() = spare.sumOf { it.badges }
    fun canBuy(price: Int, left: Int, locked: String? = null) = locked == null && left > 0 && badges >= price

    companion object {
        /** Badges each Tavern pull earns, by banner. */
        val PULL_BADGES = mapOf("SILVER" to 1, "GOLD" to 10, "EMBER" to 25)

        private fun JsonObject.s(k: String) = (this[k] as? JsonPrimitive)?.contentOrNull
        private fun JsonObject.l(k: String) = s(k)?.toDoubleOrNull()?.toLong() ?: 0L
        private fun JsonObject.i(k: String) = l(k).toInt()
        private fun JsonObject.list(k: String) = (this[k] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }

        fun parse(o: JsonObject) = HeroStoreState(
            badges = o.l("badges"),
            items = o.list("items").map {
                HeroStoreItem(it.s("key").orEmpty(), it.s("label").orEmpty(), it.i("qty"), it.i("price"), it.i("limit"),
                    it.s("period") ?: "D", it.i("left"), it.s("locked"))
            },
            deals = o.list("deals").map { HeroStoreDeal(it.s("key").orEmpty(), it.s("hero").orEmpty(), it.i("rarity"), it.i("shards"), it.i("price"), it.i("left")) },
            spare = o.list("spare").map { SpareShards(it.s("hero").orEmpty(), it.i("spare"), it.i("badges")) },
            dayResetsInSec = o.l("day_resets_in"),
            weekResetsInSec = o.l("week_resets_in"),
            traded = o.l("traded")
        )
    }
}

class HeroStoreRepository {
    private val client get() = SupabaseProvider.client

    suspend fun load(): Result<HeroStoreState> = supabaseResult { HeroStoreState.parse(client.postgrest.rpc("hero_shop").decodeAs<JsonObject>()) }

    suspend fun buy(key: String, qty: Int = 1): Result<HeroStoreState> = supabaseResult {
        HeroStoreState.parse(client.postgrest.rpc("buy_hero_shop", buildJsonObject { put("p_key", key); put("p_qty", qty) }).decodeAs<JsonObject>())
    }

    suspend fun tradeSpare(): Result<HeroStoreState> = supabaseResult {
        HeroStoreState.parse(client.postgrest.rpc("trade_spare_shards").decodeAs<JsonObject>())
    }
}
