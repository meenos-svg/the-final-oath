package com.example.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableIntStateOf

/**
 * Windows that open over the city or realm (Quick Find / Overview, the Oath guide) report themselves here. While any
 * is open, the floating HUD buttons (Rise of the Citadel, the Main Quest bar, the Lord skill crown) step aside:
 * they're drawn after the screen, so otherwise they'd sit on top of the window and catch its taps.
 */
object HudCover {
    private val open = mutableIntStateOf(0)

    /** True while at least one window covers the screen. */
    val covered: Boolean get() = open.intValue > 0

    /** Call from a window: while [active], the floating buttons are hidden. */
    @Composable
    fun Covering(active: Boolean) {
        if (active) DisposableEffect(Unit) {
            open.intValue++
            onDispose { open.intValue-- }
        }
    }
}
