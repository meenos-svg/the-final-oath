package com.example

import com.example.data.BugReports
import org.junit.Assert.assertEquals
import org.junit.Test

class BugReportsTest {
    @Test fun screenshotScalesDownNeverUp() {
        assertEquals(739 to 1600, BugReports.scaledSize(1182, 2556))     // a OnePlus screenshot
        assertEquals(1600 to 900, BugReports.scaledSize(3200, 1800))
        assertEquals(800 to 600, BugReports.scaledSize(800, 600))        // already small
    }
}
