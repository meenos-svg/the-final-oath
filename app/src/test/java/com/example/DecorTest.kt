package com.example

import com.example.data.Decor
import com.example.data.DecorKind
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Part 142: the my_decor payload and bonus labels. */
class DecorTest {
    private val json = """{
      "equipped": {"FRAME": "MOONLIT_SILVER"}, "free_testing": true, "score": 1000,
      "bonus": {"hp": 4, "march": 4, "atk": 0},
      "items": [
        {"key":"IRON_OATH","kind":"FRAME","title":"Iron Oath","blurb":"","own_stat":null,"own_pct":0,"use_stat":null,"use_pct":0,
         "use2_stat":null,"use2_pct":0,"score":0,"source":"Every lord","is_default":true,"owned":true,"permanent":true,"until":null,"shards":0,"equipped":false},
        {"key":"MOONLIT_SILVER","kind":"FRAME","title":"Moonlit Silver","blurb":"Moons","own_stat":"march","own_pct":1,"use_stat":"march","use_pct":3,
         "use2_stat":null,"use2_pct":0,"score":400,"source":"Decorations Store","is_default":false,"owned":true,"permanent":true,"until":null,"shards":0,"equipped":true},
        {"key":"BONE_LEGION","kind":"MARCH","title":"Bone Legion","blurb":"","own_stat":"hp","own_pct":1,"use_stat":"hp","use_pct":3,
         "use2_stat":"march","use2_pct":2,"score":1000,"source":"Monster Hunt event","is_default":false,"owned":true,"permanent":false,
         "until":"2026-12-08T12:00:00+00:00","shards":10,"equipped":false},
        {"key":"FROST_CITADEL","kind":"CASTLE","title":"Frost Citadel","blurb":"","own_stat":"hp","own_pct":1,"use_stat":"def","use_pct":3,
         "use2_stat":null,"use2_pct":0,"score":1500,"source":"Gem Shop","is_default":false,"owned":false,"permanent":false,"until":null,"shards":0,"equipped":false},
        {"key":"X","kind":"HAT"}]
    }"""

    @Test fun parsesItemsAndEquipped() {
        val s = Decor.parse(Json.parseToJsonElement(json) as JsonObject)
        assertEquals(4, s.items.size)
        assertTrue(s.freeTesting)
        assertEquals(1000L, s.score)
        assertEquals(4, s.bonus["hp"])
        assertEquals("MOONLIT_SILVER", s.equipped(DecorKind.FRAME)!!.key)
        assertEquals("BONE_LEGION", s.of(DecorKind.MARCH).single().key)
        assertNull(s.equipped(DecorKind.WINGS))
        assertEquals(2, s.ownedCount(DecorKind.FRAME))
        assertEquals(0, s.ownedCount(DecorKind.CASTLE))
        val bone = s.of(DecorKind.MARCH).single()
        assertFalse(bone.permanent)
        assertTrue(bone.untilMs!! > 0)
        assertEquals(listOf("Troop HP +3%", "March speed +2%"), bone.useTexts)
        assertEquals("Troop HP +1%", bone.ownText)
        assertNull(s.of(DecorKind.FRAME).first().ownText)
    }

    @Test fun statNames() {
        assertEquals("Rally capacity +5%", Decor.bonusText("rally_cap", 5))
        assertEquals("Troop defense", Decor.statName("def"))
        assertEquals(6, DecorKind.entries.size)   // part 202: + Teleport
    }

    @Test fun bullishnessArt() {
        assertEquals("skin_bull", Decor.castleSprite("BULL_KEEP"))
        assertEquals("wings_bull", Decor.wingsSprite("BULL_WINGS"))
        assertEquals("frame_bull", Decor.frameArt("BULL_FRAME"))
        assertEquals("bubble_bull", Decor.bubbleArt("BULL_BUBBLE"))
        assertNull(Decor.frameArt("WYRMSCALE"))
        listOf("skin_bull", "wings_bull", "frame_bull", "bubble_bull").forEach { assertTrue(Decor.ANIMS.containsKey(it)) }
    }

    @Test fun crownedHeartArt() {
        assertEquals("skin_heart", Decor.castleSprite("HEART_KEEP"))
        assertEquals("wings_heart", Decor.wingsSprite("HEART_WINGS"))
        assertEquals("frame_heart", Decor.frameArt("HEART_FRAME"))
        assertEquals("bubble_heart", Decor.bubbleArt("HEART_BUBBLE"))
        listOf("skin_heart", "wings_heart", "frame_heart", "bubble_heart").forEach { assertTrue(Decor.ANIMS.containsKey(it)) }
        assertEquals(Decor.CROWNED_HEART, Decor.setOf("HEART_FRAME"))
        assertEquals("Crowned Heart", Decor.setName("HEART_WINGS"))
        assertEquals("Bullishness", Decor.setName("BULL_KEEP"))
        assertNull(Decor.setOf("FROST_CITADEL"))
    }

