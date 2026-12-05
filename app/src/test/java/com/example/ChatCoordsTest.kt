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
}
