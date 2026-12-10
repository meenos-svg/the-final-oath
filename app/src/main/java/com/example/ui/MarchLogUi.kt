package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.WorldMarch
import com.example.data.formatCountdown
import com.example.ui.theme.CrownGold
import com.example.ui.theme.ParchmentIvory

/**
 * The realm map's collapsible march log, top left (map HUD tidy; moved out of RealmMapScreen in part 230 for the JVM
 * method-size limit). The header shows how many are out and the soonest timer; opened, every march with its timer and
 * Speed up / Recall, then troops at posts (landmark garrisons, reinforcements), then scouts.
 */
@Composable
fun MarchLog(
    myMarches: List<WorldMarch>, scoutRuns: List<ScoutRun>, nowEpochMs: Long, open: Boolean, onToggle: () -> Unit,
    onSpeedMarch: (WorldMarch) -> Unit, onRecallMarch: (WorldMarch) -> Unit, onNotice: (String) -> Unit, modifier: Modifier = Modifier
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            AwayPostsPoller()   // part 230: garrisons / reinforcements count as troops out
            val awayPosts by com.example.data.AwayPosts.state.collectAsState()
            val outCount = myMarches.size + scoutRuns.size + awayPosts.size
            if (outCount > 0) {
                val soonest = (myMarches.map { it.arrivesAtEpochMs } + scoutRuns.map { it.endMs }).minOrNull()?.minus(nowEpochMs) ?: 0L
                Row(
                    Modifier.clip(RoundedCornerShape(topEnd = 14.dp, bottomEnd = 14.dp)).background(Color(0xE61A120B))
                        .border(BorderStroke(1.dp, CrownGold.copy(alpha = 0.5f)), RoundedCornerShape(topEnd = 14.dp, bottomEnd = 14.dp))
                        .clickable(onClick = onToggle).padding(horizontal = 10.dp, vertical = 5.dp).testTag("march_log_toggle"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val holding = myMarches.count { it.holding }
                    Text("⚔ Marches $outCount", color = ParchmentIvory, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text("  ${if (soonest > 0) formatCountdown(soonest) else if ((holding > 0 && holding == myMarches.size) || (myMarches.isEmpty() && scoutRuns.isEmpty())) "Holding" else "Arriving"}",
                        color = CrownGold, fontSize = 12.sp)
                    Text(if (open) "  ▲ Hide" else "  ▼ Show", color = CrownGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
            if (open) myMarches.forEach { m ->
                val total = (m.arrivesAtEpochMs - m.departedAtEpochMs).coerceAtLeast(1000L)
                val left = m.arrivesAtEpochMs - nowEpochMs
                // part 194: ↩ Recall once it's there (holding a square, gathering, reinforcing); tap the pill for its box
                MarchPill(
                    title = when {
                        m.holding -> "🚩 Holding X:${m.toX} Y:${m.toY}"
                        m.marchType == "GATHER" -> "Gather ${m.targetName}"
                        else -> "To X:${m.toX} Y:${m.toY}"
                    },
                    leftMs = left, progress = if (m.holding) 1f else 1f - left.toFloat() / total, scout = false,
                    onSpeedup = if (left > 0) ({ onSpeedMarch(m) }) else null, tag = "march_pill_${m.id}",
                    status = if (m.holding) "Holding" else null,
                    onRecall = if (left <= 0) ({ onRecallMarch(m) }) else null,
                    onTap = { onSpeedMarch(m) }
                )
            }
            if (open) AwayPostPills(awayPosts, onNotice)
            if (open) scoutRuns.forEach { r ->
                MarchPill("Scouting ${r.name}", r.endMs - nowEpochMs,
                    (nowEpochMs - r.startMs).toFloat() / (r.endMs - r.startMs).coerceAtLeast(1), scout = true, onSpeedup = null, tag = "scout_pill")
            }
        }
}
