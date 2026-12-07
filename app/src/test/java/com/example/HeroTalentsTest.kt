package com.example

import com.example.data.HeroTalents
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HeroTalentsTest {
    private val sample = """{"hero": "VAELEN", "scrolls": 15, "gems": 0, "stars": 1, "cap": 10, "used": 4, "reset_cost": 0,
      "branch_ranks": {"1": 4, "2": 0, "3": 0}, "effects": {"monster": 15.0, "atk_cavalry": 1.5},
      "nodes": [
        {"key": "B1T1", "branch": 1, "branch_name": "Beastbane", "tier": 1, "name": "Monster Lore", "max": 5, "cost": 1, "effects": {"monster": 5.0}, "ability": false, "rank": 3, "needs": 0},
        {"key": "B1T2", "branch": 1, "branch_name": "Beastbane", "tier": 2, "name": "Hunting Lance", "max": 4, "cost": 2, "effects": {"atk_cavalry": 1.5}, "ability": false, "rank": 1, "needs": 3},
        {"key": "B1T3", "branch": 1, "branch_name": "Beastbane", "tier": 3, "name": "Flank Skewer", "max": 3, "cost": 3, "effects": {"skill_cavalry": 5.6}, "ability": false, "rank": 0, "needs": 6},
        {"key": "B1T4", "branch": 1, "branch_name": "Beastbane", "tier": 4, "name": "Apex Hunter", "max": 1, "cost": 8, "effects": {"monster": 25.0}, "ability": true, "rank": 0, "needs": 9},
        {"key": "B2T4", "branch": 2, "branch_name": "Tracker", "tier": 4, "name": "Trophy Haul", "max": 1, "cost": 8, "effects": {"load": 15.0, "march_cap": 3000}, "ability": true, "rank": 0, "needs": 9}
      ]}"""

    private fun state() = HeroTalents.parse(Json.parseToJsonElement(sample) as JsonObject)

    @Test fun readsTheTree() {
        val s = state()
        assertEquals("VAELEN", s.hero); assertEquals(10, s.cap); assertEquals(4, s.used); assertEquals(15L, s.scrolls)
        assertEquals(listOf(1 to "Beastbane", 2 to "Tracker"), s.branches)
        assertEquals(4, s.inBranch(1))
        assertTrue(s.nodes[3].ability)
        assertEquals(15.0, s.effects["monster"]!!, 0.001)
    }

    @Test fun whatBlocksARank() {
        val s = state()
        assertNull(s.blocker(s.nodes[0]))                                   // tier 1, open
        assertEquals("Needs 6 ranks in Beastbane", s.blocker(s.nodes[2]))
        assertEquals("Needs 9 ranks in Beastbane", s.blocker(s.nodes[3]))
        assertEquals("All 10 ranks used (more at higher stars)", s.copy(used = 10).blocker(s.nodes[0]))
        assertEquals("Needs 1 🔮", s.copy(scrolls = 0).blocker(s.nodes[0]))
        assertEquals("Summon this hero first", s.copy(stars = 0).blocker(s.nodes[0]))
    }

    @Test fun capsAndLabels() {
        assertEquals(0, HeroTalents.cap(0)); assertEquals(10, HeroTalents.cap(1)); assertEquals(26, HeroTalents.cap(5)); assertEquals(26, HeroTalents.cap(7))
        assertEquals("+5% Monster damage", HeroTalents.effectLabel("monster", 5.0))
        assertEquals("+1.5% Cav ATK", HeroTalents.effectLabel("atk_cavalry", 1.5))
        assertEquals("+3,000 march size", HeroTalents.effectLabel("march_cap", 3000.0))
        assertEquals("+15% Troop load, +3,000 march size", state().nodes[4].effectText())
    }
}
