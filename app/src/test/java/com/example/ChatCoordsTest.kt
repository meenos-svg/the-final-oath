package com.example

import com.example.data.ChatCoords
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatCoordsTest {
    @Test fun findsBothForms() {
        val t = "Rally at X:142 Y:88 then (206, 129)!"
        val m = ChatCoords.find(t)
        assertEquals(2, m.size)
        assertEquals(142L to 88L, m[0].x to m[0].y)
        assertEquals(206L to 129L, m[1].x to m[1].y)
        assertEquals("X:142 Y:88", t.substring(m[0].start, m[0].end))
        assertEquals("(206, 129)", t.substring(m[1].start, m[1].end))
    }

    @Test fun loosePunctuationAndCase() {
        assertEquals(1, ChatCoords.find("meet x=5, y=7").size)
        assertEquals(1, ChatCoords.find("X 10 Y 20").size)
    }

    @Test fun ignoresOtherNumbers() {
        assertTrue(ChatCoords.find("I have 1401 damage and 3 troops").isEmpty())
        assertTrue(ChatCoords.find("(1, 2, 3)").isEmpty())
    }

    @Test fun formatRoundTrips() {
        val s = ChatCoords.format(206, 129)
        assertEquals(206L to 129L, ChatCoords.find(s).single().let { it.x to it.y })
    }

    @Test fun colonAndBracketFormsAndBounds() {
        assertEquals(142L to 88L, ChatCoords.find("go 142:88 now").single().let { it.x to it.y })
        assertEquals(142L to 88L, ChatCoords.find("at [142, 88]").single().let { it.x to it.y })
        assertTrue(ChatCoords.find("(950, 20)").isEmpty())      // off the 900-square realm (part 169)
        assertTrue(ChatCoords.find("ratio 1:2:3").isEmpty())
    }

    @Test fun parsesSharedCards() {
        val o = kotlinx.serialization.json.Json.parseToJsonElement(
            """{"kind":"REPORT","ref":"r1","win":true,"att":"Bull","att_tag":"TFO","def":"Yonder","def_tag":null,
               "att_lost":1200,"def_lost":5000,"loot":90000,"x":12,"y":34,"note":"gg","type":"RAID"}""") as kotlinx.serialization.json.JsonObject
        val c = com.example.data.ChatCard.parse(o)!!
        assertEquals("REPORT", c.kind); assertEquals("r1", c.ref); assertTrue(c.win)
        assertEquals("TFO", c.attTag); assertEquals(null, c.defTag); assertEquals(12L, c.x); assertEquals(5000L, c.defLost)
        assertEquals("gg", c.note)
        assertEquals(null, com.example.data.ChatCard.parse("""{"kind":"NOPE"}"""))
        assertEquals("COORD", com.example.data.ChatCard.parse("""{"kind":"COORD","x":5,"y":6,"label":"Farm Lv 3"}""")!!.kind)
    }
}
