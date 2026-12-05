package com.example

import com.example.data.Economies
import com.example.data.EconomyFormat
import com.example.data.ResourceType
import com.example.data.StatSource
import com.example.ui.plotUpgradeGain
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EconomyTest {
    private val json = """{"resources":[{"res":"food","works":true,"unlock_keep":1,"plots":[18,22],"base":2200,"bonus_pct":64.0,
        "parts":{"vip":8,"boost":25,"title":0,"talents":0,"alliance":16,"research":15},"bonus":1408,"gross":3608,"upkeep":48,"net":3560,
        "stock":564,"protected":564,"safe_cap":50000,"lootable":0,"raid_takes":0,"since":"2026-12-05T23:16:13Z"},
        {"res":"gold","works":false,"unlock_keep":12,"plots":[],"base":0,"bonus_pct":0,"parts":{},"bonus":0,"gross":0,"upkeep":0,"net":0,
        "stock":90000,"protected":20000,"safe_cap":20000,"lootable":70000,"raid_takes":21000,"since":null}],
        "upkeep_raw":60,"upkeep_cut":20,"upkeep":48,"boost_until":"2026-12-06T10:00:00Z","boost_pct":25,"in_turf":true,"store_hours":10,"raid_pct":30}"""

    @Test fun parsesEconomy() {
        val e = Economies.parseEconomy(Json.parseToJsonElement(json) as JsonObject)
        val f = e.of(ResourceType.FOOD)!!
        assertEquals(3560L, f.net); assertEquals(3608L, f.gross); assertEquals(64.0, f.bonusPct, 0.001)
        assertEquals(25.0, f.parts[StatSource.BOOST]!!, 0.001)
        assertEquals("2 Farms (Lv 18–22)", f.plotsText("Farm"))
        assertEquals(StatSource.RESEARCH, f.parts.keys.first())   // listed in source order
        val g = e.of(ResourceType.GOLD)!!
        assertEquals(false, g.works); assertEquals(21000L, g.raidTakes); assertEquals("No Gold Mine yet", g.plotsText("Gold Mine"))
        assertEquals(mapOf(ResourceType.FOOD to 3560L, ResourceType.GOLD to 0L), e.hudRates())
        assertTrue(e.inTurf); assertEquals(20.0, e.upkeepCutPct, 0.001)
    }

    @Test fun formats() {
        assertEquals("+145.5%", EconomyFormat.pct(145.5))
        assertEquals("+64%", EconomyFormat.pct(64.0))
        assertEquals("-8%", EconomyFormat.pct(-8.0))
        assertEquals("1,245,000", EconomyFormat.full(1_245_000))
        assertEquals("+3,500", EconomyFormat.full(3500, sign = true))
        assertEquals(5740L, plotUpgradeGain(3500, 64.0))
    }
}
