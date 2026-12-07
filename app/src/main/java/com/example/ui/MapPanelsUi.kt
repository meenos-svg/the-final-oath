package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AllianceMemberInfo
import com.example.data.formatCompact
import com.example.ui.theme.BasaltSlate
import com.example.ui.theme.CrownGold
import com.example.ui.theme.ForgedIron
import com.example.ui.theme.ParchmentIvory
import com.example.ui.theme.WeatheredAsh

/** Teleport placement (part 129): where the castle would land, why not, and Cancel / Teleport. Split out of RealmMapScreen. */
@Composable
fun TeleportPlacePanel(px: Long, py: Long, have: Long, price: Long, gems: Long, reason: String?,
                       onCancel: () -> Unit, onConfirm: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        color = BasaltSlate.copy(alpha = 0.95f),
        border = BorderStroke(1.dp, CrownGold.copy(alpha = 0.7f)),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.testTag("teleport_place_panel")
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("🌀 Teleport to X: $px, Y: $py", color = CrownGold, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text(reason?.let { "✖ $it" } ?: "✔ Open ground: your castle can land here.",
                color = if (reason == null) Color(0xFF7CE36A) else Color(0xFFFF8A7A), fontSize = 13.sp)
            Text("Drag the castle, or tap the map to move it.", color = WeatheredAsh, fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f).testTag("teleport_cancel"),
                    border = BorderStroke(1.dp, WeatheredAsh)) { Text("Cancel", color = ParchmentIvory) }
                Button(
                    onClick = onConfirm,
                    enabled = reason == null && (have > 0 || gems >= price),
                    colors = ButtonDefaults.buttonColors(containerColor = CrownGold, contentColor = Color(0xFF1A140C)),
                    modifier = Modifier.weight(1f).testTag("teleport_confirm")
                ) { Text(if (have > 0) "Teleport (📍 $have)" else "Teleport (💎 ${formatCompact(price)})", fontWeight = FontWeight.Bold) }
            }
        }
    }
}

/** Invite an alliance member to teleport next to a spot (free if they accept). Split out of RealmMapScreen. */
@Composable
fun TeleportInviteDialog(ix: Long, iy: Long, picks: List<AllianceMemberInfo>, onInvite: (AllianceMemberInfo) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ForgedIron,
        title = { Text("Teleport Invite", color = CrownGold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Invite a member to X:$ix Y:$iy. They teleport free if they accept (24h).", color = WeatheredAsh, fontSize = 12.sp)
                if (picks.isEmpty()) Text("No other members yet.", color = ParchmentIvory)
                androidx.compose.foundation.lazy.LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(picks.size) { i ->
                        val m = picks[i]
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(m.name, color = ParchmentIvory, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text(m.role.lowercase().replaceFirstChar { it.uppercase() } + " • Castle ${m.keepLevel} • ⚔ ${formatCompact(m.power)}", color = WeatheredAsh, fontSize = 11.sp)
                            }
                            TextButton(onClick = { onInvite(m) }, modifier = Modifier.testTag("invite_${m.id}")) { Text("Invite", color = CrownGold) }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Done", color = WeatheredAsh) } }
    )
}
