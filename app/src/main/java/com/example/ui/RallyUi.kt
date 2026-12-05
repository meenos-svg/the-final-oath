package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AllianceRally
import com.example.data.PlayerEmpire
import com.example.data.RallyCards
import com.example.data.RallyEta
import com.example.data.RallyJoiner
import com.example.data.formatCompact
import com.example.ui.theme.CrownGold
import com.example.ui.theme.ForgedIron
import com.example.ui.theme.ParchmentIvory
import com.example.ui.theme.WeatheredAsh

/** What the rally screens can do (part 154): join with chosen troops, and the leader's War Hall controls. */
class RallyActions(
    val empire: PlayerEmpire?,
    val eta: suspend (String) -> Result<RallyEta>,
    val send: (AllianceRally, Map<String, Long>, () -> Unit) -> Unit,
    val kick: (AllianceRally, String) -> Unit = { _, _ -> },
    val filter: (AllianceRally, List<String>?, Int?) -> Unit = { _, _, _ -> }
)

private val CLASS_LABELS = mapOf("infantry" to "🛡 Infantry", "cavalry" to "🐎 Cavalry", "archers" to "🏹 Ranged", "mages" to "🔮 Mage",
    "siege" to "🪨 Siege", "pikemen" to "🔱 Pikemen")

private fun homeCount(e: PlayerEmpire, k: String): Long = when (k) {
    "infantry" -> e.infantry; "cavalry" -> e.cavalry; "archers" -> e.archers; "mages" -> e.mages; "siege" -> e.siege; "pikemen" -> e.pikemen
    else -> 0L
}

/**
 * Join a rally (part 154): pick troops (only the classes the leader allows), never more than your march cap or the
 * room left; see your march time to the leader next to the muster time left (red when you'd arrive late); and a
 * PvP rally warns that it drops your Peace Shield.
 */
