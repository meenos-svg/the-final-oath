package com.example.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AllianceRally
import com.example.data.PlayerEmpire
import com.example.data.formatCompact
import com.example.data.formatCountdown
import com.example.ui.theme.CrownGold
import com.example.ui.theme.ForgedIron
import com.example.ui.theme.ParchmentIvory
import com.example.ui.theme.WeatheredAsh

/** part 192 (#278): which rally, if any, should pop up now. */
object RallyAlert {
    /** A gathering rally led by someone else that I haven't joined or waved off, with room and time left. */
    fun next(rallies: List<AllianceRally>, myUid: String, dismissed: Set<String>, nowMs: Long): AllianceRally? =
        if (myUid.isBlank()) null else rallies.filter { r ->
            r.status == "GATHERING" && r.leaderUid != myUid && r.id !in dismissed &&
                myUid !in r.memberUids && myUid !in r.participantUids && r.joiners.none { it.playerId == myUid } &&
                (r.launchAtEpochMs == 0L || r.launchAtEpochMs > nowMs + 5_000L) &&
                (r.maxJoiners <= 0 || r.joiners.count { it.playerId != r.leaderUid } < r.maxJoiners)
        }.minByOrNull { it.launchAtEpochMs }
}

/** "📯 Rally!" with Join (the usual join sheet) and Later. Each rally pops up once while the app is open. */
@Composable
fun RallyAlertLayer(empire: PlayerEmpire?, rallies: List<AllianceRally>, nowMs: Long, actions: RallyActions) {
    val me = empire ?: return
    var dismissed by rememberSaveable { mutableStateOf(setOf<String>()) }
    var joining by remember { mutableStateOf<AllianceRally?>(null) }
    joining?.let { r ->
        JoinRallySheet(r, actions, onDismiss = { joining = null })
        return
    }
    val r = RallyAlert.next(rallies, me.userId, dismissed, nowMs) ?: return
    AlertDialog(
        onDismissRequest = { dismissed = dismissed + r.id },
        containerColor = ForgedIron,
        title = { Text("📯 Rally!", color = CrownGold, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("${r.leaderName} is rallying on ${r.targetName} (X:${r.targetX} Y:${r.targetY}).", color = ParchmentIvory, fontSize = 15.sp)
                if (r.launchAtEpochMs > 0) Text("Marches in ${formatCountdown(r.launchAtEpochMs - nowMs)}", color = Color(0xFFFFB74D), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                val joined = r.joiners.count { it.playerId != r.leaderUid }
                Text("Joined: $joined${if (r.maxJoiners > 0) "/${r.maxJoiners}" else ""} • ⚔ ${formatCompact(r.totalPower)} vs ${formatCompact(r.targetPower)}",
                    color = WeatheredAsh, fontSize = 13.sp)
            }
        },
        confirmButton = {
            TextButton(onClick = { dismissed = dismissed + r.id; joining = r }, modifier = Modifier.testTag("rally_alert_join")) {
                Text("Join", color = CrownGold, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = { dismissed = dismissed + r.id }, modifier = Modifier.testTag("rally_alert_later")) { Text("Later", color = WeatheredAsh) }
        },
        modifier = Modifier.testTag("rally_alert")
    )
}
