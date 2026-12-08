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
}
