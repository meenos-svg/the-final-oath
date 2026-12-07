package com.example.data

import io.github.jan.supabase.postgrest.from
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** part 189: a saved spot on the realm map, FRIENDLY or ENEMY (the bookmark book's two tabs). */
@Serializable
data class MapBookmark(
    val id: String = "",
    @SerialName("realm_id") val realmId: String = "",
    val name: String = "",
    val x: Int = 0,
    val y: Int = 0,
    val kind: String = "FRIENDLY",
    @SerialName("created_at") val createdAt: String = ""
) {
    val friendly: Boolean get() = kind != "ENEMY"
}

@Serializable
private data class NewBookmark(@SerialName("realm_id") val realmId: String, val name: String, val x: Int, val y: Int, val kind: String)

object Bookmarks {
    const val MAX_NAME = 40
    const val CAP = 200
    fun cleanName(raw: String): String = raw.trim().replace(Regex("\\s+"), " ").take(MAX_NAME)
    /** Newest first, one tab's worth. */
    fun tab(all: List<MapBookmark>, friendly: Boolean): List<MapBookmark> =
        all.filter { it.friendly == friendly }.sortedByDescending { it.createdAt }
}

class BookmarkRepository {
    private val client get() = SupabaseProvider.client

    suspend fun list(): Result<List<MapBookmark>> = supabaseResult {
        client.from("map_bookmarks").select { limit(Bookmarks.CAP.toLong()) }.decodeList<MapBookmark>()
    }

    suspend fun add(realmId: String, name: String, x: Long, y: Long, friendly: Boolean): Result<Unit> = supabaseResult {
        client.from("map_bookmarks").insert(NewBookmark(realmId, Bookmarks.cleanName(name).ifBlank { "X:$x Y:$y" },
            x.toInt().coerceIn(0, 899), y.toInt().coerceIn(0, 899), if (friendly) "FRIENDLY" else "ENEMY")); Unit
    }

    suspend fun remove(id: String): Result<Unit> = supabaseResult {
        client.from("map_bookmarks").delete { filter { eq("id", id) } }; Unit
    }
}
