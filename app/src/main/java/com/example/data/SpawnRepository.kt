package com.example.data

import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Unopened alliance chests and similar hunting state (my_hunting, part 57). */
data class HuntingState(val chests: Long = 0L)

/** Monsters, rally bosses and resource tiles on a realm's map (part 57). */
class SpawnRepository {
    private val client get() = SupabaseProvider.client

    /**
     * Only what changed since the last check (part 84); everything the first time or after an hour away.
     * Part 169: with a map [center] (squares), only the box around it (MapView.RADIUS) plus every rally boss.
     */
    fun observeSpawns(realmId: String, center: Pair<Int, Int>? = null): Flow<List<WorldSpawn>> = pollingFlowOf(TAG, 20_000L) {
        var since: String? = null
        val cache = LinkedHashMap<String, WorldSpawn>()
        val box = center?.let { MapView.bounds(it) }
        suspend {
            val o = if (box != null) client.postgrest.rpc("map_spawns_box", buildJsonObject {
                put("p_realm", realmId); put("p_since", since)
                put("p_x0", box[0].toInt()); put("p_x1", box[1].toInt()); put("p_y0", box[2].toInt()); put("p_y1", box[3].toInt())
            }).decodeAs<JsonObject>() else client.postgrest.rpc("map_spawns_since", buildJsonObject {
                put("p_realm", realmId); since?.let { put("p_since", it) }
            }).decodeAs<JsonObject>()
            if ((o["full"] as? JsonPrimitive)?.content == "true") cache.clear()
            (o["rows"] as? kotlinx.serialization.json.JsonArray).orEmpty().forEach { el ->
                runCatching { deltaJson.decodeFromJsonElement(WorldSpawn.serializer(), el) }.getOrNull()?.let { cache[it.id] = it }
            }
            (o["gone"] as? kotlinx.serialization.json.JsonArray).orEmpty().forEach { el -> cache.remove((el as? JsonPrimitive)?.content) }
            (o["now"] as? JsonPrimitive)?.content?.let { since = it }
            cache.values.toList()
        }
    }

    /**
     * part 186: the nearest free monster (or [resource] tile) of [level] anywhere in the realm, the district of
     * ([x], [y]) (map squares) first. The map only loads what's near the camera, so search asks the server.
     */
    suspend fun findSpawn(realmId: String, monster: Boolean, level: Int, resource: String?, x: Long, y: Long): Result<WorldSpawn?> = supabaseResult {
        val el = client.postgrest.rpc("find_map_spawn", buildJsonObject {
            put("p_realm", realmId); put("p_kind", if (monster) "MONSTER" else "TILE"); put("p_level", level)
            put("p_resource", resource); put("p_x", x.toInt()); put("p_y", y.toInt())
        }).decodeAs<kotlinx.serialization.json.JsonElement>()
        (el as? JsonObject)?.let { runCatching { deltaJson.decodeFromJsonElement(WorldSpawn.serializer(), it) }.getOrNull() }
    }

    /** Alliance banners of a realm (part 67). */
    fun observeBanners(realmId: String): Flow<List<TurfBanner>> = pollingFlow(TAG, 30_000L) {
        client.from("alliance_banners").select { filter { eq("realm_id", realmId) }; limit(2000) }.decodeList<TurfBanner>()
    }

    suspend fun plantBanner(squareX: Long, squareY: Long): Result<Unit> = supabaseResult {
        client.postgrest.rpc("plant_banner", buildJsonObject {
            put("p_x", (squareX * SERVER_MAP_SCALE + SERVER_MAP_SCALE / 2).toInt()); put("p_y", (squareY * SERVER_MAP_SCALE + SERVER_MAP_SCALE / 2).toInt())
        }); GameSignals.poke(); Unit
    }

    /** part 184: the Alliance Treasury and banner allowance */
    suspend fun myTurf(): Result<Territory.TurfInfo> = supabaseResult {
        val o = client.postgrest.rpc("my_turf").decodeAs<kotlinx.serialization.json.JsonObject>()
        fun kotlinx.serialization.json.JsonElement?.n(): Long = (this as? kotlinx.serialization.json.JsonPrimitive)?.content?.toDoubleOrNull()?.toLong() ?: 0L
        val t = o["treasury"] as? kotlinx.serialization.json.JsonObject
        Territory.TurfInfo(stone = t?.get("stone").n(), wood = t?.get("timber").n(), food = t?.get("food").n(), gold = t?.get("gold").n(),
            banners = o["banners"].n().toInt(), cap = o["cap"].n().toInt().takeIf { it > 0 } ?: Territory.BASE_BANNERS, cutOff = o["cut_off"].n().toInt())
    }

    /** part 183: place a TURRET or OUTPOST site (paid from the Alliance Treasury) */
    suspend fun placeAllianceBuilding(kind: String, squareX: Long, squareY: Long): Result<Unit> = supabaseResult {
        client.postgrest.rpc("place_alliance_building", buildJsonObject {
            put("p_kind", kind)
            put("p_x", (squareX * SERVER_MAP_SCALE + SERVER_MAP_SCALE / 2).toInt()); put("p_y", (squareY * SERVER_MAP_SCALE + SERVER_MAP_SCALE / 2).toInt())
        }); GameSignals.poke(); Unit
    }

    /** part 182: call your builders back from a banner site */
    suspend fun leaveBannerBuild(id: String): Result<Unit> = supabaseResult {
        client.postgrest.rpc("leave_banner_build", buildJsonObject { put("p_banner", id) }); GameSignals.poke(); Unit
    }

    suspend fun removeBanner(id: String): Result<Unit> = supabaseResult {
        client.postgrest.rpc("remove_banner", buildJsonObject { put("p_banner", id) }); GameSignals.poke(); Unit
    }

    suspend fun buildMine(squareX: Long, squareY: Long, resource: String): Result<Unit> = supabaseResult {
        client.postgrest.rpc("build_alliance_mine", buildJsonObject {
            put("p_x", (squareX * SERVER_MAP_SCALE + SERVER_MAP_SCALE / 2).toInt()); put("p_y", (squareY * SERVER_MAP_SCALE + SERVER_MAP_SCALE / 2).toInt())
            put("p_resource", resource)
        }); GameSignals.poke(); Unit
    }

    fun observeHunting(): Flow<HuntingState> = pollingFlow(TAG, 30_000L) {
        val o = client.postgrest.rpc("my_hunting").decodeAs<JsonObject>()
        HuntingState(chests = (o["chests"] as? JsonPrimitive)?.content?.toLongOrNull() ?: 0L)
    }

    /** Opens every waiting alliance chest; returns how many. */
    suspend fun openChests(): Result<Long> = supabaseResult {
        val o = client.postgrest.rpc("open_alliance_chests").decodeAs<JsonObject>()
        GameSignals.poke()
        (o["chests"] as? JsonPrimitive)?.content?.toLongOrNull() ?: 0L
    }

    private companion object { const val TAG = "SpawnRepository" }
}
