package com.example

import androidx.compose.ui.unit.dp
import com.example.ui.HudSideLayout
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HudSideLayoutTest {
    @Test fun tallScreenKeepsBottomButtons() {
        val f = HudSideLayout.fit(800.dp, 80.dp, 70.dp)
        assertFalse(f.riseBeside); assertFalse(f.skillBeside)
    }

    @Test fun shortScreenMovesRiseUp() {
        // e.g. 1080x2400 at a large display size: ~640dp tall with the HUD bars
        val f = HudSideLayout.fit(640.dp, 80.dp, 70.dp)
        assertTrue(f.riseBeside)
        assertFalse(f.skillBeside)
    }

    @Test fun veryShortScreenMovesBoth() {
        val f = HudSideLayout.fit(520.dp, 80.dp, 70.dp)
        assertTrue(f.riseBeside); assertTrue(f.skillBeside)
    }
}
