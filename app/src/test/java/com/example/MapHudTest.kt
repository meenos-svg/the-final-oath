package com.example

import com.example.ui.MapHud
import org.junit.Assert.assertEquals
import org.junit.Test

class MapHudTest {
    @Test fun distanceHome() {
        assertEquals(0L, MapHud.distance(500, 500, 500, 500))
        assertEquals(5L, MapHud.distance(503, 504, 500, 500))
        assertEquals(141L, MapHud.distance(600, 600, 500, 500))
    }

    @Test fun returnLabel() {
        assertEquals("Home", MapHud.returnLabel(0))
        assertEquals("Home", MapHud.returnLabel(3))
        assertEquals("34 away", MapHud.returnLabel(34))
        assertEquals("12k away", MapHud.returnLabel(12_500))
    }
}
