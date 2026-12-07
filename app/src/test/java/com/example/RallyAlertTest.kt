package com.example

import com.example.data.AllianceRally
import com.example.ui.RallyAlert
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RallyAlertTest {
    private val r = AllianceRally(id = "r1", leaderUid = "lead", status = "GATHERING", launchAtEpochMs = 100_000L)

    @Test fun popsForAnAllysRally() = assertEquals("r1", RallyAlert.next(listOf(r), "me", emptySet(), 0L)?.id)

    @Test fun notMineNotJoinedNotWavedOffNotLaunching() {
        assertNull(RallyAlert.next(listOf(r), "lead", emptySet(), 0L))                              // my own rally
        assertNull(RallyAlert.next(listOf(r.copy(memberUids = listOf("me"))), "me", emptySet(), 0L)) // already in
        assertNull(RallyAlert.next(listOf(r), "me", setOf("r1"), 0L))                                // "Later"
        assertNull(RallyAlert.next(listOf(r), "me", emptySet(), 99_000L))                           // about to march
        assertNull(RallyAlert.next(listOf(r.copy(status = "MARCHING")), "me", emptySet(), 0L))
    }
}
