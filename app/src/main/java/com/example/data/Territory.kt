package com.example.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** An alliance banner (part 67): claims the 15 x 15 map squares round its centre in its own district (part 181); stored as tiles (6 a square). */
@Serializable
data class TurfBanner(
    val id: String = "",
    @SerialName("alliance_id") val allianceId: String = "",
    @SerialName("realm_id") val realmId: String = "",
    val gx: Int = 0,
    val gy: Int = 0,
    /** part 181: false when its supply line to the stronghold is cut (it holds no land then) */
    val connected: Boolean = true,
    val state: String = "ACTIVE",
    /** part 183: BANNER, TURRET (guards land, claims none) or OUTPOST (a supply-line root behind a held inner gate) */
    val kind: String = "BANNER",
    /** part 182: a new banner is a building site until builders finish it (troop power x seconds) */
    @SerialName("build_points") val buildPoints: Double = 0.0,
    @SerialName("build_rate") val buildRate: Double = 0.0,
    @SerialName("build_at") val buildAt: String = "",
    @SerialName("build_required") val buildRequired: Double = 3.42e9
) {
    val constructing: Boolean get() = state == "CONSTRUCTING"
    val claimsLand: Boolean get() = kind != "TURRET"
    val label: String get() = when (kind) { "TURRET" -> "turret"; "OUTPOST" -> "forward outpost"; else -> "banner" }
    /** Build progress 0..1 at [nowMs] (same maths as cf_build_settle: rate capped so a site takes at least 10 minutes). */
    fun buildProgress(nowMs: Long): Float {
        if (!constructing) return 1f
        val since = buildAt.toEpochMs().takeIf { it > 0 }?.let { ((nowMs - it) / 1000.0).coerceAtLeast(0.0) } ?: 0.0
        val rate = minOf(buildRate, buildRequired / 600.0)
        return ((buildPoints + rate * since) / buildRequired).toFloat().coerceIn(0f, 1f)
    }
    /** Milliseconds until the site is built at the current rate, or null when nobody is building. */
    fun buildLeftMs(nowMs: Long): Long? {
        val rate = minOf(buildRate, buildRequired / 600.0)
        if (!constructing || rate <= 0) return null
        return ((1f - buildProgress(nowMs)) * buildRequired / rate * 1000).toLong()
    }
    /** Centre in map squares (6 tiles a square). */
    val squareX get() = gx / 6f
    val squareY get() = gy / 6f
    /** The map square it stands on. */
    val sqX get() = Math.floorDiv(gx, 6)
    val sqY get() = Math.floorDiv(gy, 6)
}

object Territory {
    const val BASE_BANNERS = 10
    /** Turf in map squares (part 181, cf_turf_owner): a banner claims 7 each way (15 x 15), a stronghold 10 (21 x 21),
     *  each only inside its own district (claims stop at the walls). */
    const val BANNER_RADIUS = 7
    const val STRONGHOLD_RADIUS = 10
    /** What the next banner costs from the Alliance Treasury when [n] are already up (cf_banner_cost): Stone, Wood. */
    fun bannerCost(n: Int): Pair<Long, Long> = Math.round(20_000 * (1 + 0.25 * n)) to Math.round(10_000 * (1 + 0.25 * n))
    private fun sameDistrict(ax: Long, ay: Long, bx: Long, by: Long) = Districts.slot(ax, ay) == Districts.slot(bx, by)
    /** A banner's side in map squares. */
    const val SIDE_SQUARES = (2 * BANNER_RADIUS + 1).toFloat()
    /** Map square → grid tile (centre of the square). */
    fun tileOf(square: Long) = (square * 6 + 3).toInt()
    fun covers(b: TurfBanner, squareX: Long, squareY: Long) = b.connected && b.claimsLand && !b.constructing &&
        kotlin.math.abs(b.sqX - squareX) <= BANNER_RADIUS && kotlin.math.abs(b.sqY - squareY) <= BANNER_RADIUS &&
        sameDistrict(b.sqX.toLong(), b.sqY.toLong(), squareX, squareY)
    /** A stronghold at map square ([cx], [cy]) covers this square. */
    fun strongholdCovers(cx: Long, cy: Long, squareX: Long, squareY: Long) =
        kotlin.math.abs(cx - squareX) <= STRONGHOLD_RADIUS && kotlin.math.abs(cy - squareY) <= STRONGHOLD_RADIUS && sameDistrict(cx, cy, squareX, squareY)
    /** Our turf: one of our banners or our stronghold ([strongholds] = our strongholds' squares) covers this square. */
    fun inTurf(banners: List<TurfBanner>, allianceId: String, squareX: Long, squareY: Long, strongholds: List<Pair<Long, Long>> = emptyList()) =
        allianceId.isNotBlank() && (banners.any { it.allianceId == allianceId && covers(it, squareX, squareY) } ||
            strongholds.any { (cx, cy) -> strongholdCovers(cx, cy, squareX, squareY) })
    /** Whether a new banner here would touch our land (plant_banner): once we hold any, it must. */
    fun touchesLand(banners: List<TurfBanner>, allianceId: String, squareX: Long, squareY: Long, strongholds: List<Pair<Long, Long>> = emptyList()): Boolean {
        val ours = banners.filter { it.allianceId == allianceId }
        if (ours.isEmpty() && strongholds.isEmpty()) return true
        // part 181: only connected banners in the same district (crossing a wall needs a held gate; the server checks that)
        return ours.any { it.connected && it.claimsLand && !it.constructing && kotlin.math.abs(it.sqX - squareX) <= 2 * BANNER_RADIUS + 1 && kotlin.math.abs(it.sqY - squareY) <= 2 * BANNER_RADIUS + 1 &&
                sameDistrict(it.sqX.toLong(), it.sqY.toLong(), squareX, squareY) } ||
            strongholds.any { (cx, cy) -> kotlin.math.abs(cx - squareX) <= STRONGHOLD_RADIUS + BANNER_RADIUS + 1 && kotlin.math.abs(cy - squareY) <= STRONGHOLD_RADIUS + BANNER_RADIUS + 1 &&
                sameDistrict(cx, cy, squareX, squareY) }
    }
    /** part 183: turret and forward outpost prices from the Treasury (cf_building_cost): Stone, Wood, Gold */
    val TURRET_COST = Triple(60_000L, 40_000L, 20_000L)
    val OUTPOST_COST = Triple(100_000L, 50_000L, 50_000L)
    const val TURRET_RANGE = 10
    /** part 184: the Treasury and banner allowance (my_turf) */
    data class TurfInfo(val stone: Long, val wood: Long, val food: Long, val gold: Long, val banners: Int, val cap: Int, val cutOff: Int)

