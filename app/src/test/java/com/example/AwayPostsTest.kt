package com.example

import com.example.data.AwayPost
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AwayPostsTest {
    @Test fun parsesGarrisonAndReinforcement() {
        val a = Json.parseToJsonElement("""[{"id": "realm-1:quarry", "kind": "GARRISON", "name": "Frostcrag Storehouse", "since": "2026-12-10T01:04:56+00:00", "troops": 25995},
            {"id": "abc", "kind": "REINFORCE", "name": "Yonder", "troops": 1200}]""") as JsonArray
        val p = AwayPost.parseList(a)
        assertEquals(2, p.size)
        assertTrue(p[0].isGarrison)
        assertEquals("🏰 Garrison: Frostcrag Storehouse", p[0].title)
        assertEquals(25_995L, p[0].troops)
        assertEquals("🛡 Reinforcing Yonder", p[1].title)
    }
}
