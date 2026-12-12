package com.example.data

import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.put

/** A lord found in the Admin panel (part 143). Always acted on by [id], never by name. */
data class AdminLord(val id: String, val name: String, val tag: String?, val realm: String, val power: Long, val keep: Int,
                     val bot: Boolean, val mutedUntilMs: Long?, val admin: Boolean)

data class AdminLogLine(val action: String, val admin: String, val target: String?, val label: String, val atMs: Long)

data class AdminState(val isAdmin: Boolean = false, val log: List<AdminLogLine> = emptyList(), val mutes: List<Pair<String, Long>> = emptyList())

object Admin {
    /** What the Give tab offers: server code, title, needs an item/decoration key. */
    val GIFTS = listOf("GEMS" to "Gems", "FOOD" to "Food", "TIMBER" to "Wood", "STONE" to "Stone", "GOLD" to "Gold",
        "ITEM" to "Item", "DECOR" to "Decoration")

    /** Loot items the Give tab can send (cf_loot_grant keys). */
    val ITEMS = listOf("SPEEDUP_5" to "5m Speed-up", "SPEEDUP_15" to "15m Speed-up", "SPEEDUP_60" to "60m Speed-up",
        "MAT_1" to "Common material", "MAT_2" to "Rare material", "MAT_3" to "Epic material", "MAT_4" to "Legendary material",
        "MAT_5" to "Sovereign material", "FAM_ANY" to "Family material", "SIGIL" to "Sovereign Sigil", "MEDALS" to "Hero medals",
        "TOMES" to "Hero tomes", "REALM_PASSAGE" to "Realm Passage (free move)", "SHARD_2" to "Epic hero shard", "SHARD_3" to "Legendary hero shard", "GEAR_4" to "Legendary gear piece")

    /** Decorations to give; BULLISHNESS (SQL 145) and CROWNED_HEART (SQL 177) and FAIRY_QUEEN (SQL 178) give a whole set in one mail. */
    val DECORS = listOf("BULLISHNESS" to "★ Bullishness set (all 4)",
        "BULL_KEEP" to "Bullishness castle", "BULL_WINGS" to "Bullishness wings", "BULL_FRAME" to "Bullishness frame", "BULL_BUBBLE" to "Bullishness bubble",
        "CROWNED_HEART" to "★ Crowned Heart set (all 4)",
        "HEART_KEEP" to "Crowned Heart castle", "HEART_WINGS" to "Crowned Heart wings", "HEART_FRAME" to "Crowned Heart frame", "HEART_BUBBLE" to "Crowned Heart bubble",
        "JADE_SKY" to "★ Jade Sky set (all 4)",
        "JADE_KEEP" to "Jade Sky dragon (castle)", "ZOMBIE_GOLEM" to "★ Zombie Golem set (all 4)", "METEOR_LANDING" to "Meteor Strike (teleport landing)", "ZOMBIE_HORDE" to "Zombie Horde march", "INFERNAL_LEGION" to "Infernal Legion march", "ROYAL_VANGUARD" to "Royal Vanguard march", "ROYAL_ARMY" to "Royal Army march", "ZOMBIE_KEEP" to "Zombie Golem (castle)", "OATH_KEEP" to "Oathsworn Bastion (castle)", "ZOMBIE_WINGS" to "Zombie Golem wings", "ZOMBIE_FRAME" to "Zombie Golem frame", "ZOMBIE_BUBBLE" to "Zombie Golem bubble", "JADE_WINGS" to "Jade Sky wings", "JADE_FRAME" to "Jade Sky frame", "JADE_BUBBLE" to "Jade Sky bubble",
        "FAIRY_QUEEN" to "★ Glimmerwood set (all 4)",
        "FAIRY_KEEP" to "Glimmerwood castle", "FAIRY_WINGS" to "Glimmerwood wings", "FAIRY_FRAME" to "Glimmerwood frame", "FAIRY_BUBBLE" to "Glimmerwood bubble",
        "WYRMSCALE" to "Wyrmscale frame", "MOONLIT_SILVER" to "Moonlit Silver frame", "PEARL_CROWN" to "Pearl Crown frame",
        "EMBER_DRAGON" to "Ember Dragon frame", "GLADIATOR_RING" to "Gladiator's Ring frame", "PHANTOM_RIDERS" to "Phantom Riders march", "BANNER_GUARD" to "Banner Guard march",
        "BONE_LEGION" to "Bone Legion march", "RISE_CITADEL" to "Rise of the Citadel castle", "OBSIDIAN_BASTION" to "Obsidian Bastion castle",
        "FROST_CITADEL" to "Frost Citadel castle", "EMBER_WINGS" to "Ember Wings", "SILVER_SERAPH" to "Silver Seraph wings")

