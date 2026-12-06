package com.example

import com.example.data.LabelSpace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LabelSpaceTest {
    @Test fun overlappingPlateDoesNotFit() {
        val s = LabelSpace()
        s.add(100f, 100f, 120f, 24f)
        assertFalse(s.fits(130f, 110f, 120f, 24f))       // same spot, shifted a little
        assertTrue(s.fits(100f, 140f, 120f, 24f))        // just below
        assertTrue(s.fits(300f, 100f, 120f, 24f))        // off to the side
    }

    @Test fun paddingKeepsAGap() {
        val s = LabelSpace()
        s.add(100f, 100f, 100f, 20f)                     // spans x 50..150, y 100..120
        assertFalse(s.fits(100f, 121f, 100f, 20f, pad = 2f))
        assertTrue(s.fits(100f, 123f, 100f, 20f, pad = 2f))
    }

    @Test fun resetClears() {
        val s = LabelSpace()
        s.add(0f, 0f, 50f, 20f)
        s.reset()
        assertEquals(0, s.count)
        assertTrue(s.fits(0f, 0f, 50f, 20f))
    }

    @Test fun fullSpaceStopsTracking() {
        val s = LabelSpace(capacity = 2)
        s.add(0f, 0f, 10f, 10f); s.add(100f, 0f, 10f, 10f); s.add(200f, 0f, 10f, 10f)
        assertEquals(2, s.count)
    }
}
