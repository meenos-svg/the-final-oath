package com.example

import com.example.data.DistrictRules
import com.example.data.DistrictWarRepository
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Part 171: the District War status the server sends, and the banner text. */
class DistrictWarTest {
    private val json = """
        {"now":"2026-12-06T20:00:00+00:00","phase":"SEALED","launched_at":"2026-12-06T19:00:00+00:00",
         "next_phase":"BORDER_WARS","next_phase_at":"2026-12-13T19:00:00+00:00","my_slot":2,"can_declare":true,
         "sieges":[{"id":"s1","landmark_id":"realm-1:k2","name":"Frostcrag Keep","kind":"KEEP","status":"ACTIVE",
           "window_start":"2026-12-06T19:30:00+00:00","window_end":"2026-12-06T21:30:00+00:00","attacker":"TFO","defender":null,
           "holder":"TFO","att_hold_secs":600,"att_hold_since":"2026-12-06T19:50:00+00:00","side":"ATTACK"}]}
    """.trimIndent()

    @Test fun parsesStatusAndClockSkew() {
        val phoneNow = java.time.OffsetDateTime.parse("2026-12-06T19:59:50+00:00").toInstant().toEpochMilli()
        val s = DistrictWarRepository.parseStatus(Json.parseToJsonElement(json).jsonObject, phoneNow)
        assertEquals("SEALED", s.phase)
        assertTrue(s.launched)
        assertEquals(2, s.mySlot)
        assertEquals(10_000L, s.clockSkewMs)
        assertEquals(1, s.mine.size)
        assertEquals("realm-1:k2", s.siegeOn("realm-1:k2")?.landmarkId)
    }

    @Test fun bannerCountsTheHoldStreak() {
        val s = DistrictWarRepository.parseStatus(Json.parseToJsonElement(json).jsonObject, 0L)
        val siege = s.sieges.first()
        val now = java.time.OffsetDateTime.parse("2026-12-06T20:00:00+00:00").toInstant().toEpochMilli()
        assertEquals(600L, DistrictRules.holdStreakSecs(siege, now))
        val line = DistrictRules.bannerLine(siege, now)
        assertTrue(line, line.contains("held 10:00 / 30:00"))
        assertTrue(line, line.contains("ends 1:30:00"))
    }

    @Test fun clockFormats() {
        assertEquals("0:05", DistrictRules.clock(5))
        assertEquals("1:00:00", DistrictRules.clock(3600))
        assertEquals("0:00", DistrictRules.clock(-4))
    }
}
