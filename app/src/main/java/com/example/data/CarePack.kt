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

/** Part 166: world care packs, sent from the Admin panel to every lord in a realm (or every realm). */
data class CarePackTier(val key: String, val name: String, val icon: String, val lines: String)
data class CarePackRealm(val id: String, val name: String, val lords: Int)
data class CarePackInfo(val tiers: List<CarePackTier>, val sayings: List<String>, val realms: List<CarePackRealm>, val allLords: Int)

object CarePacks {
    private fun JsonElement?.str(): String = (this as? JsonPrimitive)?.takeUnless { it is JsonNull }?.contentOrNull.orEmpty()
    private fun JsonElement?.int(): Int = (this as? JsonPrimitive)?.takeUnless { it is JsonNull }?.doubleOrNull?.toInt() ?: 0

    fun parse(o: JsonObject) = CarePackInfo(
        tiers = (o["tiers"] as? JsonArray).orEmpty().mapNotNull { e ->
            (e as? JsonObject)?.let { CarePackTier(it["key"].str(), it["name"].str(), it["icon"].str(), it["lines"].str()) }
        },
        sayings = (o["sayings"] as? JsonArray).orEmpty().map { it.str() },
        realms = (o["realms"] as? JsonArray).orEmpty().mapNotNull { e ->
            (e as? JsonObject)?.let { CarePackRealm(it["id"].str(), it["name"].str(), it["lords"].int()) }
        },
        allLords = o["all_lords"].int())
}

class CarePackRepository {
    private val client get() = SupabaseProvider.client

    suspend fun info(): Result<CarePackInfo> = supabaseResult {
        CarePacks.parse(client.postgrest.rpc("admin_care_pack_info").decodeAs<JsonObject>())
    }

    /** [realm] null = every realm; [saying] 1-based, null = random. */
    suspend fun send(tier: String, realm: String?, saying: Int?, note: String): Result<String> = supabaseResult {
        client.postgrest.rpc("admin_send_care_pack", buildJsonObject {
            put("p_tier", tier); put("p_realm", realm); put("p_saying", saying); put("p_note", note.trim().ifEmpty { null })
        }).decodeAs<String>()
    }
}
