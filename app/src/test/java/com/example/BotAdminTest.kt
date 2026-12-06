package com.example

import com.example.data.BotLevels
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BotAdminTest {
    @Test fun parsesSettings() {
        val s = BotLevels.parse(Json.parseToJsonElement("""{"strength":4,"realms":[
            {"id":"realm-1","name":"Crownlands","strength":null,"target":null,"bots":11,"humans":5},
            {"id":"realm-3","name":"Emberfall Wastes","strength":2,"target":20,"bots":8,"humans":2}]}""") as JsonObject)
        assertEquals(4, s.strength)
        assertNull(s.realms[0].strength)
        assertEquals(20, s.realms[1].target)
        assertEquals(2, s.realms[1].humans)
    }

    @Test fun everyLevelExplained() {
        assertEquals((1..5).toList(), BotLevels.INFO.map { it.first })
    }
}
