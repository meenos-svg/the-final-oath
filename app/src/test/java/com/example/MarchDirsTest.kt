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
        MarchPreview.setForTest(false)
        assertEquals("march_royalknight", Decor.marchSpriteFor("", mine = true))   // part 248: the default
        MarchPreview.setForTest(true)
        assertEquals("march_oathguard", Decor.marchSpriteFor("", mine = true))
        assertEquals("march_zombie", Decor.marchSpriteFor("ZOMBIE_HORDE", mine = false))
        val sheets = com.example.ui.marchSheets(listOf(com.example.data.WorldMarch(id = "1")))
        assertTrue(sheets.contains("march_oathguard_dirs"))
        assertTrue(com.example.ui.marchSheets(emptyList()).isEmpty())
    }

    @Test fun squadIsSharedOutByWhatWasSent() {   // part 239
        val T = MarchSquad.Troop.INFANTRY; val A = MarchSquad.Troop.ARCHERS; val C = MarchSquad.Troop.CAVALRY; val S = MarchSquad.Troop.SIEGE
        assertEquals(List(5) { T }, MarchSquad.troopSlots(1000, 0, 0, 0, slots = 5))
        assertEquals(List(5) { T }, MarchSquad.troopSlots(0, 0, 0, 0, slots = 5))
        assertEquals(listOf(T, T, T, T, A), MarchSquad.troopSlots(800, 0, 200, 0, slots = 5))
        assertEquals(listOf(T, T, T, A, A), MarchSquad.troopSlots(600, 0, 400, 0, slots = 5))
        // a small group still shows one soldier, taken from the biggest group; horsemen lead, archers follow
        assertEquals(listOf(C, T, T, T, A), MarchSquad.troopSlots(970, 20, 10, 0, slots = 5))
        assertEquals(listOf(C, T, S, A, A), MarchSquad.troopSlots(100, 100, 200, 100, slots = 5))
        assertEquals(21, MarchSquad.troopSlots(1, 1, 1, 1).size)
        // the squad is a leader then four rows of five: half archers fill the back two rows
        assertEquals(List(11) { T } + List(10) { A }, MarchSquad.troopSlots(500, 0, 500, 0))
        assertEquals(setOf(T, A, C, S), MarchSquad.troopSlots(1, 1, 1, 1).toSet())
        // the Royal Knight army has art for every kind (part 241); armies without it walk as their own unit
        assertEquals("march_royalarcher", Decor.troopSheet("march_royalknight", A))
        assertEquals("march_royalknight", Decor.troopSheet("march_royalknight", T))
        assertEquals("march_oathguard", Decor.troopSheet("march_oathguard", A))
        assertTrue(Decor.armySheetsOf("march_royalknight").containsAll(listOf("march_royalarcher_dirs", "march_royalcavalry_dirs", "march_royalcatapult_dirs")))
        listOf("march_royalarcher", "march_royalspear", "march_royalcavalry", "march_royalcatapult", "march_warrhino").forEach { b -> listOf("", "_front", "_back", "_dirs").forEach { s ->
            assertTrue("$b$s has a spec", Decor.ANIMS.containsKey("$b$s"))
            assertTrue("$b$s.webp is in assets", listOf(java.io.File("src/main/assets/decoranim/$b$s.webp"), java.io.File("app/src/main/assets/decoranim/$b$s.webp")).any { it.exists() })
        } }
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
        assertEquals(21, right.size)
        assertEquals(right.sortedBy { it.dy }, right)
        assertEquals("the leader walks out in front", right.maxOf { it.dx }, right.first { it.leader }.dx)
        val down = MarchSquad.layout(0f, 1f)
        assertTrue("heading down, the front is lowest on screen", down.last().dy > 0f)
        // part 240: formal rows, a leader then four ranks of five
        val ranks = down.filterNot { it.leader }.groupBy { kotlin.math.round(it.dy * 10) }
        assertEquals(4, ranks.size)
        assertTrue(ranks.values.all { it.size == 5 })
        assertEquals(21, down.map { it.phaseMs }.toSet().size)   // in step, but not robotically
        assertTrue(down.maxOf { it.phaseMs } < 50L)
        assertEquals(1, down.count { it.leader })
        assertEquals(down.maxByOrNull { it.dy }, down.first { it.leader })   // heading down, the leader is in front
        assertEquals("march_oathguard_leader_dirs", Decor.marchLeaderSheet("march_oathguard_dirs"))
        // part 241: the beast walks behind the last row
        val withBeast = MarchSquad.layout(0f, 1f, beast = true)
        assertEquals(22, withBeast.size)
        assertEquals(withBeast.minByOrNull { it.dy }, withBeast.first { it.beast })   // heading down, the beast is at the back
        assertEquals("march_royalcavalry", Decor.troopSheet("march_royalknight", MarchSquad.Troop.CAVALRY))
        assertEquals("march_royalcatapult", Decor.troopSheet("march_royalknight", MarchSquad.Troop.SIEGE))
        assertTrue(Decor.armySheetsOf("march_royalknight").contains("march_warrhino_dirs"))
        assertEquals(16, Decor.ANIMS.getValue("march_warrhino_dirs").dirs)
    }

    @Test fun squadStandsInOpenOrder() {   // part 243: room round each soldier, so troop kinds read at a glance
        val right = MarchSquad.layout(1f, 0f)
        val ranks = right.filterNot { it.leader }.map { it.dx }.distinct().sortedDescending()
        assertEquals(4, ranks.size)
        assertEquals(MarchSquad.RANK_GAP * MarchSquad.SPACING, ranks[0] - ranks[1], 0.01f)
        assertTrue("ranks are at least twice as far apart as before", ranks[0] - ranks[1] >= 2f * 0.5f * MarchSquad.SPACING)
        assertTrue("the leader is clear of the front rank", right.first { it.leader }.dx - ranks[0] > MarchSquad.SPACING)
        val beast = MarchSquad.layout(1f, 0f, beast = true).first { it.beast }
        assertTrue("the beast is clear of the last rank", ranks.last() - beast.dx > 1.5f * MarchSquad.SPACING)
    }

    @Test fun aTapOnAMarchingArmyFindsIt() {   // part 243
        val c = androidx.compose.ui.graphics.Color.White
        val a = com.example.ui.MarchVisual(10f, 10f, 30f, 10f, c, 0L, 1000L, timed = false, id = "a")
        val b = com.example.ui.MarchVisual(10f, 40f, 30f, 40f, c, 0L, 1000L, timed = false, id = "b")
        val scout = com.example.ui.MarchVisual(10f, 10f, 30f, 10f, c, 0L, 1000L, timed = true)
        fun at(gx: Float, gy: Float) = com.example.data.IsoPoint(com.example.data.IsoMath.worldX(gx, gy), com.example.data.IsoMath.worldY(gx, gy))
        // halfway, march a is at (20, 10)
        assertEquals("a", com.example.ui.tappedMarchId(listOf(scout, a, b), at(20f, 10f), 500L))
        assertEquals("b", com.example.ui.tappedMarchId(listOf(a, b), at(20.2f, 40.1f), 500L))
        assertEquals(null, com.example.ui.tappedMarchId(listOf(a, b), at(20f, 25f), 500L))   // open ground between them
        assertEquals(null, com.example.ui.tappedMarchId(listOf(scout), at(20f, 10f), 500L))   // scouts have no name tag
        assertEquals(null, com.example.ui.tappedMarchId(listOf(a), at(30f, 10f), 2000L))      // it has arrived
        val m = com.example.data.WorldMarch(id = "a", ownerName = "Aldric", allianceTag = "OATH", marchType = "GATHER")
        assertEquals("[OATH] Aldric", com.example.ui.marchOwnerLine(m))
        assertEquals("Gathering at", com.example.ui.marchPurpose(m))
    }

    @Test fun theWarRhinoWalks() {   // part 247
        val spec = Decor.ANIMS.getValue("march_warrhino_dirs")
        assertEquals(16, spec.frames); assertEquals(16, spec.cols); assertEquals(16, spec.dirs)
        listOf("", "_front", "_back").forEach { assertEquals(16, Decor.ANIMS.getValue("march_warrhino$it").frames) }
        val f = listOf(java.io.File("src/main/assets/decoranim/march_warrhino_dirs.webp"), java.io.File("app/src/main/assets/decoranim/march_warrhino_dirs.webp")).first { it.exists() }
        assertTrue("the walk sheet is a full 16 x 16 sheet, not the old still", f.length() > 200_000L)
    }

    @Test fun eachTroopKindKeepsItsOwnLines() {   // part 249: like the reference march
        // leader, then 7 horsemen, 9 foot, 4 archers (front to back)
        val kinds = listOf("hero") + List(7) { "cav" } + List(9) { "inf" } + List(4) { "arc" }
        val slots = MarchSquad.layout(1f, 0f, beast = true, kinds = kinds)
        assertEquals(22, slots.size)
        val soldiers = slots.filterNot { it.leader || it.beast }
        // no line mixes two kinds
        soldiers.groupBy { kotlin.math.round(it.dx * 10) }.values.forEach { line -> assertEquals(1, line.map { kinds[it.index] }.toSet().size) }
        // 7 horsemen take two lines (5 + 2), 9 foot two (5 + 4), 4 archers one
        assertEquals(5, soldiers.map { kotlin.math.round(it.dx * 10) }.toSet().size)
        // a wider gap between kinds than between lines of one kind
        fun front(k: String) = soldiers.filter { kinds[it.index] == k }.maxOf { it.dx }
        fun back(k: String) = soldiers.filter { kinds[it.index] == k }.minOf { it.dx }
        val within = MarchSquad.RANK_GAP * MarchSquad.SPACING
        assertEquals(MarchSquad.KIND_GAP * MarchSquad.SPACING, back("cav") - front("inf"), 0.01f)
        assertTrue(back("cav") - front("inf") > within)
        // the order is kept: horsemen in front, archers at the back, beast behind them all
        assertTrue(front("cav") > front("inf") && front("inf") > front("arc"))
        assertTrue(slots.first { it.beast }.dx < back("arc") - MarchSquad.SPACING)
        // and side by side they stand close
        val line = soldiers.filter { kinds[it.index] == "arc" }.map { it.dy }.sorted()
        assertEquals(MarchSquad.FILE_GAP * MarchSquad.SPACING * 0.5f, line[1] - line[0], 0.01f)
    }
}
