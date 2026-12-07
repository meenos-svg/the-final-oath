package com.example

import com.example.data.Storehouse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StorehouseTest {
    @Test fun paysAllFourLikeTheServer() {
        assertEquals(listOf(1200L, 1200L, 900L, 420L), Storehouse.perHour(1200))
        assertEquals(listOf(2400L, 2400L, 1800L, 840L), Storehouse.perHour(2400))   // the Crownlands
        assertTrue(Storehouse.payoutText(1200).contains("Stronghold Treasury"))
    }
}
