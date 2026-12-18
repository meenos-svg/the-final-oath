package com.example

import com.example.data.Bag
import com.example.data.BuildingType
import com.example.data.Fortifications
import com.example.data.GameCatalog
import com.example.data.PlayerEmpire
import com.example.data.TrapType
import com.example.data.TrapWorkshop
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Part 252: traps build like troops train, and the bag's crates are offered for upgrades. */
class TrapWorkshopTest {
    private val rich = PlayerEmpire(food = 1_000_000, timber = 1_000_000, stone = 1_000_000, gold = 1_000_000)

    @Test
    fun `each tier holds two traps`() {
        for (n in 1..TrapWorkshop.MAX_TIER) assertEquals(2, TrapWorkshop.ofTier(n).size)
        assertEquals(TrapType.entries.size, (1..TrapWorkshop.MAX_TIER).sumOf { TrapWorkshop.ofTier(it).size })
    }

    @Test
    fun `opens on the strongest trap you can build`() {
        assertEquals(TrapType.SPIKE_STAKES, TrapWorkshop.bestUnlocked(rich))
        assertEquals(TrapType.PITCH_POTS, TrapWorkshop.bestUnlocked(rich.copy(wallLevel = 3, siegeLevel = 3)))
        assertEquals(TrapType.BOILING_OIL_VATS, TrapWorkshop.bestUnlocked(rich.copy(wallLevel = 9, siegeLevel = 9)))
    }

    @Test
    fun `busy while the timer runs, then waits to be collected`() {
        val e = rich.copy(trapKey = "SPIKE_STAKES", trapQty = 40, trapEndsAtMs = 10_000)
        assertTrue(TrapWorkshop.busy(e, 5_000)); assertFalse(TrapWorkshop.readyToCollect(e, 5_000))
        assertFalse(TrapWorkshop.busy(e, 10_000)); assertTrue(TrapWorkshop.readyToCollect(e, 10_000))
        assertFalse(TrapWorkshop.busy(rich, 0)); assertFalse(TrapWorkshop.readyToCollect(rich, 0))
    }

    @Test
    fun `wall room counts set, broken and waiting traps`() {
        val cap = Fortifications.trapCapacity(rich)
        assertEquals(cap, TrapWorkshop.room(rich))
        val e = rich.copy(traps = mapOf("SPIKE_STAKES" to 100L), brokenTraps = mapOf("PITCH_POTS" to 20L), trapKey = "SPIKE_STAKES", trapQty = 30)
        assertEquals(cap - 150, TrapWorkshop.room(e))
        assertEquals(cap - 120, TrapWorkshop.room(e.copy(trapKey = "REPAIR")))   // a repair job adds no new traps
        assertEquals(0L, TrapWorkshop.room(rich.copy(traps = mapOf("SPIKE_STAKES" to cap + 5))))
    }

    @Test
    fun `an upgrade the bag's crates cover can start`() {
        val e = PlayerEmpire(wallLevel = 3, keepLevel = 10)
        val cost = GameCatalog.upgradeCost(BuildingType.WALL, e.wallLevel)
        val poor = e.copy(food = 0, timber = 0, stone = 0, gold = 0)
        val big = Bag.sizes("food").last()
        val withCrates = poor.copy(bag = mapOf("food:$big" to 5L, "timber:$big" to 5L, "stone:${Bag.sizes("stone").last()}" to 5L, "gold:${Bag.sizes("gold").last()}" to 5L))
        assertFalse(cost.canAfford(withCrates))
        assertTrue(Bag.canUnpackFor(withCrates, cost))
        assertEquals(GameCatalog.canUpgradeBuilding(withCrates.copy(food = cost.food, timber = cost.timber, stone = cost.stone, gold = cost.gold), BuildingType.WALL),
            GameCatalog.canUpgradeBuilding(withCrates, BuildingType.WALL))
        assertFalse(GameCatalog.canUpgradeBuilding(poor, BuildingType.WALL))
    }
}
