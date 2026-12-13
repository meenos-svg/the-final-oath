package com.example.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.sp
import com.example.data.IsoMath
import com.example.data.IsoPoint
import com.example.data.PlayerEmpire
import com.example.data.WorldMarch
import com.example.ui.theme.CrownGold
import com.example.ui.theme.ForgedIron

/** Part 243: how close (map pixels at zoom 1, ground depth counted double) a tap must be to a marching army. */
const val MARCH_TAP_RADIUS = 95f

/**
 * Part 243: the marching army under a tap, if any: the nearest one whose squad is within [MARCH_TAP_RADIUS] of the
 * tapped map point [world]. Scouts and demo marches (no id) are skipped. Kept out of RealmMapScreen (method-size limit).
 */
fun tappedMarchId(visuals: List<MarchVisual>, world: IsoPoint, nowMs: Long): String? {
    val p = FloatArray(4)
    var best: String? = null
    var bestD = MARCH_TAP_RADIUS
    for (v in visuals) {
        if (v.id.isEmpty() || nowMs >= v.endMs) continue
        v.at(v.progress(nowMs), p)
        val dx = world.x - IsoMath.worldX(p[0], p[1])
        val dy = (world.y - IsoMath.worldY(p[0], p[1])) * 2f
        val d = kotlin.math.sqrt(dx * dx + dy * dy)
        if (d < bestD) { bestD = d; best = v.id }
    }
    return best
}

fun tappedMarch(visuals: List<MarchVisual>, marches: List<WorldMarch>, world: IsoPoint, nowMs: Long): WorldMarch? =
    tappedMarchId(visuals, world, nowMs)?.let { id -> marches.firstOrNull { it.id == id } }

/** What a march is doing, for its name tag. */
fun marchPurpose(m: WorldMarch): String = when (m.marchType) {
    "GATHER" -> "Gathering at"
    "OCCUPY" -> "Marching to hold"
    "REINFORCE" -> "Reinforcing"
    "RALLY" -> "Rallying against"
    else -> "Marching on"
}

/** Whose march it is: "[TAG] Name". */
fun marchOwnerLine(m: WorldMarch): String =
    (if (m.allianceTag.isNotBlank()) "[${m.allianceTag}] " else "") + m.ownerName.ifBlank { "Unknown lord" }

/** Part 243: tap someone's marching army to see whose it is and where it's going. */
@Composable
fun MarchOwnerTag(m: WorldMarch, empire: PlayerEmpire, onProfile: () -> Unit, onDismiss: () -> Unit) {
    val ally = empire.allianceId.isNotBlank() && m.allianceId == empire.allianceId
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ForgedIron,
        modifier = Modifier.testTag("march_owner_tag"),
        title = { Text(marchOwnerLine(m), color = CrownGold, fontSize = 18.sp) },
        text = {
            Text("${if (ally) "Your ally's march" else "An enemy march"}. ${marchPurpose(m)} ${m.targetName.ifBlank { "a target" }} (X: ${m.toX}, Y: ${m.toY}).",
                color = androidx.compose.ui.graphics.Color(0xFFE8E0D0), fontSize = 14.sp)
        },
        confirmButton = { TextButton(onClick = onProfile) { Text("🪪 User Info", color = CrownGold) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close", color = androidx.compose.ui.graphics.Color(0xFFB0A898)) } }
    )
}
