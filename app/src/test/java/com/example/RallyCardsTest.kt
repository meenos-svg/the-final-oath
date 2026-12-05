package com.example

import com.example.data.AllianceRally
import com.example.data.RallyAction
import com.example.data.RallyCards
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RallyCardsTest {
    private val now = 1_800_000_000_000L
    private fun rally(status: String = "GATHERING", joined: List<String> = listOf("lead"), launchIn: Long = 272_000, type: String = "BOSS",
                      pooled: Long = 1000, cap: Long = 5000, slots: Int = 5) =
        AllianceRally(id = "r", leaderUid = "lead", leaderName = "Bull", targetType = type, targetName = "Ogre", participantUids = joined,
            launchAtEpochMs = now + launchIn, status = status, pooledUnits = pooled, troopCap = cap, maxJoiners = slots)

    @Test fun gatheringOffersJoinWithCountdown() {
        val s = RallyCards.state(rally(), "me", now)
        assertEquals(RallyAction.JOIN, s.action)
        assertEquals("Gathering 04:32", s.pill)
        assertEquals(false, s.pvp)
        assertEquals(0, s.joiners)
    }

    @Test fun joinedLeaderAndFull() {
        assertEquals(RallyAction.JOINED, RallyCards.state(rally(joined = listOf("lead", "me")), "me", now).action)
        assertEquals(RallyAction.LEADER, RallyCards.state(rally(), "lead", now).action)
        assertEquals(RallyAction.FULL, RallyCards.state(rally(pooled = 5000), "me", now).action)
        assertEquals(RallyAction.FULL, RallyCards.state(rally(joined = listOf("lead", "a", "b"), slots = 2), "me", now).action)
    }

    @Test fun laterStates() {
        val m = RallyCards.state(rally(status = "LAUNCHED", launchIn = 78_000, type = "KINGDOM"), "me", now)
        assertEquals(RallyAction.MARCHING, m.action); assertEquals("Marching 01:18", m.pill); assertTrue(m.pvp)
        assertEquals(RallyAction.REPORT, RallyCards.state(rally(status = "RESOLVED"), "me", now).action)
        assertEquals(RallyAction.ENDED, RallyCards.state(rally(status = "CANCELLED"), "me", now).action)
        assertEquals(RallyAction.ENDED, RallyCards.state(null, "me", now).action)
    }

    @Test fun filterText() {
        assertEquals("Cavalry / Ranged only • T3+", RallyCards.filterText(listOf("cavalry", "archers"), 3))
        assertEquals(null, RallyCards.filterText(emptyList(), 0))
    }
}
