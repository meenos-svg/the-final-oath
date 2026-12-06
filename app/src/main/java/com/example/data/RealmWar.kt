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

/** Part 173: Realm Wars (realm vs realm through the Rift Gates). */
data class RealmWarSide(val id: String, val name: String, val score: Long)
data class RealmWarRift(val slot: Int, val name: String, val invaders: Int)
data class RealmWarScorer(val name: String, val realm: String, val points: Long)
data class RealmWarStatus(
    val id: String, val status: String, val invasionStartsAtMs: Long, val endsAtMs: Long,
    val mine: RealmWarSide, val enemy: RealmWarSide, val winner: String?, val truce: Boolean, val minCastle: Int,
    val myPoints: Long, val invader: Boolean, val canTeleport: Boolean,
    val rifts: List<RealmWarRift>, val top: List<RealmWarScorer>, val clockSkewMs: Long
) {
    val prep get() = status == "PREP"
    val invasion get() = status == "INVASION"
    val ended get() = status == "ENDED"
    /** One line for the map button: what happens next and when. */
    fun headline(phoneNowMs: Long): String {
        val now = phoneNowMs + clockSkewMs
        return when {
            prep -> "Rift Gates open in ${DistrictRules.clock((invasionStartsAtMs - now) / 1000L)}"
            invasion -> "${mine.score} : ${enemy.score} · ends in ${DistrictRules.clock((endsAtMs - now) / 1000L)}"
            else -> winner?.let { "$it won" } ?: "Draw"
        }
    }
}

data class AdminRealmChoice(val id: String, val name: String, val status: String, val lords: Int, val bots: Int)
data class AdminRealmWarInfo(val realms: List<AdminRealmChoice>, val war: String?, val last: String?)

class RealmWarRepository {
    private val client get() = SupabaseProvider.client

    suspend fun status(): Result<RealmWarStatus?> = supabaseResult {
        val e = client.postgrest.rpc("realm_war_status").decodeAs<JsonElement>()
        (e as? JsonObject)?.let { parse(it, System.currentTimeMillis()) }
    }

    suspend fun adminInfo(): Result<AdminRealmWarInfo> = supabaseResult {
        parseAdmin(client.postgrest.rpc("admin_realm_war_info").decodeAs<JsonObject>())
    }

    suspend fun admin(action: String, a: String? = null, b: String? = null, prepMinutes: Int = 60, hours: Int = 72, minCastle: Int = 12): Result<String> =
        supabaseResult {
            client.postgrest.rpc("admin_realm_war", buildJsonObject {
                put("p_action", action); put("p_realm_a", a); put("p_realm_b", b)
                put("p_prep_minutes", prepMinutes); put("p_hours", hours); put("p_min_castle", minCastle)
            }).decodeAs<String>()
        }

    companion object {
        private fun JsonElement?.str(): String? = (this as? JsonPrimitive)?.takeUnless { it is JsonNull }?.contentOrNull
        private fun JsonElement?.long(): Long = (this as? JsonPrimitive)?.takeUnless { it is JsonNull }?.doubleOrNull?.toLong() ?: 0L
        private fun JsonElement?.bool(): Boolean = (this as? JsonPrimitive)?.booleanOrNull ?: false
        private fun JsonObject.arr(k: String) = (this[k] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }
        private fun side(o: JsonObject?) = RealmWarSide(o?.get("id").str().orEmpty(), o?.get("name").str().orEmpty(), o?.get("score").long())

        fun parse(o: JsonObject, phoneNowMs: Long): RealmWarStatus {
            val serverNow = o["now"].str().toEpochMs()
            return RealmWarStatus(
                id = o["id"].str().orEmpty(), status = o["status"].str() ?: "PREP",
                invasionStartsAtMs = o["invasion_starts_at"].str().toEpochMs(), endsAtMs = o["ends_at"].str().toEpochMs(),
                mine = side(o["my_realm"] as? JsonObject), enemy = side(o["enemy_realm"] as? JsonObject), winner = o["winner"].str(),
                truce = o["truce"].bool(), minCastle = o["min_castle"].long().toInt(), myPoints = o["my_points"].long(),
                invader = o["invader"].bool(), canTeleport = o["can_teleport"].bool(),
                rifts = o.arr("rifts").map { RealmWarRift(it["slot"].long().toInt(), it["name"].str().orEmpty(), it["invaders"].long().toInt()) },
                top = o.arr("top").map { RealmWarScorer(it["name"].str().orEmpty(), it["realm"].str().orEmpty(), it["points"].long()) },
                clockSkewMs = if (serverNow > 0L) serverNow - phoneNowMs else 0L)
        }

        fun parseAdmin(o: JsonObject): AdminRealmWarInfo {
            val w = o["war"] as? JsonObject
            val l = o["last"] as? JsonObject
            return AdminRealmWarInfo(
                realms = o.arr("realms").map { AdminRealmChoice(it["id"].str().orEmpty(), it["name"].str().orEmpty(), it["status"].str().orEmpty(),
                    it["lords"].long().toInt(), it["bots"].long().toInt()) },
                war = w?.let { "${it["a"].str()} ${it["score_a"].long()} : ${it["score_b"].long()} ${it["b"].str()} · ${it["status"].str()} · " +
                    "${it["invaders"].long()} invader(s)" + (if (it["stuck"].long() > 0) " · ${it["stuck"].long()} waiting to go home" else "") +
                    " · Castle ${it["min_castle"].long()}+ · truce ${if (it["truce"].bool()) "on" else "off"}" },
                last = l?.let { "Last: ${it["a"].str()} ${it["score_a"].long()} : ${it["score_b"].long()} ${it["b"].str()} · " +
                    (it["winner"].str()?.let { w2 -> "$w2 won" } ?: it["status"].str()) })
        }
    }
}
