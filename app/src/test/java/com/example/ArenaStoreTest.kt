package com.example

import com.example.data.ArenaStoreState
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArenaStoreTest {
    private val sample = """{"coins": 1000, "tier_level": 2, "day_resets_in": 60, "week_resets_in": 600, "items": [
      {"key": "MEDALS", "label": "Skill Medals", "qty": 300, "price": 100, "limit": 3, "period": "D", "tier": 0, "left": 3, "locked": null, "options": null},
      {"key": "PICK_LEG", "label": "Legendary shard (your pick)", "qty": 1, "price": 800, "limit": 5, "period": "W", "tier": 2, "left": 5, "locked": null,
       "options": ["KAELOR", "DRAVEN"]},
      {"key": "PICK_SOV", "label": "Sovereign shard (your pick)", "qty": 1, "price": 2000, "limit": 2, "period": "W", "tier": 3, "left": 2,
       "locked": "Needs Diamond tier", "options": ["VULKAN", "AURELIA"]},
      {"key": "TITLE_GLADIATOR", "label": "Gladiator title", "qty": 1, "price": 5000, "limit": 1, "period": "O", "tier": 2, "left": 0, "locked": null, "options": null}
    ]}"""

    private fun state() = ArenaStoreState.parse(Json.parseToJsonElement(sample) as JsonObject)

    @Test fun readsTheStore() {
        val s = state()
        assertEquals(1000L, s.coins); assertEquals(2, s.tierLevel); assertEquals(4, s.items.size)
        assertEquals(listOf("KAELOR", "DRAVEN"), s.items[1].options)
        assertTrue(s.items[0].options.isEmpty())
        assertTrue(s.items[3].once)
    }

    @Test fun picksLocksAndOwned() {
        val s = state()
        assertTrue(s.canBuy(s.items[0], null))
        assertFalse(s.canBuy(s.items[1], null))          // pick a hero first
        assertTrue(s.canBuy(s.items[1], "KAELOR"))
        assertFalse(s.canBuy(s.items[1], "NOBODY"))
        assertFalse(s.canBuy(s.items[2], "VULKAN"))      // tier locked
        assertFalse(s.canBuy(s.items[3], null))          // already owned
    }
}
