package com.example

import com.example.data.WorldMarch
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OccupyTest {
    @Test fun onlyArrivedOccupationsHold() {
        assertTrue(WorldMarch(marchType = "OCCUPY", occupiedAtEpochMs = 1_000L).holding)
        assertFalse(WorldMarch(marchType = "OCCUPY").holding)                      // still on the way
        assertFalse(WorldMarch(marchType = "RAID", occupiedAtEpochMs = 1_000L).holding)
    }
}
