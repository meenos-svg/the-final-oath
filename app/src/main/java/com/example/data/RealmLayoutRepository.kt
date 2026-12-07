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

/** Part 171: a realm's districts, gates and capitals (realm_layout). */
class RealmLayoutRepository {
    private val client get() = SupabaseProvider.client

    suspend fun load(realmId: String): Result<RealmLayout> = supabaseResult {
        parse(client.postgrest.rpc("realm_layout", buildJsonObject { put("p_realm", realmId) }).decodeAs<JsonObject>())
    }

    companion object {
        private fun JsonElement?.str(): String? = (this as? JsonPrimitive)?.takeUnless { it is JsonNull }?.contentOrNull
        private fun JsonElement?.int(): Int = (this as? JsonPrimitive)?.takeUnless { it is JsonNull }?.doubleOrNull?.toInt() ?: 0
        private fun JsonObject.arr(k: String) = (this[k] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }

        fun parse(o: JsonObject) = RealmLayout(
            phase = o["phase"].str() ?: "PREVIEW",
            launched = (o["launched"] as? JsonPrimitive)?.booleanOrNull ?: false,
            districts = o.arr("districts").map { DistrictInfo(it["slot"].int(), it["name"].str().orEmpty(), it["cap"].int(),
                it["lords"].int(), it["bots"].int(), it["ruler"].str()) },
            gates = o.arr("gates").map { DistrictGate(it["code"].str().orEmpty(), it["name"].str().orEmpty(), it["a"].int(), it["b"].int(),
                it["level"].int(), it["x"].int(), it["y"].int(), it["state"].str() ?: "OPEN", it["holder"].str(), it["id"].str().orEmpty(), it["siege"].str(),
                bridgeId = it["bridge_id"].str(), bridgeTag = it["bridge"].str(), bridging = (it["bridging"] as? JsonPrimitive)?.booleanOrNull ?: false) },
            capitals = o.arr("capitals").map { DistrictCapital(it["id"].str().orEmpty(), it["name"].str().orEmpty(), it["kind"].str().orEmpty(),
                it["slot"].int(), it["x"].int(), it["y"].int(), it["holder"].str(), it["siege"].str()) })
    }
}
