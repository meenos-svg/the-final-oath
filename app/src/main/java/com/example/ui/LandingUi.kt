package com.example.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.example.data.Decor
import com.example.data.LandingSpec
import com.example.data.RealmKingdom

/**
 * Part 202: which castles on the map are playing their teleport landing. A castle that landed in the last 30 s plays
 * once, from when this map first saw it (kept here, so a refresh doesn't restart it). Kept out of RealmMapScreen,
 * which is at the JVM's method-size limit.
 */
class Landings {
    private val seen = HashMap<String, Long>()

    private fun recent(k: RealmKingdom, now: Long): Boolean =
        k.teleportedAtEpochMs > 0L && now - k.teleportedAtEpochMs in -5_000L..Decor.LANDING_WINDOW_MS

    /** Map-clock time this castle's landing starts, or 0 when it has none to show. */
    fun start(k: RealmKingdom, now: Long): Long =
        if (!recent(k, now)) 0L else seen.getOrPut("${k.id}@${k.teleportedAtEpochMs}") {
            // part 205: a landing happening right now (not one found on a later refresh) gets its sound
            if (now - k.teleportedAtEpochMs < 6_000L) com.example.audio.GameAudio.sfx("teleport")
            now + 250L
        }

    fun spec(k: RealmKingdom, now: Long): LandingSpec? = if (recent(k, now)) Decor.landing(k.landingFx) else null

    /** Whether any castle may still be landing (the map then redraws every frame). */
    fun any(kingdoms: List<RealmKingdom>, now: Long): Boolean = kingdoms.any { recent(it, now) }

    /** Animated landing sheets the map needs right now. */
    fun sheets(kingdoms: List<RealmKingdom>, now: Long): List<String> =
        kingdoms.filter { recent(it, now) }.mapNotNull { Decor.landing(it.landingFx).anim }
}

/**
 * Whether the realm map redraws every frame: armies or scouts on the move, a castle landing, or (unless graphics are on
 * Low, part 206) wings and animated castle skins on screen. Kept out of RealmMapScreen (method-size limit).
 */
fun mapNeedsFrames(marching: Boolean, kingdoms: List<RealmKingdom>, landings: Landings, now: Long): Boolean =
    marching || landings.any(kingdoms, now) || Gfx.atmosphere || (Gfx.animate && kingdoms.any {
        it.wings.isNotBlank() || Decor.ANIMS.containsKey(Decor.castleSprite(it.castleSkin) ?: "")
    })

/** Part 204: the walking-army sheets the marches on the map need. */
fun marchSheets(marches: List<com.example.data.WorldMarch>): List<String> =
    (marches.flatMap { Decor.armySheetsOf(Decor.marchSprite(it.skin)) } +   // part 227: + its 3/4 clips; part 242: + its troop kinds and beast
        (if (com.example.data.MarchPreview.on && marches.isNotEmpty()) Decor.armySheetsOf(com.example.data.MarchPreview.SHEET) else emptyList()))   // part 235, 239: + troop kinds
        .filter { Decor.ANIMS.containsKey(it) }.distinct()

@Composable
fun rememberLandings(): Landings = remember { Landings() }