@Composable
fun JoinRallySheet(rally: AllianceRally, actions: RallyActions, onDismiss: () -> Unit) {
    val empire = actions.empire
    var eta by remember { mutableStateOf<RallyEta?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(rally.id) { actions.eta(rally.id).onSuccess { eta = it }.onFailure { error = it.localizedMessage ?: "Couldn't read the rally." } }
    val classes = RallyJoiner.CLASSES.filter { (rally.allowedClasses.isEmpty() || it in rally.allowedClasses) && empire != null && homeCount(empire, it) > 0 }
    val picks = remember { mutableStateMapOf<String, Long>() }
    val pvp = RallyCards.isPvp(rally.targetType)
    var shieldOk by remember { mutableStateOf(false) }
    val total = picks.values.sum()
    val limit = eta?.let { e -> e.maxSend(empire?.let { emp -> classes.sumOf { homeCount(emp, it) } } ?: 0L) } ?: 0L
    LaunchedEffect(eta) {   // start with a sensible army: everything allowed, scaled to fit
        val e = eta ?: return@LaunchedEffect
        if (empire == null || picks.isNotEmpty()) return@LaunchedEffect
        val home = classes.associateWith { homeCount(empire, it) }
        val all = home.values.sum().coerceAtLeast(1)
        val cap = e.maxSend(all)
        home.forEach { (k, v) -> picks[k] = v * cap / all }
    }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = ForgedIron,
        title = { Text("Join rally on ${rally.targetName}", color = CrownGold, fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                error?.let { Text(it, color = Color(0xFFE0402A), fontSize = 13.sp) }
                val e = eta
                if (e == null && error == null) Text("Reading the rally…", color = WeatheredAsh)
                if (e != null) {
                    Text("March to ${rally.leaderName.ifBlank { "the leader" }}: ${RallyCards.clock(e.etaSecs * 1000)}   •   Muster left: ${RallyCards.clock(e.leftSecs * 1000)}",
                        color = if (e.late) Color(0xFFE0402A) else ParchmentIvory, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.testTag("join_eta"))
                    if (e.late) Text("⚡ You'd arrive after the rally marches and be sent home. Speed up your march or pick a closer rally.",
                        color = Color(0xFFF2A33A), fontSize = 12.sp)
                    Text("Room left ${formatCompact(e.room)} • your march holds ${formatCompact(e.marchCap)}", color = WeatheredAsh, fontSize = 12.sp)
                    RallyCards.filterText(rally.allowedClasses, rally.minTier)?.let {
                        Text("🎯 Leader's rule: $it", color = CrownGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    if (classes.isEmpty()) Text("You have no troops at home that this rally takes.", color = WeatheredAsh)
                    classes.forEach { k ->
                        val have = homeCount(empire!!, k)
                        val cur = picks[k] ?: 0L
                        val othersTotal = total - cur
                        val maxHere = minOf(have, (limit - othersTotal).coerceAtLeast(0))
                        Text("${CLASS_LABELS[k] ?: k}: ${formatCompact(cur)} / ${formatCompact(have)}", color = ParchmentIvory, fontSize = 13.sp)
                        Slider(value = cur.toFloat(), onValueChange = { picks[k] = it.toLong().coerceIn(0, maxOf(maxHere, cur)) },
                            valueRange = 0f..have.toFloat().coerceAtLeast(1f),
                            colors = SliderDefaults.colors(thumbColor = CrownGold, activeTrackColor = CrownGold),
                            modifier = Modifier.testTag("join_slider_$k"))
                    }
                    Text("Sending ${formatCompact(total)} / ${formatCompact(limit)}", color = if (total > limit) Color(0xFFE0402A) else CrownGold,
                        fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    if (pvp && e.shield) Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(shieldOk, { shieldOk = it }, colors = CheckboxDefaults.colors(checkedColor = CrownGold), modifier = Modifier.testTag("join_shield_ok"))
                        Text("Joining a war rally drops your Peace Shield. I understand.", color = Color(0xFFF2A33A), fontSize = 12.sp)
                    }
                }
            }
        },
        confirmButton = {
            val e = eta
            val ok = e != null && total in 1..limit && (!pvp || !e.shield || shieldOk)
            TextButton(onClick = { actions.send(rally, picks.filterValues { it > 0 }, onDismiss) }, enabled = ok, modifier = Modifier.testTag("join_send")) {
                Text("⚔ Dispatch", color = if (ok) CrownGold else WeatheredAsh, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = WeatheredAsh) } }
    )
}

/** Pick the muster timer when sounding a rally (part 154): 5, 10, 30 or 60 minutes; a war rally warns about your shield. */
@Composable
fun MusterDialog(targetName: String, pvp: Boolean, shieldUp: Boolean, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = ForgedIron,
        title = { Text(if (pvp) "⚔ War rally on $targetName" else "🐉 Rally on $targetName", color = CrownGold, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("How long should the alliance have to march to your castle?", color = ParchmentIvory, fontSize = 14.sp)
                if (pvp && shieldUp) Text("Sounding a war rally drops your Peace Shield.", color = Color(0xFFF2A33A), fontSize = 13.sp)
                listOf(300 to "5 minutes", 600 to "10 minutes", 1800 to "30 minutes", 3600 to "60 minutes").forEach { (secs, label) ->
                    Text(label, color = ParchmentIvory, fontSize = 16.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0xFF2A2620))
                            .border(BorderStroke(1.dp, CrownGold.copy(alpha = 0.6f)), RoundedCornerShape(10.dp))
                            .clickable { onPick(secs) }.padding(horizontal = 14.dp, vertical = 10.dp).testTag("muster_$secs"))
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = WeatheredAsh) } }
    )
}

/**
 * War Hall roster (part 154): everyone in the rally, whether they've reached the leader (or will be late), what they
 * sent; the leader can send a joiner home and set which troops may join.
 */
