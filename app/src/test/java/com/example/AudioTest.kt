package com.example

import com.example.data.BattleLog
import com.example.ui.musicFor
import com.example.ui.reportOutcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AudioTest {
    @Test fun musicForTheScreen() {
        assertEquals("castle", musicFor(0, war = false))
        assertEquals("realm", musicFor(1, war = false))
        assertEquals("castle", musicFor(4, war = false))
        assertEquals("war", musicFor(0, war = true))
        assertEquals("war", musicFor(1, war = true))
    }

    @Test fun fanfareOnlyForYourOwnFights() {
        val won = BattleLog(id = "1", attackerUid = "me", defenderUid = "x", victory = true)
        assertEquals(true, reportOutcome(won, "me"))
        assertEquals(false, reportOutcome(won.copy(attackerUid = "x", defenderUid = "me"), "me"))   // they broke through
        assertEquals(true, reportOutcome(won.copy(attackerUid = "x", defenderUid = "me", victory = false), "me"))
        assertNull(reportOutcome(won.copy(battleType = "GATHER"), "me"))
        assertNull(reportOutcome(won, "someone else"))
    }

    @Test fun volumeAsPercent() {
        assertEquals(45, com.example.ui.volumePercent(0.45f))
        assertEquals(0, com.example.ui.volumePercent(-1f))
        assertEquals(100, com.example.ui.volumePercent(1.4f))
    }
}
