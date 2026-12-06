package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AdminWarRealm
import com.example.data.DistrictRules
import com.example.data.DistrictWarAdminRepository
import com.example.ui.theme.CrownGold
import com.example.ui.theme.EmberCrimson
import com.example.ui.theme.ParchmentIvory
import com.example.ui.theme.WeatheredAsh
import kotlinx.coroutines.launch

private val WCard = Color(0xFF1C1712)
private val WLine = Color(0xFF3A3024)

@Composable
private fun WarChip(label: String, on: Boolean = false, danger: Boolean = false, tag: String, onClick: () -> Unit) {
    val c = if (danger) EmberCrimson else CrownGold
    Text(label, color = if (on) Color.Black else c, fontSize = 12.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(if (on) c else Color.Transparent)
            .border(BorderStroke(1.dp, c), RoundedCornerShape(6.dp)).clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp).testTag(tag))
}

/** Admin panel (part 172): start, jump, speed up and reset the District Wars while we test. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminDistrictWarSection() {
    val repo = remember { DistrictWarAdminRepository() }
    val scope = rememberCoroutineScope()
    var realms by remember { mutableStateOf<List<AdminWarRealm>>(emptyList()) }
    var pick by remember { mutableStateOf<String?>(null) }
    var msg by remember { mutableStateOf<String?>(null) }
    var mail by remember { mutableStateOf(false) }
    var reload by remember { mutableStateOf(0) }
    var confirm by remember { mutableStateOf<Pair<String, String?>?>(null) }   // action, target
    LaunchedEffect(reload) { repo.info().onSuccess { realms = it; if (pick == null) pick = it.firstOrNull { r -> r.lords > 0 }?.id ?: it.firstOrNull()?.id }.onFailure { msg = it.localizedMessage } }
    fun run(action: String, target: String? = null) {
        val r = pick ?: return
        scope.launch { msg = repo.act(r, action, target, mail).fold({ it }, { it.localizedMessage ?: "Failed." }); reload++ }
    }

    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(WCard).border(BorderStroke(1.dp, WLine), RoundedCornerShape(10.dp))
        .padding(10.dp).testTag("admin_district_war"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("District Wars (testing)", color = CrownGold, fontWeight = FontWeight.Bold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            realms.forEach { r -> WarChip("${r.name} (${r.lords})", pick == r.id, tag = "war_realm_${r.id}") { pick = r.id } }
        }
        val r = realms.firstOrNull { it.id == pick }
        if (r == null) { Text(msg ?: "Loading…", color = WeatheredAsh, fontSize = 12.sp); return@Column }
        Text("Phase: ${DistrictRules.phaseName(r.phase)}" + if (r.launchedAtMs > 0) " · day ${((System.currentTimeMillis() - r.launchedAtMs) / 86_400_000L) + 1}" else "",
            color = ParchmentIvory, fontSize = 13.sp)
        if (r.sieges.isNotEmpty()) r.sieges.forEach { Text("⚔ $it", color = Color(0xFFFFB4A0), fontSize = 12.sp) }
        Text(r.rulers.joinToString(" · "), color = WeatheredAsh, fontSize = 11.sp)

        Text("Phase clock", color = ParchmentIvory, fontSize = 12.sp)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            WarChip("Start (day 1)", tag = "war_start") { confirm = "START" to null }
            WarChip("Border Wars (day 8)", tag = "war_border") { confirm = "BORDER_WARS" to null }
            WarChip("Crownlands (day 22)", tag = "war_crown") { confirm = "CROWNLANDS" to null }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(mail, { mail = it })
            Text("Mail every lord the phase announcement", color = WeatheredAsh, fontSize = 12.sp)
        }
        Text("Sieges", color = ParchmentIvory, fontSize = 12.sp)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            WarChip("Open windows now", tag = "war_open") { run("OPEN_SIEGES") }
            WarChip("Attackers win", tag = "war_win") { run("WIN_SIEGES") }
            WarChip("Defenders hold", tag = "war_fail") { run("FAIL_SIEGES") }
            WarChip("Clear 24 h peace", tag = "war_peace") { run("CLEAR_PEACE") }
        }
        Text("Gates (tap to seal / open)", color = ParchmentIvory, fontSize = 12.sp)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            r.gates.forEach { g ->
                WarChip("${g.code} ${when (g.state) { "SEALED" -> "🔒"; "HELD" -> "[${g.holder ?: "?"}]"; else -> "open" }}",
                    on = g.state == "SEALED", tag = "war_gate_${g.code}") { run(if (g.state == "SEALED") "OPEN_GATE" else "SEAL_GATE", g.code) }
            }
        }
        WarChip("Reset to before launch", danger = true, tag = "war_reset") { confirm = "RESET" to null }
        msg?.let { Text(it, color = ParchmentIvory, fontSize = 12.sp) }
    }

    confirm?.let { (action, target) ->
        val what = when (action) {
            "START" -> "Start the District Wars in ${realms.firstOrNull { it.id == pick }?.name}? Every gate seals."
            "BORDER_WARS" -> "Jump to the Border Wars (day 8)? Border gates open."
            "CROWNLANDS" -> "Jump to the Crownlands Conquest (day 22)? Every gate opens."
            else -> "Reset everything to before launch? Sieges are cancelled, garrisons go home with their troops, rulers and officers are cleared."
        }
        AlertDialog(onDismissRequest = { confirm = null },
            title = { Text("Are you sure?") }, text = { Text(what) },
            confirmButton = { TextButton(onClick = { confirm = null; run(action, target) }, modifier = Modifier.testTag("war_confirm")) { Text("Do it") } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancel") } })
    }
}