@Composable
fun RallyRoster(rally: AllianceRally, myUid: String, nowMs: Long, actions: RallyActions?) {
    val leader = rally.leaderUid == myUid && rally.status == "GATHERING"
    var rules by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        rally.joiners.sortedBy { it.playerId != rally.leaderUid }.forEach { j ->
            val lead = j.playerId == rally.leaderUid
            val status = when {
                lead -> "👑 leader"
                j.arrived(nowMs) -> "✓ arrived"
                j.arrivesAtMs > rally.launchAtEpochMs && rally.status == "GATHERING" -> "⚠ late ${RallyCards.clock(j.arrivesAtMs - nowMs)}"
                else -> "🐎 ${RallyCards.clock(j.arrivesAtMs - nowMs)}"
            }
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(Color(0x22000000)).padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("${j.name.ifBlank { "Lord" }} • ${formatCompact(j.units)} troops", color = ParchmentIvory, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text(j.troops.entries.joinToString("  ") { (k, v) -> "${(CLASS_LABELS[k] ?: k).take(2)}${formatCompact(v)}" },
                        color = WeatheredAsh, fontSize = 11.sp)
                }
                Text(status, color = if (status.startsWith("⚠")) Color(0xFFF2A33A) else CrownGold, fontSize = 11.sp)
                if (leader && !lead && actions != null) {
                    Spacer(Modifier.width(6.dp))
                    Text("Send home", color = Color(0xFFE0402A), fontSize = 11.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { actions.kick(rally, j.playerId) }
                            .padding(horizontal = 6.dp, vertical = 3.dp).testTag("rally_kick_${j.playerId}"))
                }
            }
        }
        if (leader && actions != null) Text("🎯 Troop rules: " + (RallyCards.filterText(rally.allowedClasses, rally.minTier) ?: "anyone"),
            color = CrownGold, fontSize = 13.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { rules = true }.padding(4.dp).testTag("rally_rules"))
    }
    if (rules && actions != null) RallyRulesDialog(rally, onSave = { c, t -> rules = false; actions.filter(rally, c, t) }, onDismiss = { rules = false })
}

/** The leader's troop rules: which classes may join, and the lowest tier. */
@Composable
private fun RallyRulesDialog(rally: AllianceRally, onSave: (List<String>?, Int?) -> Unit, onDismiss: () -> Unit) {
    val chosen = remember { mutableStateMapOf<String, Boolean>().apply { RallyJoiner.CLASSES.forEach { put(it, rally.allowedClasses.isEmpty() || it in rally.allowedClasses) } } }
    var tier by remember { mutableStateOf(rally.minTier.coerceAtLeast(1)) }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = ForgedIron,
        title = { Text("Who may join", color = CrownGold, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                RallyJoiner.CLASSES.forEach { k ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(chosen[k] == true, { chosen[k] = it }, colors = CheckboxDefaults.colors(checkedColor = CrownGold))
                        Text(CLASS_LABELS[k] ?: k, color = ParchmentIvory)
                    }
                }
                Text("Lowest tier: " + if (tier <= 1) "any" else "T$tier+", color = ParchmentIvory, modifier = Modifier.padding(top = 6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (1..4).forEach { t ->
                        Text(if (t == 1) "Any" else "T$t+", color = if (tier == t) Color(0xFF15120F) else ParchmentIvory, fontWeight = FontWeight.Bold,
                            modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(if (tier == t) CrownGold else Color(0xFF2A2620))
                                .clickable { tier = t }.padding(horizontal = 10.dp, vertical = 6.dp))
                    }
                }
            }
        },
        confirmButton = {
            val picked = RallyJoiner.CLASSES.filter { chosen[it] == true }
            TextButton(onClick = { onSave(if (picked.size == RallyJoiner.CLASSES.size) null else picked, if (tier >= 2) tier else null) },
                enabled = picked.isNotEmpty()) { Text("Save", color = CrownGold, fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = WeatheredAsh) } }
    )
}
