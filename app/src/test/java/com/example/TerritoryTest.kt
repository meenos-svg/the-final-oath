package com.example

import com.example.data.Territory
import com.example.data.TurfBanner
import com.example.data.WorldSpawn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TerritoryTest {
    private val b = TurfBanner(id = "b", allianceId = "A", realmId = "r", gx = 129, gy = 129)   // square 21.5

    @Test fun bannersCover9x9Tiles() {
        assertEquals(129, Territory.tileOf(21))
        // part 181: a banner claims 7 squares each way (15 x 15)
        assertTrue(Territory.covers(b, 21, 21)); assertTrue(Territory.covers(b, 28, 14)); assertFalse(Territory.covers(b, 29, 21))
        assertFalse(Territory.covers(b.copy(connected = false), 21, 21))   // cut off from the stronghold: no land
    }

    @Test fun ownTurfOnly() {
        assertTrue(Territory.inTurf(listOf(b), "A", 21, 21))
        assertFalse(Territory.inTurf(listOf(b), "B", 21, 21)); assertFalse(Territory.inTurf(listOf(b), "", 21, 21))
        assertFalse(Territory.inTurf(listOf(b), "A", 30, 30))
    }

    @Test fun rivalBannersCanBeBurned() {   // part 72
        assertEquals(listOf(b), Territory.rivalsAt(listOf(b), "B", 21, 21))
        assertTrue(Territory.rivalsAt(listOf(b), "A", 21, 21).isEmpty())   // our own
        assertTrue(Territory.rivalsAt(listOf(b), "", 21, 21).isEmpty())    // no alliance
        assertTrue(Territory.rivalsAt(listOf(b), "B", 30, 30).isEmpty())
    }

    @Test fun mineName() {
        assertEquals("Alliance Wood Mine", WorldSpawn(kind = "TILE", resource = "TIMBER", allianceId = "A").name)
        assertEquals("Stone tile Lv 3", WorldSpawn(kind = "TILE", resource = "STONE", level = 3).name)
    }

    @Test fun strongholdTurfAndTouchingBanners() {
        val sh = listOf(201L to 114L)
        assertTrue(Territory.inTurf(emptyList(), "A", 211, 104, sh))     // 10 squares out: still ours (21 x 21)
        assertFalse(Territory.inTurf(emptyList(), "A", 212, 114, sh))    // 11 out: not
        assertTrue(Territory.touchesLand(emptyList(), "A", 219, 114, sh))  // banner land would touch the stronghold's
        assertFalse(Territory.touchesLand(emptyList(), "A", 220, 114, sh))
        assertTrue(Territory.touchesLand(emptyList(), "A", 50, 50))       // no land yet: anywhere
        assertTrue(Territory.touchesLand(listOf(b), "A", 36, 21))          // next to our banner at square 21
        assertFalse(Territory.touchesLand(listOf(b), "A", 37, 21))
    }

    @Test fun claimsStopAtWalls() {   // part 181
        val sh = listOf(445L to 100L)   // Northwatch, 5 squares from the Frostcrag wall
        assertTrue(Territory.inTurf(emptyList(), "A", 449, 100, sh))     // the wall's own side
        assertFalse(Territory.inTurf(emptyList(), "A", 452, 100, sh))    // across the wall: not ours
        assertFalse(Territory.touchesLand(emptyList(), "A", 455, 100, sh))   // a banner can't chain across without a gate
    }
}