    private fun JsonElement?.str(): String = (this as? JsonPrimitive)?.takeUnless { it is JsonNull }?.contentOrNull.orEmpty()
    private fun JsonElement?.num(): Double = (this as? JsonPrimitive)?.doubleOrNull ?: 0.0
    private fun JsonElement?.bool(): Boolean = (this as? JsonPrimitive)?.booleanOrNull ?: false
    private fun JsonElement?.ms(): Long? = str().takeIf { it.isNotBlank() }?.toEpochMs()?.takeIf { it > 0 }

    fun parseLords(e: JsonElement?): List<AdminLord> = (e as? JsonArray).orEmpty().mapNotNull { el ->
        val o = el as? JsonObject ?: return@mapNotNull null
        AdminLord(o["id"].str(), o["name"].str(), o["tag"].str().ifBlank { null }, o["realm"].str(), o["power"].num().toLong(),
            o["keep"].num().toInt(), o["bot"].bool(), o["muted_until"].ms(), o["admin"].bool())
    }

    fun parseState(o: JsonObject): AdminState = AdminState(
        isAdmin = o["is_admin"].bool(),
        log = (o["log"] as? JsonArray).orEmpty().mapNotNull { el ->
            val l = el as? JsonObject ?: return@mapNotNull null
            val d = l["detail"] as? JsonObject
            val label = d?.get("label").str().ifBlank { d?.get("reason").str().ifBlank { d?.get("body").str() } }
            AdminLogLine(l["action"].str(), l["admin"].str(), l["target"].str().ifBlank { null }, label, l["at"].ms() ?: 0L)
        },
        mutes = (o["mutes"] as? JsonArray).orEmpty().mapNotNull { el ->
            val m = el as? JsonObject ?: return@mapNotNull null
            m["name"].str() to (m["until"].ms() ?: 0L)
        }
    )
}

class AdminRepository {
    private val client get() = SupabaseProvider.client

    suspend fun state(): Result<AdminState> = supabaseResult { Admin.parseState(client.postgrest.rpc("my_admin").decodeAs<JsonObject>()) }

    suspend fun find(query: String): Result<List<AdminLord>> = supabaseResult {
        Admin.parseLords(client.postgrest.rpc("admin_find_players", buildJsonObject { put("p_query", query) }).decodeAs<JsonArray>())
    }

    suspend fun give(lordId: String, what: String, qty: Long, key: String?, note: String): Result<String> = supabaseResult {
        client.postgrest.rpc("admin_give", buildJsonObject {
            put("p_player", lordId); put("p_what", what); put("p_qty", qty); put("p_key", key); put("p_note", note)
        }).decodeAs<String>()
    }

    suspend fun announce(body: String): Result<Unit> = supabaseResult {
        client.postgrest.rpc("admin_announce", buildJsonObject { put("p_body", body) }); GameSignals.poke()
    }

    suspend fun warn(lordId: String, reason: String): Result<Unit> = supabaseResult {
        client.postgrest.rpc("admin_warn", buildJsonObject { put("p_player", lordId); put("p_reason", reason) })
    }

    suspend fun mute(lordId: String, hours: Int, reason: String): Result<Unit> = supabaseResult {
        client.postgrest.rpc("admin_mute", buildJsonObject { put("p_player", lordId); put("p_hours", hours); put("p_reason", reason) })
    }
}
