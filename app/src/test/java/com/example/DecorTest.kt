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
        assertEquals(5, DecorKind.entries.size)
    }
}
