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
}
