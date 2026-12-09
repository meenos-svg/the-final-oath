package com.example

import com.example.data.AllianceGifts
import com.example.data.Bosses
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AllianceGiftsTest {
    @Test fun tiersMatchRallyBosses() {
        assertEquals(5, AllianceGifts.TIERS.size)
        AllianceGifts.TIERS.forEachIndexed { i, t ->
            assertEquals(Bosses.ALL[i].name, t.boss)
            assertEquals(Bosses.ALL[i].chest, t.name)
        }
    }

    @Test fun contentsAndLabels() {
        assertEquals("15.0K Food · 15.0K Wood · 1× 5m speed-up", AllianceGifts.contents(AllianceGifts.TIERS[0]))
        assertTrue(AllianceGifts.contents(AllianceGifts.TIERS[4]).endsWith("2× 60m speed-ups · 1 Legendary material"))
        assertEquals("1 Alliance Gift", AllianceGifts.label(1))
        assertEquals("3 Alliance Gifts", AllianceGifts.label(3))
    }
}
