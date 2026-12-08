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

    @Test fun weatherByLevel() {
        Gfx.set(Quality.LOW, null)
        assertFalse(Gfx.atmosphere); assertFalse(Gfx.ambience)
        Gfx.set(Quality.MEDIUM, null)
        assertTrue(Gfx.atmosphere); assertFalse(Gfx.ambience)
        Gfx.set(Quality.HIGH, null)
        assertTrue(Gfx.atmosphere); assertTrue(Gfx.ambience)
    }

    @Test fun highKeepsTheMapAnimating() {
        val landings = com.example.ui.Landings()
        Gfx.set(Quality.LOW, null)
        assertFalse(com.example.ui.mapNeedsFrames(false, emptyList(), landings, 0L))
        Gfx.set(Quality.MEDIUM, null)   // part 212: living water keeps Medium moving too
        assertTrue(com.example.ui.mapNeedsFrames(false, emptyList(), landings, 0L))
        Gfx.set(Quality.HIGH, null)
        assertTrue(com.example.ui.mapNeedsFrames(false, emptyList(), landings, 0L))
    }

    @Test fun weatherIsSteadyAndOnScreen() {
        val a = com.example.ui.MapAtmosphere
        assertEquals(a.hash(3, 7), a.hash(3, 7), 0f)
        for (i in 0 until 200) { val v = a.hash(i, 9); assertTrue(v >= 0f && v < 1f) }
        assertEquals(10f, a.wrap(-90f, 100f), 1e-3f)
        for (e in a.embers) for (t in listOf(0f, 13.7f, 999f)) {
            val p = a.emberAt(e, t, 1080f, 2400f, 2.75f)
            assertTrue(p.x in 0f..1080f && p.y in 0f..2400f)
        }
    }

    @Test fun mipmapsOnlyOnHigh() {
        Gfx.set(Quality.MEDIUM, null); assertFalse(Gfx.mipmaps)
        Gfx.set(Quality.LOW, null); assertFalse(Gfx.mipmaps)
        Gfx.set(Quality.HIGH, null); assertTrue(Gfx.mipmaps)
        assertEquals(0, Gfx.mipCount())   // nothing loaded in tests; switching levels with no art is safe
    }

    @Test fun castShadowsFallDownRight() {
        val s = com.example.ui.CastShadow
        assertEquals(0f, s.alpha(Quality.LOW), 0f)
        assertTrue(s.alpha(Quality.HIGH) > s.alpha(Quality.MEDIUM))
        val (x, y) = s.project(0f, -100f)          // the top of a tower 100 up
        assertTrue(x > 0f && y > 0f)               // lands right of and below the feet
        assertTrue(y < 100f)                       // flattened
        val (fx, fy) = s.project(0f, 0f)           // the feet stay put
        assertEquals(0f, fx, 1e-6f); assertEquals(0f, fy, 1e-6f)
    }
}
