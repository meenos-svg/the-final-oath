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

/** Part 172: District War test controls in the Admin panel. */
data class AdminWarGate(val id: String, val code: String, val name: String, val state: String, val holder: String?)
data class AdminWarRealm(
    val id: String, val name: String, val status: String, val phase: String, val launchedAtMs: Long, val lords: Int,
    val sieges: List<String>, val rulers: List<String>, val gates: List<AdminWarGate>
)

class DistrictWarAdminRepository {
    private val client get() = SupabaseProvider.client

    suspend fun info(): Result<List<AdminWarRealm>> = supabaseResult {
        parse(client.postgrest.rpc("admin_district_war_info").decodeAs<JsonElement>())
    }

    suspend fun act(realm: String, action: String, target: String? = null, mail: Boolean = false): Result<String> = supabaseResult {
        client.postgrest.rpc("admin_district_war", buildJsonObject {
            put("p_realm", realm); put("p_action", action); put("p_target", target); put("p_mail", mail)
        }).decodeAs<String>()
    }

    companion object {
        private fun JsonElement?.str(): String? = (this as? JsonPrimitive)?.takeUnless { it is JsonNull }?.contentOrNull
        private fun JsonElement?.int(): Int = (this as? JsonPrimitive)?.takeUnless { it is JsonNull }?.doubleOrNull?.toInt() ?: 0
        private fun JsonObject.arr(k: String) = (this[k] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }

        fun parse(e: JsonElement): List<AdminWarRealm> = (e as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }.map { o ->
            AdminWarRealm(
                id = o["id"].str().orEmpty(), name = o["name"].str().orEmpty(), status = o["status"].str().orEmpty(),
                phase = o["phase"].str() ?: "PREVIEW", launchedAtMs = o["launched_at"].str().toEpochMs(), lords = o["lords"].int(),
                sieges = o.arr("sieges").map { s -> "${s["name"].str()} · ${s["status"].str()} · [${s["attacker"].str() ?: "?"}]" },
                rulers = o.arr("rulers").map { r -> "${r["name"].str()}: ${r["ruler"].str()?.let { "[$it]" } ?: "—"}" },
                gates = o.arr("gates").map { g -> AdminWarGate(g["id"].str().orEmpty(), g["code"].str().orEmpty(), g["name"].str().orEmpty(),
                    g["state"].str() ?: "OPEN", g["holder"].str()) })
        }
    }
}
