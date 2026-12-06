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

/** Part 171: the District War engine (sieges, Ruling Houses, the district picker). */
data class DistrictSiege(
    val id: String, val landmarkId: String, val name: String, val kind: String, val status: String,
    val windowStartMs: Long, val windowEndMs: Long, val attacker: String?, val defender: String?, val holder: String?,
    val attHoldSecs: Int, val attHoldSinceMs: Long, val side: String?
) {
    val active get() = status == "ACTIVE"
}

data class DistrictWarStatus(
    val phase: String, val launchedAtMs: Long, val nextPhase: String?, val nextPhaseAtMs: Long, val mySlot: Int,
    val canDeclare: Boolean, val sieges: List<DistrictSiege>,
    /** server clock minus phone clock */
    val clockSkewMs: Long
) {
    val launched get() = launchedAtMs > 0L
    fun siegeOn(landmarkId: String) = sieges.firstOrNull { it.landmarkId == landmarkId }
    /** Sieges my alliance (or a pact ally) fights in, attack or defence. */
    val mine get() = sieges.filter { it.side != null }

    companion object {
        val NONE = DistrictWarStatus("PREVIEW", 0L, null, 0L, 0, false, emptyList(), 0L)
    }
}

data class DistrictOfficer(val title: String, val name: String, val id: String)
data class DistrictStructure(val id: String, val name: String, val kind: String, val state: String?, val holder: String?, val peaceUntilMs: Long)
data class DistrictLeader(val tag: String, val name: String, val lords: Int, val power: Long)
data class DistrictPanel(
    val slot: Int, val name: String, val kind: String, val cap: Int, val lords: Int,
    val rulerTag: String?, val rulerName: String?, val ruledSinceMs: Long,
    val officers: List<DistrictOfficer>, val taxPool: Map<String, Long>, val taxTotal: Long,
    val gates: List<DistrictStructure>, val capitals: List<DistrictStructure>, val leaders: List<DistrictLeader>
)
data class DistrictChoice(val slot: Int, val name: String, val cap: Int, val lords: Int, val full: Boolean, val ruler: String?)
data class DistrictChoices(val pickUntilMs: Long, val mine: Int, val suggested: Int, val districts: List<DistrictChoice>)

object DistrictRules {
    const val NOTICE_MIN = 60
    const val WINDOW_MIN = 120
    const val HOLD_MIN = 30
    const val RULER_PROD = 15
    const val RULER_ATK = 5
    const val FORTRESS_PROD = 20
    const val FORTRESS_ATK = 7
    const val TAX_PCT = 2
    val DISTRICT_KINDS = setOf("GATE", "KEEP", "FORTRESS")

    fun phaseName(phase: String) = when (phase) {
        "SEALED" -> "District Unification"
        "BORDER_WARS" -> "Border Wars"
        "CROWNLANDS" -> "Crownlands Conquest"
        else -> "Preview"
    }

    /** Seconds the attacker has held in a row (live), from the last server tick. */
    fun holdStreakSecs(s: DistrictSiege, serverNowMs: Long): Long =
        if (s.attHoldSinceMs <= 0L) 0L else ((minOf(serverNowMs, s.windowEndMs) - s.attHoldSinceMs) / 1000L).coerceAtLeast(0L)

    /** One line for the war banner: what happens next and when. */
    fun bannerLine(s: DistrictSiege, serverNowMs: Long): String = when {
        !s.active -> "${s.name}: window opens in ${clock((s.windowStartMs - serverNowMs) / 1000L)}"
        else -> {
            val streak = holdStreakSecs(s, serverNowMs)
            val who = if (s.side == "DEFEND") "Hold the line" else "Take and hold"
            "${s.name}: $who · ${if (streak > 0) "held ${clock(streak)} / ${HOLD_MIN}:00" else "not held"} · ends ${clock((s.windowEndMs - serverNowMs) / 1000L)}"
        }
    }

    fun clock(secs: Long): String {
        val s = secs.coerceAtLeast(0L)
        val h = s / 3600; val m = (s % 3600) / 60; val r = s % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, r) else "%d:%02d".format(m, r)
    }
}

class DistrictWarRepository {
    private val client get() = SupabaseProvider.client

    suspend fun status(realmId: String): Result<DistrictWarStatus> = supabaseResult {
        val o = client.postgrest.rpc("district_war_status", buildJsonObject { put("p_realm", realmId) }).decodeAs<JsonElement>()
        (o as? JsonObject)?.let { parseStatus(it, System.currentTimeMillis()) } ?: DistrictWarStatus.NONE
    }

