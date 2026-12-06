package com.example

import com.example.data.RealmWarRepository
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Part 173: the Realm War status the server sends. */
class RealmWarTest {
    private val json = """
        {"now":"2026-12-06T20:00:00+00:00","id":"w1","status":"INVASION","starts_at":"2026-12-06T19:00:00+00:00",
         "invasion_starts_at":"2026-12-06T19:30:00+00:00","ends_at":"2026-12-06T21:30:00+00:00",
         "my_realm":{"id":"realm-1","name":"Crownlands","score":600},"enemy_realm":{"id":"stress-1","name":"Stress Test","score":40},
         "winner":null,"truce":true,"min_castle":1,"my_points":600,"invader":true,"can_teleport":false,
         "rifts":[{"slot":1,"name":"Northwatch","invaders":0},{"slot":2,"name":"Frostcrag","invaders":1}],
         "top":[{"name":"Oath-Keeper","realm":"Crownlands","points":600}]}
    """.trimIndent()

    @Test fun parsesTheWar() {
        val w = RealmWarRepository.parse(Json.parseToJsonElement(json).jsonObject, 0L)
        assertTrue(w.invasion)
        assertFalse(w.prep)
        assertEquals(600L, w.mine.score)
        assertEquals("Stress Test", w.enemy.name)
        assertTrue(w.invader)
        assertEquals(2, w.rifts.size)
        assertEquals(1, w.rifts[1].invaders)
        assertEquals("Oath-Keeper", w.top.first().name)
    }

    @Test fun headlineShowsScoreAndClock() {
        val w = RealmWarRepository.parse(Json.parseToJsonElement(json).jsonObject, 0L)
        val now = java.time.OffsetDateTime.parse("2026-12-06T20:00:00+00:00").toInstant().toEpochMilli() - w.clockSkewMs
        assertEquals("600 : 40 · ends in 1:30:00", w.headline(now))
    }
}
