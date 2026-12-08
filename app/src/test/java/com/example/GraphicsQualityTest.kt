package com.example

import androidx.compose.ui.graphics.FilterQuality
import com.example.data.AnimSpec
import com.example.ui.Gfx
import com.example.ui.Quality
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GraphicsQualityTest {
    @After fun reset() = Gfx.set(Quality.MEDIUM, null)

    @Test fun startingLevelByPhone() {
        val gb = 1024L * 1024 * 1024
        assertEquals(Quality.LOW, Gfx.pick(lowRam = true, totalMemBytes = 8 * gb))
        assertEquals(Quality.LOW, Gfx.pick(lowRam = false, totalMemBytes = 2 * gb))
        assertEquals(Quality.MEDIUM, Gfx.pick(lowRam = false, totalMemBytes = 6 * gb))
        assertEquals(Quality.MEDIUM, Gfx.pick(lowRam = false, totalMemBytes = 0))   // unknown: Medium
    }

    @Test fun whatEachLevelDoes() {
        Gfx.set(Quality.LOW, null)
        assertFalse(Gfx.animate); assertFalse(Gfx.decals); assertEquals(33L, Gfx.frameDelayMs); assertEquals(FilterQuality.None, Gfx.sprite)
        Gfx.set(Quality.MEDIUM, null)
        assertTrue(Gfx.animate); assertTrue(Gfx.decals); assertEquals(0L, Gfx.frameDelayMs); assertEquals(FilterQuality.Low, Gfx.sprite)
        Gfx.set(Quality.HIGH, null)
        assertEquals(FilterQuality.High, Gfx.sprite); assertEquals(FilterQuality.Medium, Gfx.ground)
    }

    @Test fun lowShowsTheFirstFrame() {
        val sheet = AnimSpec(cols = 4, frames = 8, fps = 12f, pingPong = false)
        Gfx.set(Quality.LOW, null)
        assertEquals(0, if (Gfx.animate) sheet.index(5_000) else 0)
        Gfx.set(Quality.MEDIUM, null)
        assertTrue(sheet.index(250) > 0)
    }
}
