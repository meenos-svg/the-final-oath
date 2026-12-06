package com.example.data

import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.put

/** Part 160: bot strength (1–5) and bot count per realm, set from the Admin panel. */
data class BotRealm(val id: String, val name: String, val strength: Int?, val target: Int?, val bots: Int, val humans: Int, val awake: Int = 0, val inHuman: Int = 0)
data class BotSettings(val strength: Int, val realms: List<BotRealm>, val social: Boolean = true, val drama: Int = 2, val chat: Boolean = true)

object BotLevels {
    /** What each strength level means, for the admin panel. */
    val INFO = listOf(
        1 to "Easy: ~10 actions a day, sleeps 10 h, guesses ±50%",
        2 to "~20 actions a day, sleeps 9 h, guesses ±35%",
        3 to "Normal: ~30 actions a day, sleeps 8 h, guesses ±20%",
        4 to "~45 actions a day, sleeps 7 h, guesses ±10%",
        5 to "Brutal: ~60 actions a day, sleeps 6 h, guesses ±5%")

    private fun JsonElement?.str(): String = (this as? JsonPrimitive)?.takeUnless { it is JsonNull }?.contentOrNull.orEmpty()
    private fun JsonElement?.intOrNull(): Int? = (this as? JsonPrimitive)?.takeUnless { it is JsonNull }?.doubleOrNull?.toInt()

    fun parse(o: JsonObject): BotSettings = BotSettings(
        strength = o["strength"].intOrNull() ?: 3,
        realms = (o["realms"] as? JsonArray).orEmpty().mapNotNull { e ->
            (e as? JsonObject)?.let {
                BotRealm(it["id"].str(), it["name"].str(), it["strength"].intOrNull(), it["target"].intOrNull(),
                    it["bots"].intOrNull() ?: 0, it["humans"].intOrNull() ?: 0, it["awake"].intOrNull() ?: 0, it["in_human"].intOrNull() ?: 0)
            }
        },
        social = (o["social"].intOrNull() ?: 1) > 0, drama = o["drama"].intOrNull() ?: 2, chat = (o["chat"].intOrNull() ?: 1) > 0)
}

class BotAdminRepository {
    private val client get() = SupabaseProvider.client

    suspend fun settings(): Result<BotSettings> = supabaseResult {
        BotLevels.parse(client.postgrest.rpc("admin_bot_settings").decodeAs<JsonObject>())
    }

    suspend fun setDefault(level: Int): Result<String> = setConfig("bot_strength", level)

    /** bot_strength 1–5, bot_social 0/1, bot_drama 1–3, bot_chat 0/1. */
    suspend fun setConfig(key: String, value: Int): Result<String> = supabaseResult {
        client.postgrest.rpc("admin_set_config", buildJsonObject { put("p_key", key); put("p_value", value) }).decodeAs<String>()
    }

    /** Alliance setting (part 162): may AI lords ask to join? R4/R5 only (the server checks). */
    suspend fun setAcceptBots(on: Boolean): Result<Boolean> = supabaseResult {
        client.postgrest.rpc("set_alliance_accept_bots", buildJsonObject { put("p_on", on) }).decodeAs<Boolean>()
    }

    suspend fun acceptBots(allianceId: String): Result<Boolean> = supabaseResult {
        val rows = client.postgrest.from("alliances").select(io.github.jan.supabase.postgrest.query.Columns.list("accept_bots")) {
            filter { eq("id", allianceId) }
        }.decodeList<JsonObject>()
        (rows.firstOrNull()?.get("accept_bots") as? JsonPrimitive)?.contentOrNull != "false"
    }

    suspend fun setRealm(id: String, strength: Int?, target: Int?): Result<String> = supabaseResult {
        client.postgrest.rpc("admin_set_realm_bots", buildJsonObject {
            put("p_realm", id); put("p_strength", strength); put("p_target", target)
        }).decodeAs<String>()
    }
}
