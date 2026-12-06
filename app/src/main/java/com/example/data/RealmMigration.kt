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

/**
 * Part 156: Open Realm Migration. Browse every realm, see a checklist, move your castle for
 * 60,000 Gems (server-tunable) or a Realm Passage. The server (realm_directory,
 * realm_migration_check, migrate_realm) decides everything; the app only shows it.
 */

enum class RealmStatus(val key: String, val label: String, val canJoin: Boolean) {
    OPEN("OPEN", "Open", true),
    PROTECTED_NEW_REALM("PROTECTED_NEW_REALM", "New realm", true),
    FULL("FULL", "Full", false),
    MAINTENANCE("MAINTENANCE", "Maintenance", false),
    CLOSED("CLOSED", "Closed", false);   // part 165: ready for overflow, hidden from players

    companion object { fun of(k: String) = entries.firstOrNull { it.key == k } ?: OPEN }
}

data class RealmLord(val name: String, val tag: String?, val power: Long, val castle: Int)
data class RealmAlliance(val name: String, val tag: String?, val power: Long, val members: Int)

data class RealmInfo(
    val id: String,
    val name: String,
    val number: Int,
    val ageDays: Int,
    val status: RealmStatus,
    val population: Int,
    val maxPopulation: Int?,
    val powerCap: Long?,
    val home: Boolean,
    val king: String?,
    val kingTag: String?,
    val topLords: List<RealmLord>,
    val topAlliances: List<RealmAlliance>,
    /** part 173: "Won the Realm War against …" for 4 weeks */
    val warBanner: String? = null
) {
    /** "Realm #2 — Aether Reach". */
    val displayName get() = "Realm #$number — $name"
    val populationText get() = if (maxPopulation != null) "$population / $maxPopulation lords" else "$population lords"
}

data class MigrationCheck(val key: String, val ok: Boolean, val warn: Boolean, val title: String, val detail: String)

data class MigrationPreview(
    val realmId: String,
    val realmName: String,
    val cost: Long,
    val gems: Long,
    val passages: Int,
    val admin: Boolean,
    val forfeit: Map<ResourceType, Long>,
    val forfeitTotal: Long,
    val ready: Boolean,
    val checks: List<MigrationCheck>
) {
    /** Every check except the price passes: the price depends on how the player pays. */
    val readyExceptPrice get() = checks.all { it.ok || it.key == "cost" }
    fun canPay(useItem: Boolean) = if (useItem) passages > 0 else gems >= cost
    /** Can the Move button be pressed? Forfeits must be confirmed with the checkbox. */
    fun canMove(useItem: Boolean, forfeitAccepted: Boolean) =
        readyExceptPrice && canPay(useItem) && (forfeitTotal <= 0 || forfeitAccepted)
}

data class MigrationSettings(
    val cost: Long, val minCastle: Int, val cooldownHours: Int,
    val realms: List<AdminRealm>, val recent: List<String>
)
data class AdminRealm(val id: String, val name: String, val status: RealmStatus, val maxPopulation: Int?, val powerCap: Long?, val population: Int)

object RealmMigrations {
    private fun JsonElement?.str(): String = (this as? JsonPrimitive)?.takeUnless { it is JsonNull }?.contentOrNull.orEmpty()
    private fun JsonElement?.num(): Double = (this as? JsonPrimitive)?.takeUnless { it is JsonNull }?.doubleOrNull ?: 0.0
    private fun JsonElement?.numOrNull(): Double? = (this as? JsonPrimitive)?.takeUnless { it is JsonNull }?.doubleOrNull
    private fun JsonElement?.bool(): Boolean = (this as? JsonPrimitive)?.booleanOrNull ?: false

