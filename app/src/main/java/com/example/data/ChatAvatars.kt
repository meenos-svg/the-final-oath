package com.example.data

import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull

/** A lord's current portrait in chat: "crest:N", "portrait:N", "custom" / "google" with a photo [url]. */
data class ChatFace(val avatar: String, val url: String?)

/**
 * Part 148: the portraits of lords seen in chat, looked up in one call (chat_avatars) and kept for 3 minutes, so a
 * lord's chosen photo shows next to every line they wrote, old or new, in every chat.
 */
object ChatAvatars {
    private const val KEEP_MS = 3 * 60_000L
    private val _faces = MutableStateFlow<Map<String, ChatFace>>(emptyMap())
    val faces: StateFlow<Map<String, ChatFace>> = _faces
    private val fetchedAt = HashMap<String, Long>()
    private val lock = Mutex()

    fun parse(o: JsonObject): Map<String, ChatFace> = o.mapNotNull { (id, v) ->
        val f = v as? JsonObject ?: return@mapNotNull null
        val avatar = (f["avatar"] as? JsonPrimitive)?.takeUnless { it is JsonNull }?.contentOrNull ?: "crest:1"
        val url = (f["avatar_url"] as? JsonPrimitive)?.takeUnless { it is JsonNull }?.contentOrNull?.ifBlank { null }
        id to ChatFace(avatar, url)
    }.toMap()

    /** Fetches the portraits of [ids] that aren't fresh yet. Quietly does nothing on failure. */
    suspend fun ensure(ids: Collection<String>) = lock.withLock {
        val now = System.currentTimeMillis()
        val need = ids.filter { it.isNotBlank() && now - (fetchedAt[it] ?: 0L) > KEEP_MS }.distinct().take(200)
        if (need.isEmpty()) return@withLock
        need.forEach { fetchedAt[it] = now }   // don't ask again straight away, even if this fails
        supabaseResult {
            SupabaseProvider.client.postgrest.rpc("chat_avatars", buildJsonObject {
                put("p_ids", buildJsonArray { need.forEach { add(JsonPrimitive(it)) } })
            }).decodeAs<JsonObject>()
        }.onSuccess { o -> _faces.value = _faces.value + parse(o) }
    }
}
