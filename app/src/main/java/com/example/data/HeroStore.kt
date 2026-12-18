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
    val locked: String? = null,
    /** Part 198: the choices for a pick item (hero keys or gear family keys); empty for a plain item. */
    val options: List<String> = emptyList()
) {
    val weekly: Boolean get() = period == "W"
    val once: Boolean get() = period == "O"
    val icon: String get() = when (key) {
        "MEDALS" -> "🎖"; "TOMES" -> "📘"; "TOMES_G" -> "📗"; "TOMES_R" -> "📕"; "SILVER_KEY" -> "🗝"; "GOLD_KEY" -> "🔑"; "EMBER_KEY" -> "🔥"
        "SPEED60" -> "⏩"; "MAT_RARE", "EPIC_MAT", "MAT_LEG" -> "◆"; "LEG_SHARD" -> "🎲"; "PICK_LEG", "PICK_SOV" -> "⭐"
        "PICK_FAM" -> "🧰"; "INSIGHT" -> "🔮"; "TITLE_GLADIATOR" -> "📜"; "FRAME_GLADIATOR" -> "⭕"; else -> "🎁"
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

        fun parseItem(it: JsonObject) = HeroStoreItem(it.s("key").orEmpty(), it.s("label").orEmpty(), it.i("qty"), it.i("price"), it.i("limit"),
            it.s("period") ?: "D", it.i("left"), it.s("locked"),
            (it["options"] as? JsonArray).orEmpty().mapNotNull { o -> (o as? JsonPrimitive)?.contentOrNull })
        internal fun JsonObject.listOf(k: String) = list(k)
        internal fun JsonObject.longOf(k: String) = l(k)

        fun parse(o: JsonObject) = HeroStoreState(
            badges = o.l("badges"),
            items = o.list("items").map(::parseItem),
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

/** Part 198: the Arena Store, paid with Arena Coins; better Arena tiers unlock better stock. */
data class ArenaStoreState(
    val coins: Long = 0, val tierLevel: Int = 0, val items: List<HeroStoreItem> = emptyList(),
    val dayResetsInSec: Long = 0, val weekResetsInSec: Long = 0
) {
    fun canBuy(it: HeroStoreItem, pick: String?) =
        it.locked == null && it.left > 0 && coins >= it.price && (it.options.isEmpty() || (pick != null && pick in it.options))

    companion object {
        val TIERS = listOf("Bronze", "Silver", "Gold", "Diamond", "Sovereign")
        fun parse(o: JsonObject): ArenaStoreState = with(HeroStoreState.Companion) {
            ArenaStoreState(o.longOf("coins"), o.longOf("tier_level").toInt(), o.listOf("items").map { parseItem(it) },
                o.longOf("day_resets_in"), o.longOf("week_resets_in"))
        }
    }
}

class ArenaStoreRepository {
    private val client get() = SupabaseProvider.client

    suspend fun load(): Result<ArenaStoreState> = supabaseResult { ArenaStoreState.parse(client.postgrest.rpc("arena_store").decodeAs<JsonObject>()) }

    suspend fun buy(key: String, pick: String? = null): Result<ArenaStoreState> = supabaseResult {
        ArenaStoreState.parse(client.postgrest.rpc("arena_store_buy", buildJsonObject {
            put("p_key", key); put("p_qty", 1); if (pick != null) put("p_pick", pick)
        }).decodeAs<JsonObject>())
    }
}