    @Test fun glimmerwoodArt() {
        assertEquals("skin_fairy", Decor.castleSprite("FAIRY_KEEP"))
        assertEquals("wings_fairy", Decor.wingsSprite("FAIRY_WINGS"))
        assertEquals("frame_fairy", Decor.frameArt("FAIRY_FRAME"))
        assertEquals("bubble_fairy", Decor.bubbleArt("FAIRY_BUBBLE"))
        listOf("skin_fairy", "wings_fairy", "frame_fairy", "bubble_fairy").forEach { assertTrue(Decor.ANIMS.containsKey(it)) }
        assertEquals("Glimmerwood", Decor.setName("FAIRY_BUBBLE"))
    }

    @Test fun jadeSkyArt() {
        assertEquals("skin_jade", Decor.castleSprite("JADE_KEEP"))
        assertEquals("wings_jade", Decor.wingsSprite("JADE_WINGS"))
        assertEquals("frame_jade", Decor.frameArt("JADE_FRAME"))
        assertEquals("bubble_jade", Decor.bubbleArt("JADE_BUBBLE"))
        listOf("skin_jade", "wings_jade", "frame_jade", "bubble_jade").forEach { assertTrue(Decor.ANIMS.containsKey(it)) }
        assertEquals("Jade Sky", Decor.setName("JADE_KEEP"))
    }

    @Test fun zombieGolemArt() {
        assertEquals("skin_zombie", Decor.castleSprite("ZOMBIE_KEEP"))
        assertEquals("skin_oath", Decor.castleSprite("OATH_KEEP"))
        assertTrue(Decor.skinAura("OATH_KEEP") != null)
        assertTrue(Decor.ANIMS.containsKey("skin_oath"))
        val spec = Decor.ANIMS["skin_zombie"]!!
        assertEquals(33, spec.frames); assertEquals(6, spec.rows)
        assertTrue(Decor.skinAura("ZOMBIE_KEEP") != null)
        // the sheet in assets is 6 x 6 cells of 240 px
        val f = listOf(java.io.File("src/main/assets/decoranim/skin_zombie.webp"), java.io.File("app/src/main/assets/decoranim/skin_zombie.webp")).firstOrNull { it.exists() }
        assertTrue("skin_zombie.webp is in assets", f != null)
        assertEquals("wings_zombie", Decor.wingsSprite("ZOMBIE_WINGS"))
        assertEquals("frame_zombie", Decor.frameArt("ZOMBIE_FRAME"))
        assertEquals("bubble_zombie", Decor.bubbleArt("ZOMBIE_BUBBLE"))
        listOf("wings_zombie", "frame_zombie", "bubble_zombie").forEach { assertTrue(Decor.ANIMS.containsKey(it)) }
        assertTrue(Decor.ANIMS.getValue("wings_zombie").pingPong)
        assertEquals("Zombie Golem", Decor.setName("ZOMBIE_BUBBLE"))
    }

    @Test fun animFrames() {
        val loop = com.example.data.AnimSpec(cols = 8, frames = 64, fps = 12f, pingPong = false)
        assertEquals(0, loop.index(0))
        assertEquals(12, loop.index(1000))
        assertEquals(0, loop.index(64_000L / 12 + 1))          // wraps straight back after the last frame
        assertEquals(8, loop.rows)
        val pp = com.example.data.AnimSpec(cols = 6, frames = 18, fps = 12f, pingPong = true)
        val seq = (0 until 40).map { pp.index((it * 1000L + 500) / 12) }
        assertEquals(17, seq[17]); assertEquals(16, seq[18]); assertEquals(0, seq[34]); assertEquals(1, seq[35])
        // never jumps by more than one frame
        seq.zipWithNext().forEach { (a, b) -> assertTrue(kotlin.math.abs(a - b) <= 1) }
    }

    @Test fun animFramesStepOnRealClockTimes() {
        val spec = com.example.data.AnimSpec(cols = 8, frames = 64, fps = 12f, pingPong = false)
        val t0 = 1_796_500_000_000L   // an epoch time in late 2026
        val seq = (0 until 30).map { spec.index(t0 + it * 1000L / 12 + 40) }
        assertEquals(30, seq.toSet().size)   // a new frame every 1/12 s
        seq.zipWithNext().forEach { (a, b) -> assertEquals((a + 1) % 64, b) }
    }

    @Test
    fun `marches face the way they head`() {
        val all = setOf("march_standard", "march_standard_front", "march_standard_back")
        val has = { n: String -> n in all }
        assertEquals("march_standard_front" to false, Decor.marchFacing("march_standard", 2f, 1f, has))   // down-right
        assertEquals("march_standard_front" to true, Decor.marchFacing("march_standard", -2f, 1f, has))   // down-left
        assertEquals("march_standard_back" to false, Decor.marchFacing("march_standard", -2f, -1f, has))  // up-left
        assertEquals("march_standard_back" to true, Decor.marchFacing("march_standard", 2f, -1f, has))    // up-right
        assertEquals("march_standard" to true, Decor.marchFacing("march_standard", -2f, 0.1f, has))       // sideways
        // a skin without 3/4 clips keeps its side view
        assertEquals("march_zombie" to false, Decor.marchFacing("march_zombie", 2f, 1f, has))
        for (n in all) assertTrue(n, Decor.ANIMS.containsKey(n))
    }
}
