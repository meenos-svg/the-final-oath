package com.example

import com.example.data.MapView
import com.example.data.SERVER_MAP_SCALE
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MapViewTest {
    @Test fun boundsAroundCentre() {
        val b = MapView.bounds(150 to 100)
        val r = MapView.RADIUS
        assertArrayEquals(longArrayOf((150L - r) * SERVER_MAP_SCALE, (150L + r + 1) * SERVER_MAP_SCALE,
            (100L - r) * SERVER_MAP_SCALE, (100L + r + 1) * SERVER_MAP_SCALE), b)
    }

    @Test fun boundsStopAtTheEdge() {
        val b = MapView.bounds(10 to 5)
        assertTrue(b[0] == 0L && b[2] == 0L)
    }

    @Test fun stepSnapsToTheReloadGrid() {
        assertEquals(12 to 12, MapView.step(0 to 24))
        assertEquals(MapView.step(100 to 100), MapView.step(110 to 120))
        assertTrue(MapView.step(100 to 100) != MapView.step(125 to 100))
    }

    @Test fun reloadOnlyAfterMovingFar() {
        assertTrue(MapView.far(null, 0 to 0))
        assertFalse(MapView.far(100 to 100, 110 to 90))
        assertTrue(MapView.far(100 to 100, 100 + MapView.RELOAD_AFTER to 100))
    }
}
