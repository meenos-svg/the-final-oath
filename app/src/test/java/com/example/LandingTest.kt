package com.example

import com.example.data.Decor
import com.example.data.DecorKind
import com.example.data.PlayerRow
import com.example.data.toKingdom
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LandingTest {
    @Test fun teleportSlotAndDefault() {
        assertEquals(DecorKind.TELEPORT, DecorKind.of("TELEPORT"))
        assertEquals(Decor.ARCANE_LANDING, Decor.landing(""))
        assertEquals(Decor.ARCANE_LANDING, Decor.landing(null))
        assertEquals(Decor.ARCANE_LANDING, Decor.landing("SOMETHING_NEW"))   // unknown effects fall back, never crash
        assertNull(Decor.ARCANE_LANDING.anim)
        assertTrue(Decor.ARCANE_LANDING.impactAt in 0f..1f)
    }

    @Test fun kingdomCarriesItsLanding() {
        val k = PlayerRow(id = "a", username = "Lord", teleportedAt = "2026-12-08T00:30:00Z",
            decorEquipped = mapOf("TELEPORT" to "ARCANE_LANDING")).toKingdom()
        assertEquals("ARCANE_LANDING", k.landingFx)
        assertTrue(k.teleportedAtEpochMs > 0)
        assertEquals(0L, PlayerRow(id = "b", username = "Other").toKingdom().teleportedAtEpochMs)
    }

    @Test fun landingPlaysOnceFromFirstSight() {
        val l = com.example.ui.Landings()
        val k = com.example.data.RealmKingdom(id = "a", teleportedAtEpochMs = 1_000_000L)
        assertEquals(0L, l.start(k, 1_000_000L + 60_000L))                 // landed a minute ago: nothing
        val s = l.start(k, 1_002_000L)
        assertEquals(1_002_250L, s)
        assertEquals(s, l.start(k, 1_010_000L))                              // the same landing keeps its start
        assertTrue(l.any(listOf(k), 1_002_000L))
        assertEquals(emptyList<String>(), l.sheets(listOf(k), 1_002_000L))  // Arcane Landing is drawn in code
    }

    @Test fun meteorStrike() {
        val m = Decor.landing("METEOR_LANDING")
        assertEquals("fx_meteor", m.anim)
        val sheet = Decor.ANIMS.getValue("fx_meteor")
        assertEquals(36, sheet.frames); assertEquals(6, sheet.rows)
        assertEquals(sheet.frames * 1000L / 12, m.durationMs)            // the sheet plays exactly once
        val k = com.example.data.RealmKingdom(id = "m", teleportedAtEpochMs = 5_000L, landingFx = "METEOR_LANDING")
        assertEquals(listOf("fx_meteor"), com.example.ui.Landings().sheets(listOf(k), 6_000L))
    }
}