    /**
     * part 184: why a banner can't go at ([x], [y]), or null when it can (same rules as plant_banner): rank, walls,
     * the stronghold, touching connected land in the same district or a gate bridge we hold, the gate in the way,
     * cut supply lines, the banner cap and the Treasury.
     */
    fun bannerBlocker(x: Long, y: Long, canPlant: Boolean, allianceId: String, allianceTag: String, banners: List<TurfBanner>,
                      strongholds: List<Pair<Long, Long>>, gates: List<DistrictGate>, info: TurfInfo?): String? {
        if (!canPlant || allianceId.isBlank()) return "R4/R5 Rank Required"
        if (Districts.onWall(x, y)) return "Can't Build on a District Wall"
        val ours = banners.filter { it.allianceId == allianceId }
        val hasRoot = strongholds.isNotEmpty() || ours.any { it.kind == "OUTPOST" && !it.constructing && it.connected }
        if (!hasRoot) return "Raise Your Stronghold First"
        val slot = Districts.slot(x, y)
        fun near(ax: Long, ay: Long, reach: Int) = kotlin.math.abs(ax - x) <= reach && kotlin.math.abs(ay - y) <= reach
        val anchors = ours.filter { it.claimsLand && !it.constructing }
        val reachSame = anchors.any { it.connected && near(it.sqX.toLong(), it.sqY.toLong(), 2 * BANNER_RADIUS + 1) && Districts.slot(it.sqX.toLong(), it.sqY.toLong()) == slot } ||
            strongholds.any { (cx, cy) -> near(cx, cy, STRONGHOLD_RADIUS + BANNER_RADIUS + 1) && Districts.slot(cx, cy) == slot } ||
            gates.any { it.bridgeId == allianceId && (it.a == slot || it.b == slot) && near(it.x.toLong(), it.y.toLong(), 9 + BANNER_RADIUS + 1) }
        if (!reachSame) {
            val acrossSlot = anchors.firstOrNull { it.connected && near(it.sqX.toLong(), it.sqY.toLong(), 2 * BANNER_RADIUS + 1) }?.let { Districts.slot(it.sqX.toLong(), it.sqY.toLong()) }
                ?: strongholds.firstOrNull { (cx, cy) -> near(cx, cy, STRONGHOLD_RADIUS + BANNER_RADIUS + 1) }?.let { (cx, cy) -> Districts.slot(cx, cy) }
            if (acrossSlot != null && acrossSlot != slot) {
                val gate = gates.firstOrNull { (it.a == acrossSlot && it.b == slot) || (it.a == slot && it.b == acrossSlot) }
                    ?: return "A Wall Is in the Way"
                if (!gate.bridging) return if (gate.b == 5) "Sector 5 RvR Gate Locked" else "District Gate Locked (Opens during District War)"
                if (gate.holderTag == null || gate.holderTag != allianceTag) return "Must Capture Border Gate to Expand into ${Districts.NAMES.getOrElse(slot) { "Sector $slot" }}"
                return "Build Closer to the ${gate.name}"
            }
            if (anchors.any { !it.connected && near(it.sqX.toLong(), it.sqY.toLong(), 2 * BANNER_RADIUS + 1) }) return "Supply Line Disconnected from Stronghold"
            return "Must Touch Your Alliance's Land"
        }
        if (ours.any { near(it.sqX.toLong(), it.sqY.toLong(), BANNER_RADIUS) }) return "One of Your Banners Already Claims This Spot"
        if (info != null) {
            if (info.banners >= info.cap) return "All ${info.cap} Banners Are Up"
            val (s, w) = bannerCost(info.banners)
            if (info.stone < s || info.wood < w) return "Insufficient Stronghold Vault Resources"
        }
        return null
    }

    /** Militia guarding every banner; Turf Supremacy raises it (part 72). */
    const val BANNER_GUARD = 50_000L
    /** Duel points for burning a banner on Day 6 (part 70). */
    const val BURN_DUEL_POINTS = 15_000L
    /** Enemy banners whose land covers this square: any member may march on them to burn them (part 72). */
    fun rivalsAt(banners: List<TurfBanner>, allianceId: String, squareX: Long, squareY: Long): List<TurfBanner> =
        if (allianceId.isBlank()) emptyList() else banners.filter { it.allianceId != allianceId && (covers(it, squareX, squareY) ||
            // a cut-off rival banner holds no land, but it can still be burned where it stands
            (!it.connected && kotlin.math.abs(it.sqX - squareX) <= BANNER_RADIUS && kotlin.math.abs(it.sqY - squareY) <= BANNER_RADIUS)) }
    val PERKS = listOf("+15% city output while your castle stands on your turf", "+20% gathering on your turf's tiles",
        "+10% trap ATK at home", "Homeland Harvest and Turf Supremacy techs work here", "Alliance Resource Mine: safe, endless gathering")
}
