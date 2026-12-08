package com.example

import com.example.data.ISO_MAP_CONFIG
import com.example.data.RealmDecals
import com.example.data.RealmTiles
import com.example.ui.LivingWater
import com.example.ui.OverviewIso
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RealmAliveTest {
    @Test fun worldMapRoundTrips() {
        val s = OverviewIso.fit(1080f, 2200f)
        for ((x, y) in listOf(0f to 0f, 450f to 450f, 900f to 0f, 123f to 777f)) {
            val px = OverviewIso.screenX(x, y, s, 540f); val py = OverviewIso.screenY(x, y, s, 1100f)
            val (gx, gy) = OverviewIso.grid(px, py, s, 540f, 1100f)
            assertEquals(x, gx, 0.01f); assertEquals(y, gy, 0.01f)
        }
        // the centre of the realm sits in the middle of the screen; the diamond fits the width
        assertEquals(540f, OverviewIso.screenX(450f, 450f, s, 540f), 0.01f)
        assertEquals(1100f, OverviewIso.screenY(450f, 450f, s, 1100f), 0.01f)
        assertTrue(OverviewIso.WORLD_W * s <= 1080f)
    }

    @Test fun viewBoxMatchesTheScreenShape() {
        // a screen 1000 x 2000 world units: half 500 x 1000; its extent in squares on each axis
        val r = (500f / 64f + 1000f / 32f) / 2f
        val (hw, hh) = OverviewIso.viewHalfSize(r, r, 2f)
        assertEquals(500f, hw, 0.5f); assertEquals(1000f, hh, 0.5f)
    }

    @Test fun forestsAreRealWoods() {
        val n = ISO_MAP_CONFIG.GRID_SIZE
        val t = ByteArray(n * n) { ISO_MAP_CONFIG.T_MEADOW.toByte() }
        for (y in 100 until 160) for (x in 100 until 160) t[y * n + x] = ISO_MAP_CONFIG.T_FOREST.toByte()
        val d = RealmDecals.place(RealmTiles(t))
        var trees = 0
        for (i in 0 until d.gx.size) {
            val inWoods = d.gx[i] in 100f..160f && d.gy[i] in 100f..160f
            if (inWoods && d.sprite[i] in RealmDecals.PINE until RealmDecals.BUSH) trees++
        }
        // 3,600 forest squares: well over half carry a tree (the old 2 x 2 blocks gave at most 900)
        assertTrue("trees: $trees", trees > 2000)
    }

    @Test fun waterGlintsFlashAndSurfBreathes() {
        var on = 0
        for (k in 0 until 400) if (LivingWater.flash(k * 0.05f, 4f, 0.3f) > 0.5f) on++
        assertTrue("flash too long: $on", on in 10..120)         // bright only a short part of each cycle
        for (k in 0 until 100) {
            val a = LivingWater.surf(k * 0.1f, 0.5f); assertTrue(a in 0.05f..0.35f)
        }
        val h = LivingWater.hash01(3, 4, 31); assertTrue(h >= 0f && h < 1f)
    }

    @Test fun paintedSceneryShipsAndStandsOnItsBase() {
        assertEquals(32, RealmDecals.SPRITES.size)
        for (n in RealmDecals.SPRITES) {
            val f = listOf(java.io.File("src/main/assets/mapdecals/$n.webp"), java.io.File("app/src/main/assets/mapdecals/$n.webp"))
            assertTrue("$n.webp", f.any { it.exists() })
        }
        for (i in RealmDecals.SPRITES.indices) assertTrue(RealmDecals.anchorY(i) in 0.5f..1f)
        assertTrue(RealmDecals.isDetail(12)); assertTrue(!RealmDecals.isDetail(RealmDecals.FARM)); assertTrue(!RealmDecals.isDetail(0))
    }

    @Test fun farmsteadsRuinsAndRidgesAppear() {
        val n = ISO_MAP_CONFIG.GRID_SIZE
        val t = ByteArray(n * n) { i ->
            val x = i % n; val y = i / n
            (when { y < 300 -> ISO_MAP_CONFIG.T_MEADOW; y < 600 -> ISO_MAP_CONFIG.T_GRASS; else -> ISO_MAP_CONFIG.T_ROCK }).toByte()
        }
        val d = RealmDecals.place(RealmTiles(t))
        val farms = (0 until d.count).count { d.sprite[it] == RealmDecals.FARM }
        val ruins = (0 until d.count).count { d.sprite[it] == RealmDecals.RUIN }
        val ridges = (0 until d.count).count { d.sprite[it] in RealmDecals.RIDGE until RealmDecals.RIDGE + 3 }
        assertTrue("farms $farms", farms in 20..400)
        assertTrue("ruins $ruins", ruins in 5..300)
        assertTrue("ridges $ridges", ridges > 20)
        // farms only in meadows
        (0 until d.count).filter { d.sprite[it] == RealmDecals.FARM }.forEach { assertTrue(d.gy[it] < 300f) }
    }

    @Test fun realmZoomsOutToTheWorldMapView() {
        val w = 1080f; val h = 2200f; val d = 2.75f
        val z = com.example.data.IsoCamera.minZoomFor(w, h, d)
        // the realm map's screen at its furthest zoom spans the same world width as the World map's 6x view
        val realmSpan = w / (z * d * ISO_MAP_CONFIG.DP_PER_UNIT)
        val worldSpan = w / (OverviewIso.fit(w, h) * com.example.data.IsoCamera.WORLD_MAP_ZOOM)
        assertEquals(worldSpan, realmSpan, 1f)
        // about 155 squares across
        assertEquals(155f, realmSpan / ISO_MAP_CONFIG.TILE_WIDTH, 3f)
        // the World map opens centred where asked
        val s = OverviewIso.fit(w, h) * 6f
        val p = OverviewIso.panToCentre(300f, 500f, s)
        assertEquals(w / 2f, OverviewIso.screenX(300f, 500f, s, w / 2f + p.x), 0.5f)
        assertEquals(h / 2f, OverviewIso.screenY(300f, 500f, s, h / 2f + p.y), 0.5f)
    }

    @Test fun zoomedOutOnlyMarksYourAndYourAllianceCastles() {
        val pins = com.example.ui.StrategicPins; val ev = com.example.ui.EntityVisual
        val city = com.example.ui.PinGlyph.CITY
        assertTrue(pins.shows(city, ev.MINE)); assertTrue(pins.shows(city, ev.ALLY))
        assertTrue(!pins.shows(city, 0)); assertTrue(!pins.shows(city, ev.SHIELD))
        assertTrue(pins.shows(com.example.ui.PinGlyph.FORTRESS, 0)); assertTrue(pins.shows(com.example.ui.PinGlyph.BOSS, 0))
    }
}
