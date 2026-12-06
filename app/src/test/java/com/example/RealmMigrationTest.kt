package com.example

import com.example.data.RealmMigrations
import com.example.data.RealmStatus
import com.example.data.ResourceType
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RealmMigrationTest {
    private val dir = """[{"id":"realm-2","name":"Aether Reach","number":2,"age_days":99,"status":"FULL","population":40,
        "max_population":40,"power_cap":null,"home":false,"king":"Ana","king_tag":"ASH",
        "top_lords":[{"name":"Ana","tag":"ASH","power":900000,"castle":21}],
        "top_alliances":[{"name":"Ashen","tag":"ASH","power":2000000,"members":12}]}]"""

    private fun preview(gems: Long, passages: Int, forfeit: Long, allianceOk: Boolean = true) = RealmMigrations.parsePreview(
        Json.parseToJsonElement("""{"realm":"realm-3","realm_name":"Emberfall Wastes","cost":60000,"gems":$gems,"passages":$passages,
        "admin":false,"forfeit":{"food":$forfeit,"timber":0,"stone":0,"gold":0},"forfeit_total":$forfeit,"ready":false,
        "checks":[{"key":"cost","ok":${gems >= 60000 || passages > 0},"title":"60,000 Gems","detail":""},
                  {"key":"alliance","ok":$allianceOk,"title":"Not in an alliance","detail":""},
                  {"key":"resources","ok":true,"warn":${forfeit > 0},"title":"r","detail":""}]}""") as JsonObject)

    @Test fun parsesDirectory() {
        val r = RealmMigrations.parseDirectory(Json.parseToJsonElement(dir) as JsonArray).single()
        assertEquals("Realm #2 — Aether Reach", r.displayName)
        assertEquals(RealmStatus.FULL, r.status)
        assertFalse(r.status.canJoin)
        assertNull(r.powerCap)
        assertEquals("40 / 40 lords", r.populationText)
        assertEquals("ASH", r.topAlliances.single().tag)
    }

    @Test fun gemsOrPassage() {
        val poor = preview(gems = 1000, passages = 1, forfeit = 0)
        assertFalse(poor.canMove(useItem = false, forfeitAccepted = false))
        assertTrue(poor.canMove(useItem = true, forfeitAccepted = false))
        val rich = preview(gems = 70000, passages = 0, forfeit = 0)
        assertTrue(rich.canMove(useItem = false, forfeitAccepted = false))
        assertFalse(rich.canMove(useItem = true, forfeitAccepted = false))
    }

    @Test fun forfeitNeedsTheCheckbox() {
        val p = preview(gems = 70000, passages = 0, forfeit = 5_000_000)
        assertEquals(5_000_000L, p.forfeit[ResourceType.FOOD])
        assertFalse(p.forfeit.containsKey(ResourceType.STONE))
        assertFalse(p.canMove(useItem = false, forfeitAccepted = false))
        assertTrue(p.canMove(useItem = false, forfeitAccepted = true))
    }

    @Test fun failedCheckBlocks() {
        assertFalse(preview(gems = 70000, passages = 0, forfeit = 0, allianceOk = false).canMove(false, true))
    }
}