    suspend fun panel(realmId: String, slot: Int): Result<DistrictPanel?> = supabaseResult {
        val o = client.postgrest.rpc("district_panel", buildJsonObject { put("p_realm", realmId); put("p_slot", slot) }).decodeAs<JsonElement>()
        (o as? JsonObject)?.let { parsePanel(it) }
    }

    suspend fun declare(landmarkId: String): Result<Unit> = supabaseResult {
        client.postgrest.rpc("declare_siege", buildJsonObject { put("p_landmark", landmarkId) }); Unit
    }

    suspend fun appoint(slot: Int, title: String, playerId: String?): Result<Unit> = supabaseResult {
        client.postgrest.rpc("appoint_district_officer", buildJsonObject { put("p_slot", slot); put("p_title", title); put("p_player", playerId) }); Unit
    }

    suspend fun choices(): Result<DistrictChoices?> = supabaseResult {
        val o = client.postgrest.rpc("district_choices").decodeAs<JsonElement>()
        (o as? JsonObject)?.let { parseChoices(it) }
    }

    companion object {
        private fun JsonElement?.str(): String? = (this as? JsonPrimitive)?.takeUnless { it is JsonNull }?.contentOrNull
        private fun JsonElement?.int(): Int = (this as? JsonPrimitive)?.takeUnless { it is JsonNull }?.doubleOrNull?.toInt() ?: 0
        private fun JsonElement?.long(): Long = (this as? JsonPrimitive)?.takeUnless { it is JsonNull }?.doubleOrNull?.toLong() ?: 0L
        private fun JsonElement?.ms(): Long = str().toEpochMs()
        private fun JsonObject.arr(k: String) = (this[k] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }

        fun parseStatus(o: JsonObject, phoneNowMs: Long): DistrictWarStatus {
            val serverNow = o["now"].ms()
            return DistrictWarStatus(
                phase = o["phase"].str() ?: "PREVIEW", launchedAtMs = o["launched_at"].ms(),
                nextPhase = o["next_phase"].str(), nextPhaseAtMs = o["next_phase_at"].ms(), mySlot = o["my_slot"].int(),
                canDeclare = (o["can_declare"] as? JsonPrimitive)?.booleanOrNull ?: false,
                sieges = o.arr("sieges").map {
                    DistrictSiege(it["id"].str().orEmpty(), it["landmark_id"].str().orEmpty(), it["name"].str().orEmpty(), it["kind"].str().orEmpty(),
                        it["status"].str().orEmpty(), it["window_start"].ms(), it["window_end"].ms(), it["attacker"].str(), it["defender"].str(),
                        it["holder"].str(), it["att_hold_secs"].int(), it["att_hold_since"].ms(), it["side"].str())
                },
                clockSkewMs = if (serverNow > 0L) serverNow - phoneNowMs else 0L)
        }

        fun parsePanel(o: JsonObject): DistrictPanel {
            val ruler = o["ruler"] as? JsonObject
            val pool = (o["tax_pool"] as? JsonObject).orEmpty().mapValues { it.value.long() }
            fun structure(it: JsonObject) = DistrictStructure(it["id"].str().orEmpty(), it["name"].str().orEmpty(), it["kind"].str() ?: "GATE",
                it["state"].str(), it["holder"].str(), it["peace_until"].ms())
            return DistrictPanel(
                slot = o["slot"].int(), name = o["name"].str().orEmpty(), kind = o["kind"].str().orEmpty(), cap = o["cap"].int(), lords = o["lords"].int(),
                rulerTag = ruler?.get("tag").str(), rulerName = ruler?.get("name").str(), ruledSinceMs = ruler?.get("since").ms() ?: 0L,
                officers = o.arr("officers").map { DistrictOfficer(it["title"].str().orEmpty(), it["name"].str().orEmpty(), it["id"].str().orEmpty()) },
                taxPool = pool, taxTotal = o["tax_total"].long(),
                gates = o.arr("gates").map { structure(it) }, capitals = o.arr("capitals").map { structure(it) },
                leaders = o.arr("leaders").map { DistrictLeader(it["tag"].str().orEmpty(), it["name"].str().orEmpty(), it["lords"].int(), it["power"].long()) })
        }

        fun parseChoices(o: JsonObject) = DistrictChoices(
            pickUntilMs = o["pick_until"].ms(), mine = o["mine"].int(), suggested = o["suggested"].int(),
            districts = o.arr("districts").map { DistrictChoice(it["slot"].int(), it["name"].str().orEmpty(), it["cap"].int(), it["lords"].int(),
                (it["full"] as? JsonPrimitive)?.booleanOrNull ?: false, it["ruler"].str()) })
    }
}
