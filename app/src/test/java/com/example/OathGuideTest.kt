package com.example

import com.example.data.OathGuide
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OathGuideTest {
    @Test fun everyTopicHasEntries() {
        assertTrue(OathGuide.TOPICS.size >= 6)
        assertEquals(OathGuide.TOPICS.size, OathGuide.TOPICS.map { it.key }.toSet().size)
        OathGuide.TOPICS.forEach { t ->
            assertTrue(t.title, t.entries.isNotEmpty())
            t.entries.forEach { assertTrue(it.title, it.body.length > 20) }
        }
    }

    @Test fun searchFindsEveryWord() {
        assertTrue(OathGuide.search("teleport").any { it.second.title == "Teleports" })
        assertTrue(OathGuide.search("cavalry weak").isNotEmpty())
        assertTrue(OathGuide.search("").isEmpty())
        assertTrue(OathGuide.search("zzzz nothing").isEmpty())
    }

    @Test fun guideMatchesTheRules() {
        // the guide must not mention rules that no longer exist
        val all = OathGuide.TOPICS.flatMap { it.entries }.joinToString(" ") { it.title + " " + it.body }.lowercase()
        assertTrue("zone pass is gone (part 219)", "castle level to teleport" !in all && "zone pass" !in all)
        assertTrue("resource zones are gone (part 218)", "resource zone" !in all)
        assertTrue("shields stack to 30 days", "30 days" in all)
    }
}
