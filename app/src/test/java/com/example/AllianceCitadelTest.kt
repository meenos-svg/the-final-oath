package com.example

import com.example.data.AllianceCitadel
import com.example.data.Army
import com.example.data.CitadelKind
import com.example.data.CitadelPay
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Part 141: the Alliance Citadel's numbers and the my_citadel payload. */
class AllianceCitadelTest {
    @Test fun costsMatchTheServer() {
        assertEquals(mapOf("food" to 300_000L, "stone" to 300_000L), AllianceCitadel.strongholdCost(2))
        assertEquals(4_000_000L, AllianceCitadel.strongholdCost(5)["stone"])
        assertTrue(AllianceCitadel.strongholdCost(6).isEmpty())
        assertEquals(mapOf("food" to 60_000L, "stone" to 60_000L), AllianceCitadel.buildingCost(2))
        assertEquals(24, AllianceCitadel.buildHours("STRONGHOLD", 5))
        assertEquals(2, AllianceCitadel.buildHours("GRANARY", 2))
    }

    @Test fun treasuryProgressCountsEachResourceUpToItsNeed() {
        val cost = mapOf("food" to 100L, "stone" to 100L)
        val have = mapOf("food" to 500L, "stone" to 20L)
        assertEquals(0.6f, AllianceCitadel.progress(cost, have), 0.001f)
        assertEquals(mapOf("stone" to 80L), AllianceCitadel.missing(cost, have))
        assertFalse(AllianceCitadel.canAfford(cost, have))
        assertTrue(AllianceCitadel.canAfford(cost, mapOf("food" to 100L, "stone" to 100L)))
        assertEquals(1f, AllianceCitadel.progress(emptyMap(), have), 0f)
    }

    @Test fun payScalesWithTheTroopsSent() {
        assertEquals(0.5, AllianceCitadel.share(5_000, 10_000), 1e-9)
        assertEquals(1.0, AllianceCitadel.share(50_000, 10_000), 1e-9)
        val full = CitadelPay("food", 64_800, 108, 3, 1.0)
        val half = AllianceCitadel.scaled(full, 0.5)
        assertEquals(32_400L, half.amount)
        assertEquals(54L, half.pearls)
        assertEquals(3, half.box)
    }

    @Test fun fillToStopsAtTheCap() {
        val home = Army(infantry = 1000)
        val p = home.power
        assertEquals(home, AllianceCitadel.fillTo(home, p * 2))
        val half = AllianceCitadel.fillTo(home, p / 2)
        assertTrue(half.power <= p / 2 + com.example.data.TroopType.INFANTRY.power)
        assertTrue(half.infantry in 450L..550L)
    }

    @Test fun parsesMyCitadel() {
        val o = Json.parseToJsonElement("""{
          "has_stronghold": true, "level": 2, "max_level": 5, "under_siege": false, "is_officer": true,
          "treasury": {"food": 100000, "timber": 0, "stone": 100000, "gold": 0}, "preferred": "QUARRY",
          "pearls": 97, "pearls_today": 97, "pearls_cap": 325, "job_slots": 2, "can_work_at": null, "troop_power_home": 4312,
          "buildings": [
            {"kind":"GRANARY","unlock":1,"open":true,"level":1,"effective":1,"res":"food","power_cap":10000,
             "pay":{"1":{"res":"food","amount":6000,"pearls":10,"box":1,"share":1},"8":{"res":"food","amount":64800,"pearls":108,"box":3,"share":1}},
             "buff_pct":1,"workers":2},
            {"kind":"LUMBER","unlock":3,"open":false,"level":0,"effective":0,"res":"timber","power_cap":10000,"pay":{},"buff_pct":0,"workers":0},
            {"kind":"NOPE","unlock":9}],
          "upgrades": [{"id":"u1","target":"GRANARY","to_level":2,"cost":{"food":60000,"stone":60000},"status":"BUILDING",
                        "finishes_at":"2026-12-05T20:30:57.555486+00:00","by":"Oath-Keeper"}],
          "my_jobs": [{"id":"j1","kind":"GRANARY","hours":8,"troop_power":4312,"started_at":"2026-12-05T10:30:57+00:00",
                       "ends_at":"2026-12-05T18:30:57+00:00","status":"DONE","worked":1,"treasury":{"food":27942},
                       "reward":{"pearls":97,"xp":0,"box":3,"box_name":"Gold box","first_bonus":true,"capped":false,
                                 "loot":{"items":[{"item":"TOMES","label":"Hero tomes","qty":15,"rarity":2}]}},
                       "expected":{"res":"food","amount":27942,"pearls":47,"box":3,"share":0.431}}],
          "top_workers": [{"name":"Oath-Keeper","total":27942}],
          "activity": [{"name":"Oath-Keeper","kind":"GRANARY","hours":8,"at":"2026-12-05T10:30:57+00:00"}]
        }""") as JsonObject
        val s = AllianceCitadel.parse(o)
        assertTrue(s.hasStronghold)
        assertEquals(2, s.level)
        assertEquals(CitadelKind.QUARRY, s.preferred)
        assertEquals(100_000L, s.treasury["stone"])
        assertNull(s.canWorkAtMs)
        assertEquals(2, s.buildings.size)
        val g = s.building(CitadelKind.GRANARY)!!
        assertEquals(64_800L, g.pay[8]!!.amount)
        assertEquals(2, g.workers)
        assertFalse(s.building(CitadelKind.LUMBER)!!.open)
        assertEquals("BUILDING", s.building!!.status)
        assertTrue(s.building!!.finishesMs!! > 0)
        assertEquals(1, s.finished.size)
        assertEquals(0, s.running.size)
        assertEquals(2, s.freeSlots)
        val r = s.finished[0].reward!!
        assertEquals(97L, r.pearls)
        assertTrue(r.firstBonus)
        assertEquals("TOMES", r.items.single().item)
        assertEquals(27_942L, s.finished[0].treasury["food"])
        assertEquals("Oath-Keeper", s.topWorkers.single().name)
        assertEquals(CitadelKind.GRANARY, s.activity.single().kind)
    }

    @Test fun namesAndLabels() {
        assertEquals("Wood", AllianceCitadel.resName("timber"))
        assertEquals("Gold box", AllianceCitadel.boxName(3))
        assertEquals("Stronghold", AllianceCitadel.targetName("STRONGHOLD"))
        assertEquals("Quarry Works", AllianceCitadel.targetName("QUARRY"))
        assertEquals(6, CitadelKind.entries.size)
    }
}
