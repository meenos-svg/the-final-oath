package com.example

import com.example.data.Districts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Part 170: the same geometry as the server's cf_district_slot / cf_on_wall. */
class DistrictsTest {
    @Test fun slots() {
        assertEquals("Northwatch", Districts.nameAt(100, 100))
        assertEquals("Frostcrag", Districts.nameAt(700, 100))
        assertEquals("Duskmarsh", Districts.nameAt(100, 700))
        assertEquals("Sunspire", Districts.nameAt(700, 700))
        assertEquals("The Crownlands", Districts.nameAt(451, 451))
        assertEquals(5, Districts.slot(300, 599)); assertEquals(1, Districts.slot(299, 300)); assertEquals(2, Districts.slot(600, 300))
        // the L-shapes wrap the Crownlands: north of it is Northwatch / Frostcrag, split at x = 450
        assertEquals(1, Districts.slot(449, 250)); assertEquals(2, Districts.slot(450, 250))
    }

    @Test fun walls() {
        assertTrue(Districts.onWall(450, 100)); assertTrue(Districts.onWall(100, 451))
        assertTrue(Districts.onWall(300, 450)); assertTrue(Districts.onWall(450, 599))
        assertFalse(Districts.onWall(450, 450))   // inside the Crownlands
        assertFalse(Districts.onWall(100, 100)); assertFalse(Districts.onWall(452, 100))
    }

    // part 171 (Step 2): march routes bend through gates
    private val open = com.example.data.RealmLayout.DEFAULT.gates
    private val geo = com.example.data.DistrictGeometry

    @Test fun sameDistrictGoesStraight() {
        assertTrue(geo.route(100f, 100f, 200f, 250f, open).isEmpty())
        assertEquals(kotlin.math.hypot(100f, 150f), geo.routeLength(100f, 100f, 200f, 250f, open), 0.01f)
    }

    @Test fun neighbourGoesThroughTheirGate() {
        val r = geo.route(400.5f, 100.5f, 500.5f, 100.5f, open)
        assertEquals(listOf("g12"), r.map { it.code })
        assertTrue(geo.routeLength(400.5f, 100.5f, 500.5f, 100.5f, open) > 100f)
    }

    @Test fun crownlandsNeedsAnImperialGate() {
        val r = geo.route(375.5f, 200.5f, 450.5f, 450.5f, open)
        assertEquals(listOf("i1"), r.map { it.code })
    }

    @Test fun diagonalTakesTwoGates() {
        val r = geo.route(100.5f, 100.5f, 800.5f, 800.5f, open)
        assertEquals(2, r.size)
    }

    @Test fun sealedGateForcesTheLongWay() {
        val noG12 = open.filter { it.code != "g12" }
        val r = geo.route(400.5f, 100.5f, 500.5f, 100.5f, noG12)
        assertTrue(r.isNotEmpty() && r.none { it.code == "g12" })
    }
}
