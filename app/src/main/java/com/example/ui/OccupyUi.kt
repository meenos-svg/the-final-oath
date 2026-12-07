package com.example.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.Alliance
import com.example.data.Army
import com.example.data.GameCatalog
import com.example.data.PlayerEmpire
import com.example.data.Research
import com.example.data.ResearchType
import com.example.data.WorldMarch
import com.example.data.formatCompact
import com.example.ui.theme.CrownGold
import com.example.ui.theme.ForgedIron
import com.example.ui.theme.WeatheredAsh

/** The Dispatch screen for a march to one square (occupy, attack a held square, banner sites). Split out of RealmMapScreen. */
@Composable
fun MarchToSpot(empire: PlayerEmpire, alliance: Alliance?, name: String, line: String, x: Long, y: Long,
                onSend: (Army) -> Unit, onDismiss: () -> Unit) {
    DispatchScreen(
        empire = empire, targetName = name, targetLine = line, targetAvatar = null, gather = false,
        travelMs = GameCatalog.marchDurationMs(empire.coordX, empire.coordY, x, y, alliance, Research.bonusPct(empire, ResearchType.CARTOGRAPHY)),
        onDispatch = onSend, onDismiss = onDismiss)
}

/** part 189: the ring on a held square: Recall (yours), Attack (enemies), their profile, bookmark and share. */
@Composable
fun HeldSquareRing(m: WorldMarch, empire: PlayerEmpire, center: Offset, visiting: Boolean,
                   onRecall: () -> Unit, onAttack: () -> Unit, onInfo: () -> Unit,
                   onBookmark: (enemy: Boolean) -> Unit, onShare: () -> Unit, onDismiss: () -> Unit) {
    val mine = m.ownerUid == empire.userId
    val ally = !mine && empire.allianceId.isNotBlank() && m.allianceId == empire.allianceId
    val actions = buildList {
        if (mine) add(RingAction("↩", "Recall", "ring_recall_hold", onRecall))
        else if (!ally && !visiting) add(RingAction("⚔", "Attack", "ring_attack_hold", onAttack))
        if (!mine) add(RingAction("🪪", "User Info", "ring_info_hold", onInfo))
    }
    CastleRing(
        center = center,
        title = "🚩 Held by ${if (mine) "you" else m.ownerName} • ${formatCompact(m.troopPower)} power",
        coords = "X: ${m.toX}, Y: ${m.toY}",
        actions = actions,
        onDismiss = onDismiss,
        onBookmark = { onBookmark(!mine && !ally) },
        onShare = onShare
    )
}

/** "Build at X Y": stronghold, banner or mine. Split out of RealmMapScreen. */
@Composable
fun BuildSpotDialog(bx: Long, by: Long, canFound: Boolean, canBanner: Boolean, onStronghold: () -> Unit, onBanner: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ForgedIron,
        title = { Text("Alliance Territory", color = CrownGold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Build at X:$bx Y:$by", color = WeatheredAsh, fontSize = 13.sp)
                if (canFound) BuildChoice("🏰", "Alliance Stronghold", "Your alliance's centre. Claims the land around it.", "build_stronghold", onStronghold)
                if (canBanner) BuildChoice("🚩", "Banner", "Extends alliance territory. Must touch your land.", "build_banner", onBanner)
                if (canBanner) BuildChoice("⛏", "Alliance Mine", "A resource mine inside your territory.", "build_mine", onBanner)
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close", color = WeatheredAsh) } }
    )
}
