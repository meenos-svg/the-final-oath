package com.example

import com.example.data.ISO_MAP_CONFIG
import com.example.data.RealmTiles
import com.example.ui.GroundBaker
import com.example.ui.GroundDetail
import com.example.ui.GroundTextures
import com.example.ui.Quality
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GroundDetailTest {
    private fun rgb(c: Int) = Triple((c shr 16) and 0xFF, (c shr 8) and 0xFF, c and 0xFF)

    @Test fun sharperGroundByLevel() {
        assertEquals(0f, GroundDetail.finePx(Quality.LOW), 0f)
        assertTrue(GroundDetail.finePx(Quality.HIGH) > GroundDetail.finePx(Quality.MEDIUM))
        assertTrue(GroundDetail.finePx(Quality.MEDIUM) > GroundBaker.CHUNK_PX)
        assertTrue(GroundDetail.fullColour(Quality.HIGH)); assertFalse(GroundDetail.fullColour(Quality.MEDIUM))
    }

    @Test fun sharpGroundStaysInBudget() {
        val mb = 1024L * 1024
        assertTrue(GroundDetail.chunkBytes(Quality.HIGH) * GroundDetail.fineCapacity(Quality.HIGH) <= 125 * mb)
        assertTrue(GroundDetail.chunkBytes(Quality.MEDIUM) * GroundDetail.fineCapacity(Quality.MEDIUM) <= 60 * mb)
    }

    @Test fun smoothSamplingBlendsNeighbours() {
        // 2 x 2 texture: black, white / black, white
        val px = intArrayOf(0xFF000000.toInt(), 0xFFFFFFFF.toInt(), 0xFF000000.toInt(), 0xFFFFFFFF.toInt())
        assertEquals(0xFF000000.toInt(), GroundBaker.sample(px, 2, 0.2f, 0.2f, smooth = false))
        val mid = rgb(GroundBaker.sample(px, 2, 1.0f, 0.5f, smooth = true)).first   // halfway between the two
        assertTrue(mid in 120..135)
        // wraps round the edges
        assertEquals(GroundBaker.sample(px, 2, 0.5f, 0.5f, false), GroundBaker.sample(px, 2, 2.5f, -1.5f, false))
    }

    @Test fun mixGoesBetween() {
        val a = 0xFF000000.toInt(); val b = 0xFF6496C8.toInt()
        assertEquals(a, GroundBaker.mix(a, b, 0f)); assertEquals(b, GroundBaker.mix(a, b, 1f))
        assertEquals(Triple(50, 75, 100), rgb(GroundBaker.mix(a, b, 0.5f)))
    }

    @Test fun theTextureNoLongerRepeatsInAGrid() {
        val ts = 64
        var seed = 12345
        val tex = GroundTextures(ts, Array(GroundTextures.COUNT) { IntArray(ts * ts) { seed = seed * 1103515245 + 12345; (0xFF shl 24) or ((seed ushr 8) and 0xFFFFFF) } })
        val tiles = RealmTiles(ByteArray(ISO_MAP_CONFIG.GRID_SIZE * ISO_MAP_CONFIG.GRID_SIZE) { ISO_MAP_CONFIG.T_MEADOW.toByte() })
        // a row of ground in the middle of the realm, and the same row one full texture repeat to the right
        val y = ISO_MAP_CONFIG.GRID_SIZE * ISO_MAP_CONFIG.HALF_H
        val w = 64
        val a = IntArray(w); val b = IntArray(w)
        GroundBaker.bake(tiles, tex, 0f, y, 8f, w, 1, a)
        GroundBaker.bake(tiles, tex, GroundBaker.TEX_WORLD, y, 8f, w, 1, b)
        val same = (0 until w).count { a[it] == b[it] }
        assertTrue("repeat still lines up: $same of $w", same < w / 4)
    }

    @Test fun everyTerrainHasItsPaintedTexture() {
        assertEquals(10, GroundTextures.COUNT)
        for (n in listOf("grass", "meadow", "forest", "savanna", "dirt", "rocky", "sand", "water", "blacksoil", "lava")) {
            val f = listOf(java.io.File("src/main/assets/mapground/tex_$n.webp"), java.io.File("app/src/main/assets/mapground/tex_$n.webp"))
            assertTrue("tex_$n.webp", f.any { it.exists() })
        }
    }

    @Test fun sharpGroundBakesOnSeveralCores() {
        assertEquals(2, GroundDetail.fineWorkers(2)); assertEquals(6, GroundDetail.fineWorkers(8)); assertEquals(6, GroundDetail.fineWorkers(16))
        assertTrue(GroundDetail.PREFETCH_FROM_SCALE < GroundDetail.FINE_FROM_SCALE)
    }
}
