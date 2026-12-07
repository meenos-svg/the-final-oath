package com.example

import com.example.data.Bookmarks
import com.example.data.MapBookmark
import org.junit.Assert.assertEquals
import org.junit.Test

class BookmarksTest {
    @Test fun namesAreTidiedAndCapped() {
        assertEquals("Enemy keep north", Bookmarks.cleanName("  Enemy   keep\tnorth "))
        assertEquals(Bookmarks.MAX_NAME, Bookmarks.cleanName("x".repeat(90)).length)
    }

    @Test fun tabsSplitFriendlyAndEnemyNewestFirst() {
        val all = listOf(
            MapBookmark("a", name = "Farm", kind = "FRIENDLY", createdAt = "2026-12-01"),
            MapBookmark("b", name = "Raid me", kind = "ENEMY", createdAt = "2026-12-03"),
            MapBookmark("c", name = "Rally", kind = "FRIENDLY", createdAt = "2026-12-05"))
        assertEquals(listOf("c", "a"), Bookmarks.tab(all, friendly = true).map { it.id })
        assertEquals(listOf("b"), Bookmarks.tab(all, friendly = false).map { it.id })
    }
}
