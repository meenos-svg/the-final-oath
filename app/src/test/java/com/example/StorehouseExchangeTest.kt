package com.example

import com.example.data.Exchange
import com.example.data.ExchangeState
import com.example.data.ResourceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StorehouseExchangeTest {
    // Storehouse Lv 12 on the live server (SQL 227 dry run)
    private val lv12 = ExchangeState(storehouseLevel = 12, baseTaxBps = 2313, quotaUsed = 0, quotaMax = 1_633_000, hardCap = 4_082_500)

    @Test fun matchesServerDryRun() {
        val a = Exchange.preview(lv12, ResourceType.FOOD, ResourceType.GOLD, 1_000_000)!!
        assertEquals(92_244L, a.output)
        val b = Exchange.preview(lv12.copy(quotaUsed = 1_000_000), ResourceType.TIMBER, ResourceType.STONE, 1_500_000)!!
        assertEquals(453_054L, b.output)
        assertTrue(b.surcharged)
    }

    @Test fun hardCapAndMax() {
        assertNull(Exchange.preview(lv12.copy(quotaUsed = 1_000_000), ResourceType.TIMBER, ResourceType.STONE, 5_000_000))
        assertEquals(4_082_500L, Exchange.maxByCap(lv12, ResourceType.FOOD))
        assertEquals(1_633_000L, Exchange.maxClean(lv12, ResourceType.TIMBER))
        assertEquals(489_900L, Exchange.maxByCap(lv12, ResourceType.GOLD))
    }

    @Test fun ratioAndErrors() {
        assertEquals("8.3 Food : 1 Gold", Exchange.ratio(ResourceType.FOOD, ResourceType.GOLD))
        assertEquals("1 Gold : 8.3 Food", Exchange.ratio(ResourceType.GOLD, ResourceType.FOOD))
        assertEquals("Not enough open Food.", Exchange.cleanError("INSUFFICIENT_OPEN_RESOURCES: Not enough open Food."))
        assertEquals("Pick two different resources.", Exchange.cleanError("Pick two different resources."))
    }
}
