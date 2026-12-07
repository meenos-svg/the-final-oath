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

class CitadelSlotsTest {
    @Test fun citadelWorkFillsDispatchRows() {
        val e = com.example.data.PlayerEmpire(citadelJobsRunning = 1)
        val (_, military) = com.example.data.QuickFind.sections(e, 0L, emptyList())
        val rows = military.first { it.title == "Dispatches" }.rows
        org.junit.Assert.assertEquals("Working in the Alliance Citadel", rows.first().status)
    }
}
