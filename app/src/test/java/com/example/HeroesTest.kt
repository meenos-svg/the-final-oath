package com.example

import com.example.data.HeroRarity
import com.example.data.HeroState
import com.example.data.HeroTome
import com.example.data.Heroes
import com.example.data.OwnedHero
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Mirrors part 58 (cf_hero_*). */
class HeroesTest {
    private val mara = Heroes.def("VAELEN")!!          // an Epic
    private val seraphine = Heroes.def("AURELIA")!!    // a Sovereign
    private val bramble = Heroes.def("BRAM")!!         // a Rare

    @Test fun rosterAndShards() {
        assertEquals(15, Heroes.ROSTER.size)
        assertEquals(250, HeroRarity.RARE.totalShards); assertEquals(350, HeroRarity.EPIC.totalShards)
        assertEquals(450, HeroRarity.LEGENDARY.totalShards); assertEquals(600, HeroRarity.SOVEREIGN.totalShards)
        assertEquals(10, Heroes.starCost(mara, 1))
        assertEquals(3, bramble.skills.size)
    }

    @Test fun xpAndCaps() {
        assertEquals(0L, Heroes.xpFor(1)); assertEquals(1_850_000L, Heroes.xpFor(50))
        assertEquals(40, Heroes.levelCap(bramble)); assertEquals(50, Heroes.levelCap(mara))   // part 251: no Lord cap
        assertEquals(intArrayOf(0, 3, 5, 7, 9, 10).toList(), (0..5).map { Heroes.skillCap(it) })
        assertTrue(Heroes.skillOpen(mara, 5, 4)); assertFalse(Heroes.skillOpen(mara, 4, 4)); assertFalse(Heroes.skillOpen(bramble, 5, 4))
    }

    @Test fun heroLevelsAreTheirOwn() {   // part 251
        val fresh = OwnedHero("VAELEN", stars = 1, level = 1, xp = 0)
        assertEquals(1_850, Heroes.tomesToMax(mara, fresh, HeroTome.TOMES))
        assertEquals(185, Heroes.tomesToMax(mara, fresh, HeroTome.TOMES_G))
        assertEquals(19, Heroes.tomesToMax(mara, fresh, HeroTome.TOMES_R))   // 1.85M / 100K, rounded up
        assertEquals(0, Heroes.tomesToMax(bramble, OwnedHero("BRAM", stars = 1, level = 40, xp = Heroes.xpFor(40)), HeroTome.TOMES))
        assertEquals(50, Heroes.levelAt(mara, 9_000_000)); assertEquals(40, Heroes.levelAt(bramble, 9_000_000))
        assertEquals(2, Heroes.levelAt(mara, 2_480)); assertEquals(1, Heroes.levelAt(mara, 2_479))
        val st = HeroState.parse(Json.parseToJsonElement("""{"tomes": 3, "tomes_g": 2, "tomes_r": 1, "heroes": []}""") as JsonObject)
        assertEquals(2L, st.count(HeroTome.TOMES_G)); assertEquals(123_000L, st.tomeXp)
    }

    @Test fun everyLevelMakesAHeroStronger() {   // part 251, same as cf_hero_level_bonus
        val lv1 = OwnedHero("VAELEN", stars = 1, level = 1)
        assertEquals(0.12, Heroes.levelBonus(mara, lv1), 1e-9)
        assertEquals(6.0, Heroes.levelBonus(mara, lv1.copy(level = 50)), 1e-9)
        assertEquals(10.0, Heroes.levelBonus(seraphine, OwnedHero("AURELIA", stars = 1, level = 50)), 1e-9)
        assertEquals(4.0, Heroes.levelBonus(bramble, OwnedHero("BRAM", stars = 1, level = 40)), 1e-9)
        assertEquals(0.0, Heroes.levelBonus(mara, lv1.copy(stars = 0)), 1e-9)
        val curve = (1..50).map { Heroes.levelBonus(mara, lv1.copy(level = it)) + Heroes.stat(mara, lv1.copy(level = it)) }
        assertTrue(curve.zipWithNext().all { (a, b) -> b > a })
        assertTrue(Heroes.levelBonusText(seraphine, OwnedHero("AURELIA", stars = 1, level = 50)).contains("Mage/Rng/Siege"))
    }

    @Test fun medals() {
        assertEquals(16_320L, (2..10).sumOf { Heroes.medalCost(Heroes.def("KAELOR")!!, it) })
        assertEquals(38L, Heroes.medalCost(mara, 2))            // 50 x 0.75 = 37.5 -> 38
        assertEquals(8775L, Heroes.medalCost(seraphine, 10))    // 6,500 x 1.35
    }

    @Test fun maxedHeroMatchesTheSpec() {
        val maxed = OwnedHero("VAELEN", stars = 5, level = 50, xp = 1_850_000, skills = listOf(10, 10, 10, 10))
        assertEquals(16.0, Heroes.stat(mara, maxed), 1e-9)
        assertEquals(6_000L, Heroes.marchCap(mara, maxed))
        assertEquals(850.0, Heroes.skillFactor(mara, maxed), 1e-9)
        assertEquals(42_000L, Heroes.power(mara, maxed))
        val sov = maxed.copy(key = "AURELIA")
        assertEquals(32.0, Heroes.stat(seraphine, sov), 1e-9); assertEquals(5.0, Heroes.allTroops(seraphine, sov), 1e-9)
        assertEquals(140_000L, Heroes.power(seraphine, sov))
        val rare = OwnedHero("BRAM", stars = 5, level = 40, skills = listOf(10, 10, 10, 0))
        assertEquals(18.0, Heroes.gather(bramble, rare), 1e-9); assertEquals(18_000L, Heroes.power(bramble, rare))
        assertEquals(10.0, Heroes.passive(bramble, rare, "def_infantry"), 1e-9)
        assertEquals(25.0, Heroes.passive(mara, maxed, "monster"), 1e-9)
    }

    @Test fun launchRoster() {
        assertEquals(listOf(4, 5, 4, 2), (1..4).map { r -> Heroes.ROSTER.count { it.rarity.level == r } })
        assertEquals(listOf("cavalry", "infantry"), Heroes.def("VULKAN")!!.skillClasses)
        assertEquals("Inf DEF", Heroes.passiveLabel("def_infantry")); assertEquals("Wood gathering", Heroes.passiveLabel("gather_timber"))
        assertEquals("Tutorial", bramble.source)
    }

    @Test fun parsesMyHeroes() {
        val o = Json.parseToJsonElement("""{"medals": 500, "tomes": 20, "march": ["VAELEN"], "slots": 1, "lord_level": 7,
            "heroes": [{"key": "VAELEN", "stars": 1, "shards": 0, "level": 3, "xp": 6000, "skills": [1, 0, 0, 0]}]}""") as JsonObject
        val s = HeroState.parse(o)
        assertEquals(500L, s.medals); assertEquals(listOf("VAELEN"), s.march); assertEquals(3, s.of("VAELEN").level)
        assertFalse(s.of("BRAM").summoned)
    }
}
