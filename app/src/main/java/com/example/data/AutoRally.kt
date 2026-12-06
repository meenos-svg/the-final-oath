package com.example.data

import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put

/** Part 168: answer every alliance rally automatically with a share of the troops at home. */
data class AutoRally(val on: Boolean = false, val pct: Int = 25, val shield: Boolean = false)

class AutoRallyRepository {
    private val client get() = SupabaseProvider.client

    private fun parse(o: JsonObject) = AutoRally(
        on = (o["on"] as? JsonPrimitive)?.booleanOrNull ?: false,
        pct = (o["pct"] as? JsonPrimitive)?.intOrNull ?: 25,
        shield = (o["shield"] as? JsonPrimitive)?.booleanOrNull ?: false)

    suspend fun get(): Result<AutoRally> = supabaseResult { parse(client.postgrest.rpc("my_auto_rally").decodeAs<JsonObject>()) }

    suspend fun set(a: AutoRally): Result<AutoRally> = supabaseResult {
        parse(client.postgrest.rpc("set_auto_rally", buildJsonObject {
            put("p_on", a.on); put("p_pct", a.pct); put("p_shield", a.shield)
        }).decodeAs<JsonObject>())
    }
}
