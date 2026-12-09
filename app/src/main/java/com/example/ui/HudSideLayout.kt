package com.example.ui

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * #235: where the right-side HUD bubbles go. Quests and Events hang from the top-right
 * (12dp + two ~80dp bubbles); Rise of the Citadel and the Lord skill button sit from the
 * bottom-right. When the screen is too short for both, the bottom ones move up beside
 * the Quests/Events stack so nothing overlaps.
 */
object HudSideLayout {
    /** Part 235: the round side buttons (Quests, Events, Rise) are smaller and stacked tight. */
    val BUTTON = 46.dp
    val GAP = 4.dp
    /** One button + its label + the gap: where the next one in the stack starts. */
    val STEP = 66.dp
    val RISE_BOTTOM = 268.dp
    val SKILL_BOTTOM = 196.dp
    /** Bottom edge of the Quests + Events stack, below the top inset, plus a little air. */
    val TOP_STACK = 190.dp
    /** Tallest each bottom button gets (Rise has the day/countdown lines under it). */
    val RISE_H = 96.dp
    val SKILL_H = 66.dp

    data class Fit(val riseBeside: Boolean, val skillBeside: Boolean)

    fun fit(height: Dp, topInset: Dp, bottomInset: Dp): Fit {
        val stackEnd = topInset + TOP_STACK
        val riseTop = height - bottomInset - RISE_BOTTOM - RISE_H
        val skillTop = height - bottomInset - SKILL_BOTTOM - SKILL_H
        return Fit(riseBeside = riseTop < stackEnd, skillBeside = skillTop < stackEnd)
    }
}
