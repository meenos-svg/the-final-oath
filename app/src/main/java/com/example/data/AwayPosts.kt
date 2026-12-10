package com.example.data

import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

/**
 * Part 230: troops left at a post (a landmark garrison or reinforcing an ally's castle). They aren't a moving march,
 * but they are away from home, so the map's march log lists them too (my_away_posts, SQL 230).
 */
data class AwayPost(val kind: String, val id: String, val name: String, val troops: Long) {
    val isGarrison: Boolean get() = kind == "GARRISON"
    val title: String get() = if (isGarrison) "🏰 Garrison: $name" else "🛡 Reinforcing $name"

    companion object {
        fun parseList(a: JsonArray): List<AwayPost> = a.mapNotNull { it as? JsonObject }.map { o ->
            fun s(k: String) = (o[k] as? JsonPrimitive)?.contentOrNull.orEmpty()
            AwayPost(s("kind"), s("id"), s("name"), (o["troops"] as? JsonPrimitive)?.longOrNull ?: 0L)
        }
    }
}

object AwayPosts {
    private val client get() = SupabaseProvider.client
    private val _state = MutableStateFlow<List<AwayPost>>(emptyList())
    val state: StateFlow<List<AwayPost>> = _state

    suspend fun refresh() {
        supabaseResult { AwayPost.parseList(client.postgrest.rpc("my_away_posts").decodeAs<JsonArray>()) }
            .onSuccess { _state.value = it }
    }

    /** Withdraw a landmark garrison or recall troops reinforcing an ally; both march home. */
    suspend fun bringHome(p: AwayPost): Result<Unit> = supabaseResult {
        if (p.isGarrison) client.postgrest.rpc("withdraw_landmark_garrison", buildJsonObject { put("p_landmark", p.id) })
        else client.postgrest.rpc("recall_reinforcement", buildJsonObject { put("p_host", p.id) })
        GameSignals.poke()
        Unit
    }.also { refresh() }
}