    fun parseDirectory(e: JsonElement?): List<RealmInfo> = (e as? JsonArray).orEmpty().mapNotNull { el ->
        val o = el as? JsonObject ?: return@mapNotNull null
        RealmInfo(
            id = o["id"].str(), name = o["name"].str(), number = o["number"].num().toInt(), ageDays = o["age_days"].num().toInt(),
            status = RealmStatus.of(o["status"].str()), population = o["population"].num().toInt(),
            maxPopulation = o["max_population"].numOrNull()?.toInt(), powerCap = o["power_cap"].numOrNull()?.toLong(),
            home = o["home"].bool(), king = o["king"].str().ifBlank { null }, kingTag = o["king_tag"].str().ifBlank { null },
            warBanner = o["war_banner"].str().ifBlank { null },
            topLords = (o["top_lords"] as? JsonArray).orEmpty().mapNotNull { l ->
                (l as? JsonObject)?.let { RealmLord(it["name"].str(), it["tag"].str().ifBlank { null }, it["power"].num().toLong(), it["castle"].num().toInt()) }
            },
            topAlliances = (o["top_alliances"] as? JsonArray).orEmpty().mapNotNull { a ->
                (a as? JsonObject)?.let { RealmAlliance(it["name"].str(), it["tag"].str().ifBlank { null }, it["power"].num().toLong(), it["members"].num().toInt()) }
            }
        )
    }.filter { it.id.isNotBlank() }

    fun parsePreview(o: JsonObject): MigrationPreview {
        val ff = o["forfeit"] as? JsonObject
        val forfeit = buildMap {
            listOf(ResourceType.FOOD to "food", ResourceType.TIMBER to "timber", ResourceType.STONE to "stone", ResourceType.GOLD to "gold")
                .forEach { (r, k) -> val v = ff?.get(k).num().toLong(); if (v > 0) put(r, v) }
        }
        return MigrationPreview(
            realmId = o["realm"].str(), realmName = o["realm_name"].str(), cost = o["cost"].num().toLong(), gems = o["gems"].num().toLong(),
            passages = o["passages"].num().toInt(), admin = o["admin"].bool(), forfeit = forfeit,
            forfeitTotal = o["forfeit_total"].num().toLong(), ready = o["ready"].bool(),
            checks = (o["checks"] as? JsonArray).orEmpty().mapNotNull { c ->
                (c as? JsonObject)?.let { MigrationCheck(it["key"].str(), it["ok"].bool(), it["warn"].bool(), it["title"].str(), it["detail"].str()) }
            }
        )
    }

    fun parseSettings(o: JsonObject): MigrationSettings = MigrationSettings(
        cost = o["cost"].num().toLong(), minCastle = o["min_castle"].num().toInt(), cooldownHours = o["cooldown_hours"].num().toInt(),
        realms = (o["realms"] as? JsonArray).orEmpty().mapNotNull { r ->
            (r as? JsonObject)?.let {
                AdminRealm(it["id"].str(), it["name"].str(), RealmStatus.of(it["status"].str()), it["max_population"].numOrNull()?.toInt(),
                    it["power_cap"].numOrNull()?.toLong(), it["population"].num().toInt())
            }
        },
        recent = (o["recent"] as? JsonArray).orEmpty().mapNotNull { r ->
            (r as? JsonObject)?.let { "${it["name"].str()}: ${it["from"].str()} → ${it["to"].str()} (${if (it["paid"].str() == "PASSAGE") "Passage" else "${it["gems"].num().toLong()} gems"})" }
        }
    )
}

class RealmMigrationRepository {
    private val client get() = SupabaseProvider.client

    suspend fun directory(): Result<List<RealmInfo>> = supabaseResult {
        RealmMigrations.parseDirectory(client.postgrest.rpc("realm_directory").decodeAs<JsonArray>())
    }

    suspend fun check(realmId: String): Result<MigrationPreview> = supabaseResult {
        RealmMigrations.parsePreview(client.postgrest.rpc("realm_migration_check", buildJsonObject { put("p_realm", realmId) }).decodeAs<JsonObject>())
    }

    suspend fun settings(): Result<MigrationSettings> = supabaseResult {
        RealmMigrations.parseSettings(client.postgrest.rpc("admin_migration_settings").decodeAs<JsonObject>())
    }

    suspend fun setConfig(key: String, value: Long): Result<String> = supabaseResult {
        client.postgrest.rpc("admin_set_config", buildJsonObject { put("p_key", key); put("p_value", value) }).decodeAs<String>()
    }

    suspend fun setRealm(id: String, status: RealmStatus, maxPopulation: Int?, powerCap: Long?): Result<String> = supabaseResult {
        client.postgrest.rpc("admin_set_realm", buildJsonObject {
            put("p_realm", id); put("p_status", status.key)
            put("p_max_population", maxPopulation); put("p_power_cap", powerCap)
        }).decodeAs<String>()
    }
}
