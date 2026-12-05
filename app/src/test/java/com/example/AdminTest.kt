package com.example

import com.example.data.Admin
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Part 143: Admin panel payloads. */
class AdminTest {
    @Test fun parsesLordsByAccountId() {
        val lords = Admin.parseLords(Json.parseToJsonElement("""[
          {"id":"d2569bd2-f793-46ca-9a30-26470ed8b2a8","name":"BULL","realm":"realm-1","tag":"TFO","power":8031,"keep":5,"bot":false,"muted_until":null,"admin":false},
          {"id":"cce1fe21-a84c-4950-b9dc-db5c7f159641","name":"Oath-Keeper","realm":"realm-1","tag":null,"power":10700,"keep":5,"bot":false,
           "muted_until":"2026-12-05T21:43:00+00:00","admin":true}]"""))
        assertEquals(2, lords.size)
        assertEquals("d2569bd2-f793-46ca-9a30-26470ed8b2a8", lords[0].id)
        assertEquals("TFO", lords[0].tag)
        assertNull(lords[0].mutedUntilMs)
        assertNull(lords[1].tag)
        assertTrue(lords[1].admin)
        assertTrue(lords[1].mutedUntilMs!! > 0)
    }

    @Test fun parsesState() {
        val s = Admin.parseState(Json.parseToJsonElement("""{"is_admin":true,
          "log":[{"action":"GIVE","detail":{"label":"50 Gems"},"at":"2026-12-05T19:40:00+00:00","admin":"Oath-Keeper","target":"BULL"},
                 {"action":"ANNOUNCE","detail":{"body":"Welcome"},"at":"2026-12-05T19:41:00+00:00","admin":"Oath-Keeper","target":null}],
          "mutes":[{"id":"x","name":"BULL","until":"2026-12-05T21:43:00+00:00","reason":"spam"}]}""") as JsonObject)
        assertTrue(s.isAdmin)
        assertEquals("50 Gems", s.log[0].label)
        assertEquals("BULL", s.log[0].target)
        assertEquals("Welcome", s.log[1].label)
        assertNull(s.log[1].target)
        assertEquals("BULL", s.mutes.single().first)
        assertFalse(Admin.parseState(Json.parseToJsonElement("""{"is_admin":false}""") as JsonObject).isAdmin)
    }

    @Test fun giftLists() {
        assertTrue(Admin.GIFTS.any { it.first == "DECOR" })
        assertFalse(Admin.DECORS.any { it.first == "ADMIN_CROWN" })   // admin-only pieces can't be given
        assertTrue(Admin.ITEMS.all { it.first.matches(Regex("^[A-Z_0-9]{2,24}$")) })
    }
}
