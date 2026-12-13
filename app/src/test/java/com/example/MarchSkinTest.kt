package com.example

import com.example.data.Decor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MarchSkinTest {
    @Test fun everyMarchHasAnArmy() {
        // part 248: the Royal squad is everyone's default march
        assertEquals("march_royalknight", Decor.marchSprite(""))
        assertEquals("march_royalknight", Decor.marchSprite(null))
        assertEquals("march_royalknight", Decor.marchSprite("STANDARD_HOST"))
        assertEquals("march_royalknight", Decor.marchSprite("PHANTOM_RIDERS"))      // no art of its own yet
        assertEquals("march_zombie", Decor.marchSprite("ZOMBIE_HORDE"))
        assertEquals("march_infernal", Decor.marchSprite("INFERNAL_LEGION"))
        assertEquals("march_vanguard", Decor.marchSprite("ROYAL_VANGUARD"))
        assertEquals("march_royalknight", Decor.marchSprite("ROYAL_ARMY"))   // part 242
        listOf("march_standard", "march_zombie", "march_infernal", "march_vanguard", "march_royalknight").forEach {
            assertTrue(it, Decor.ANIMS.containsKey(it))
            val f = listOf(java.io.File("src/main/assets/decoranim/$it.webp"), java.io.File("app/src/main/assets/decoranim/$it.webp"))
            assertTrue("$it.webp is in assets", f.any { x -> x.exists() })
        }
    }

    @Test fun marchesOnTheMapLoadTheirSheets() {
        val ms = listOf(com.example.data.WorldMarch(id = "1", skin = "ZOMBIE_HORDE"), com.example.data.WorldMarch(id = "2"), com.example.data.WorldMarch(id = "3"))
        com.example.data.MarchPreview.setForTest(false)
        val sheets = com.example.ui.marchSheets(ms)
        assertEquals("march_zombie", sheets.first())
        // part 248: default marches load the whole Royal squad, and the old Standard Host not at all
        listOf("march_royalknight_dirs", "march_royalarcher_dirs", "march_royalcavalry_dirs", "march_royalcatapult_dirs", "march_warrhino_dirs").forEach { assertTrue(it, it in sheets) }
        assertTrue(sheets.none { it.startsWith("march_standard") })
        assertEquals(sheets.distinct(), sheets)
    }

    @Test fun aRoyalArmyMarchLoadsItsWholeSquad() {   // part 242: any lord's march with the skin, no admin preview needed
        com.example.data.MarchPreview.setForTest(false)
        val sheets = com.example.ui.marchSheets(listOf(com.example.data.WorldMarch(id = "1", skin = "ROYAL_ARMY")))
        listOf("march_royalknight_dirs", "march_royalarcher_dirs", "march_royalcavalry_dirs", "march_royalcatapult_dirs", "march_warrhino_dirs")
            .forEach { assertTrue(it, sheets.contains(it)) }
        assertEquals("march_royalknight", Decor.marchSpriteFor("ROYAL_ARMY", mine = false))
    }
}
