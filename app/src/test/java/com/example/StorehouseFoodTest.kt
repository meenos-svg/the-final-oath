package com.example

import com.example.data.Fortifications
import org.junit.Assert.assertEquals
import org.junit.Test

class StorehouseFoodTest {
    @Test fun upkeepStopsAtTheStorehouse() {
        assertEquals(300_000L, Fortifications.foodAfterUpkeep(500_000L, -900_000L, 300_000L))   // drains to the safe amount
        assertEquals(1_000L, Fortifications.foodAfterUpkeep(1_000L, -50_000L, 300_000L))        // already below: nothing eaten
        assertEquals(450_000L, Fortifications.foodAfterUpkeep(500_000L, -50_000L, 300_000L))    // above safe: normal drain
        assertEquals(520_000L, Fortifications.foodAfterUpkeep(500_000L, 20_000L, 300_000L))     // net gain
    }
}
