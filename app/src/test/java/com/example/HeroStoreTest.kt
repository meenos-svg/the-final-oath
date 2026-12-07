package com.example

import com.example.data.HeroStoreState
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HeroStoreTest {
    private val sample = """{"badges": 310, "day_resets_in": 3600, "week_resets_in": 86400,
      "items": [{"key": "MEDALS", "label": "Skill Medals", "qty": 200, "price": 20, "limit": 5, "period": "D", "left": 3, "locked": null},
                {"key": "EMBER_KEY", "label": "Ember Key", "qty": 1, "price": 250, "limit": 1, "period": "W", "left": 1, "locked": "Opens with the Sovereign Ember banner"}],
      "deals": [{"key": "DEAL3", "hero": "KAELOR", "rarity": 3, "shards": 2, "price": 150, "left": 0}],
      "spare": [{"hero": "BRAM", "spare": 12, "badges": 24}, {"hero": "GARRICK", "spare": 4, "badges": 20}]}"""

    private fun state() = HeroStoreState.parse(Json.parseToJsonElement(sample) as JsonObject)

    @Test fun readsTheStore() {
        val s = state()
        assertEquals(310L, s.badges)
        assertEquals(2, s.items.size)
        assertTrue(s.items[1].weekly)
        assertEquals("KAELOR", s.deals[0].hero)
        assertEquals(44, s.spareBadges)
        assertEquals(3600L, s.dayResetsInSec)
    }

    @Test fun whatCanBeBought() {
        val s = state()
        val medals = s.items[0]; val ember = s.items[1]; val deal = s.deals[0]
        assertTrue(s.canBuy(medals.price, medals.left, medals.locked))
        assertFalse(s.canBuy(ember.price, ember.left, ember.locked))   // locked
        assertFalse(s.canBuy(deal.price, deal.left))                   // already bought today
        assertFalse(s.copy(badges = 10).canBuy(medals.price, medals.left))   // can't afford
    }
}
