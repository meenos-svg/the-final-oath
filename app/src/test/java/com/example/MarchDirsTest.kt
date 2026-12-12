package com.example

import com.example.data.Decor
import com.example.data.MarchPreview
import com.example.data.MarchSquad
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MarchDirsTest {
    @After fun off() = MarchPreview.setForTest(false)

    @Test fun headingPicksTheRowClockwiseFromRight() {
        assertEquals(0, Decor.marchDirIndex(1f, 0f))      // right
        assertEquals(4, Decor.marchDirIndex(0f, 1f))      // down (y points down, so clockwise)
        assertEquals(8, Decor.marchDirIndex(-1f, 0f))     // left
        assertEquals(12, Decor.marchDirIndex(0f, -1f))    // up
        assertEquals(2, Decor.marchDirIndex(1f, 1f))      // down-right
        assertEquals(15, Decor.marchDirIndex(1f, -0.2f))  // a little above right
        assertEquals(0, Decor.marchDirIndex(0f, 0f))
    }

    @Test fun aDirectionSheetIsUsedForEveryHeadingAndNeverMirrored() {
        val has = { n: String -> n.startsWith("march_oathguard") }
        assertEquals("march_oathguard_dirs" to false, Decor.marchFacing("march_oathguard", -2f, 1f, has))
        assertEquals("march_oathguard_dirs" to false, Decor.marchFacing("march_oathguard", -2f, 0.1f, has))
        val spec = Decor.ANIMS.getValue("march_oathguard_dirs")
        assertEquals(16, spec.rows); assertEquals(16, spec.cols); assertEquals(16, spec.frames)
        assertEquals(4, Decor.ANIMS.getValue("march_oathguard").rows)
        // the sheet in assets matches the spec: 16 x 16 cells of 192 px
        val f = listOf(java.io.File("src/main/assets/decoranim/march_oathguard_dirs.webp"), java.io.File("app/src/main/assets/decoranim/march_oathguard_dirs.webp")).first { it.exists() }
        val bytes = f.readBytes()
        // WebP VP8X header stores (width-1) and (height-1) as 24-bit little-endian at bytes 24..29
        val w = 1 + ((bytes[24].toInt() and 255) or ((bytes[25].toInt() and 255) shl 8) or ((bytes[26].toInt() and 255) shl 16))
        val h = 1 + ((bytes[27].toInt() and 255) or ((bytes[28].toInt() and 255) shl 8) or ((bytes[29].toInt() and 255) shl 16))
        assertEquals(16 * 192, w); assertEquals(16 * 192, h)
        listOf("march_oathguard", "march_oathguard_front", "march_oathguard_back", "march_oathguard_dirs").forEach {
            val f = listOf(java.io.File("src/main/assets/decoranim/$it.webp"), java.io.File("app/src/main/assets/decoranim/$it.webp"))
            assertTrue("$it.webp is in assets", f.any { x -> x.exists() })
        }
    }

    @Test fun previewOnlyChangesMyOwnMarches() {
        assertEquals("march_standard", Decor.marchSpriteFor("", mine = true))
        MarchPreview.setForTest(true)
        assertEquals("march_oathguard", Decor.marchSpriteFor("", mine = true))
        assertEquals("march_zombie", Decor.marchSpriteFor("ZOMBIE_HORDE", mine = false))
        val sheets = com.example.ui.marchSheets(listOf(com.example.data.WorldMarch(id = "1")))
        assertTrue(sheets.contains("march_oathguard_dirs"))
        assertTrue(com.example.ui.marchSheets(emptyList()).isEmpty())
    }

    @Test fun previewCanWalkAsTheRoyalKnight() {   // part 238
        MarchPreview.setForTest(true, "march_royalknight")
        assertEquals("march_royalknight", Decor.marchSpriteFor("", mine = true))
        val sheets = com.example.ui.marchSheets(listOf(com.example.data.WorldMarch(id = "1")))
        assertTrue(sheets.contains("march_royalknight_dirs"))
        listOf("", "_front", "_back", "_dirs").forEach { s ->
            assertTrue("march_royalknight$s has an animation spec", Decor.ANIMS.containsKey("march_royalknight$s"))
        }
        assertEquals(16, Decor.ANIMS.getValue("march_royalknight_dirs").dirs)
    }

    @Test fun squadFacesItsHeadingAndDrawsFarToNear() {
        val right = MarchSquad.layout(1f, 0f)
        assertEquals(5, right.size)
        assertEquals(right.sortedBy { it.dy }, right)
        assertTrue("the leader is out in front", right.maxOf { it.dx } > 25f)
        val down = MarchSquad.layout(0f, 1f)
        assertTrue("heading down, the leader is lowest on screen", down.last().dy > 0f)
        assertEquals(5, down.map { it.phaseMs }.toSet().size)   // no lockstep
        assertEquals(1, down.count { it.leader })
        assertEquals(down.maxByOrNull { it.dy }, down.first { it.leader })   // heading down, the leader is in front
        assertEquals("march_oathguard_leader_dirs", Decor.marchLeaderSheet("march_oathguard_dirs"))
    }
}
