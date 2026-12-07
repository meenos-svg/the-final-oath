package com.example

import com.example.data.HelpPay
import com.example.data.HelpPearls
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Test

class HelpPearlsTest {
    @Test fun pearlsPerHelpAndDailyCap() {
        assertEquals(5, HelpPearls.forHelps(1, 100))
        assertEquals(40, HelpPearls.forHelps(8, 100))
        assertEquals(15, HelpPearls.forHelps(8, 15))   // only what's left today
        assertEquals(0, HelpPearls.forHelps(3, 0))
        assertEquals(0, HelpPearls.forHelps(3, -1))    // not loaded yet: promise nothing
    }

    @Test fun parsesServerReply() {
        val o = Json.parseToJsonElement("""{"seconds": 180, "pearls": 5, "pearls_left": 95}""") as JsonObject
        assertEquals(HelpPay(0, 180, 5, 95), HelpPay.parse(o))
        val all = Json.parseToJsonElement("""{"helped": 4, "pearls": 20, "pearls_left": 75}""") as JsonObject
        assertEquals(HelpPay(4, 0, 20, 75), HelpPay.parse(all))
    }
}
