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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import com.example.data.AllianceMemberInfo
import com.example.data.DistrictChoices
import com.example.data.DistrictPanel
import com.example.data.DistrictRules
import com.example.data.DistrictSiege
import com.example.data.DistrictWarRepository
import com.example.data.DistrictWarStatus
import com.example.data.Landmark
import com.example.data.formatCompact
import com.example.ui.theme.BurnishedCharcoal
import com.example.ui.theme.CrownGold
import com.example.ui.theme.EmberCrimson
import com.example.ui.theme.ForgedIron
import com.example.ui.theme.GildedHighlight
import com.example.ui.theme.ParchmentIvory
import com.example.ui.theme.RoyalAzure
import com.example.ui.theme.WeatheredAsh
import kotlinx.coroutines.launch

/** Part 171: the war banner over the map: my alliance's sieges with a live countdown. */
@Composable
fun DistrictWarBanner(status: DistrictWarStatus, phoneNowMs: Long, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val now = phoneNowMs + status.clockSkewMs
    val siege = status.mine.minByOrNull { if (it.active) 0L else it.windowStartMs } ?: return
    val defend = siege.side == "DEFEND"
    Row(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (siege.active) Color(0xE65A1712) else Color(0xE6241A10))
            .border(BorderStroke(1.dp, if (siege.active) EmberCrimson else CrownGold), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp)
            .testTag("district_war_banner"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(if (defend) "🛡" else "⚔", fontSize = 16.sp)
        Spacer(Modifier.width(8.dp))
        Column {
            Text(if (siege.active) (if (defend) "SIEGE: DEFEND" else "SIEGE WINDOW OPEN") else "SIEGE DECLARED",
                color = if (siege.active) Color(0xFFFFB4A0) else CrownGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Text(DistrictRules.bannerLine(siege, now), color = ParchmentIvory, fontSize = 12.sp, maxLines = 1)
        }
    }
}

/** Inside a gate / Keep / Grand Fortress sheet: Fortified Peace or the open siege, and the Declare button. */
@Composable
fun DistrictSiegeSection(landmark: Landmark, status: DistrictWarStatus, phoneNowMs: Long, onDeclare: () -> Unit) {
    val now = phoneNowMs + status.clockSkewMs
    val siege = status.siegeOn(landmark.id)
    Surface(color = BurnishedCharcoal, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, if (siege?.active == true) EmberCrimson else CrownGold.copy(alpha = 0.5f))) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(when (landmark.kind) {
                "KEEP" -> "Capital Keep: its holder is the district's Ruling House (+${DistrictRules.RULER_PROD}% production, +${DistrictRules.RULER_ATK}% attack for members living here, ${DistrictRules.TAX_PCT}% of others' gathering)."
                "FORTRESS" -> "Grand Fortress: +${DistrictRules.FORTRESS_PROD}% production, +${DistrictRules.FORTRESS_ATK}% attack for its holders living in this district."
                else -> "Gate: its holders (and pact allies) march through; everyone else is shut out."
            }, color = GildedHighlight, fontSize = 13.sp)
            when {
                !status.launched -> Text("The District Wars haven't begun in this realm yet.", color = WeatheredAsh, fontSize = 12.sp)
                siege == null -> {
                    Text("Fortified Peace: it can only be attacked in a Siege Window. An R4 or R5 declares a siege; the window opens ${DistrictRules.NOTICE_MIN / 60} h later and lasts ${DistrictRules.WINDOW_MIN / 60} h. Hold it ${DistrictRules.HOLD_MIN} min in a row to win (or hold it longest).",
                        color = WeatheredAsh, fontSize = 12.sp)
                    if (status.canDeclare) {
                        OutlinedButton(onClick = onDeclare, border = BorderStroke(1.dp, EmberCrimson), modifier = Modifier.fillMaxWidth().testTag("declare_siege")) {
                            Text("⚔ Declare a siege", color = ParchmentIvory)
                        }
                    }
                }
                else -> {
                    Text("[${siege.attacker ?: "?"}] besiege it" + (siege.defender?.let { " from [$it]" } ?: " (guardians)") + ".",
                        color = ParchmentIvory, fontSize = 13.sp)
                    Text(DistrictRules.bannerLine(siege, now), color = if (siege.active) Color(0xFFFFB4A0) else CrownGold, fontSize = 12.sp)
                    if (siege.active && siege.side == null) Text("Only the two sides of this siege can attack it.", color = WeatheredAsh, fontSize = 12.sp)
                    if (!siege.active) Text("No attacks until the window opens.", color = WeatheredAsh, fontSize = 12.sp)
                }
            }
        }
    }
}

/** The district panel: ruler, officers, buffs, gates, capitals, leaderboard and the phase clock. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DistrictPanelSheet(
    realmId: String, slot: Int, status: DistrictWarStatus, phoneNowMs: Long,
    myAllianceTag: String, amLeader: Boolean, members: List<AllianceMemberInfo>,
    onJump: (Long, Long) -> Unit, onDismiss: () -> Unit
) {
    val repo = remember { DistrictWarRepository() }
    val scope = rememberCoroutineScope()
    var panel by remember { mutableStateOf<DistrictPanel?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableStateOf(0) }
    var appointing by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(realmId, slot, reload) { repo.panel(realmId, slot).onSuccess { panel = it }.onFailure { error = it.localizedMessage } }
    val now = phoneNowMs + status.clockSkewMs

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = ForgedIron) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp).testTag("district_panel"),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val p = panel
            Text(p?.name ?: com.example.data.Districts.NAMES.getOrElse(slot) { "District" }, color = CrownGold, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            if (status.launched) {
                Text("${DistrictRules.phaseName(status.phase)}" + (status.nextPhase?.let { " · ${DistrictRules.phaseName(it)} in ${DistrictRules.clock((status.nextPhaseAtMs - now) / 1000L)}" } ?: ""),
                    color = GildedHighlight, fontSize = 13.sp)
            } else Text("The District Wars haven't begun in this realm yet.", color = WeatheredAsh, fontSize = 13.sp)
            error?.let { Text(it, color = EmberCrimson, fontSize = 12.sp) }
            if (p == null) { Text("Loading…", color = WeatheredAsh); Spacer(Modifier.height(24.dp)); return@Column }

            Text("Lords: ${p.lords} / ${p.cap}", color = ParchmentIvory, fontSize = 14.sp)
            DwSection("RULING HOUSE") {
                if (p.rulerTag == null) Text(if (p.kind == "CORE") "The Crownlands answer to the Realm Throne." else "No one rules here yet. Take the Capital Keep.", color = WeatheredAsh, fontSize = 13.sp)
                else {
                    Text("[${p.rulerTag}] ${p.rulerName.orEmpty()}", color = CrownGold, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text("+${DistrictRules.RULER_PROD}% production and +${DistrictRules.RULER_ATK}% attack for its members living here; ${DistrictRules.TAX_PCT}% of what others gather here, shared hourly.",
                        color = GildedHighlight, fontSize = 12.sp)
                    if (p.taxTotal > 0) Text("Tax collected so far: ${formatCompact(p.taxTotal)}", color = WeatheredAsh, fontSize = 12.sp)
                    val iRule = myAllianceTag.isNotBlank() && myAllianceTag == p.rulerTag && amLeader
                    listOf("MARSHAL", "STEWARD", "WARDEN").forEach { t ->
                        val o = p.officers.firstOrNull { it.title == t }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(t.lowercase().replaceFirstChar { it.uppercase() }, color = WeatheredAsh, fontSize = 13.sp, modifier = Modifier.weight(0.35f))
                            Text(o?.name ?: "—", color = ParchmentIvory, fontSize = 13.sp, modifier = Modifier.weight(0.45f))
                            if (iRule) TextButton(onClick = { appointing = t }) { Text("Name", color = CrownGold, fontSize = 12.sp) }
                        }
                    }
                }
            }
            if (p.gates.isNotEmpty()) DwSection("GATES") { p.gates.forEach { DwStructureRow(it, now, status.siegeOn(it.id), onJump = null) } }
            if (p.capitals.isNotEmpty()) DwSection("CAPITALS") { p.capitals.forEach { DwStructureRow(it, now, status.siegeOn(it.id), onJump = null) } }
            if (p.leaders.isNotEmpty()) DwSection("STRONGEST HERE") {
                p.leaders.forEachIndexed { i, l ->
                    Row(Modifier.fillMaxWidth()) {
                        Text("${i + 1}. [${l.tag}] ${l.name}", color = ParchmentIvory, fontSize = 13.sp, modifier = Modifier.weight(1f), maxLines = 1)
                        Text("${l.lords} lords · ${formatCompact(l.power)}", color = WeatheredAsh, fontSize = 12.sp)
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
        }
    }

    appointing?.let { title ->
        AlertDialog(onDismissRequest = { appointing = null },
            title = { Text("Name a ${title.lowercase()}", color = CrownGold) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    TextButton(onClick = {
                        scope.launch { repo.appoint(slot, title, null).onFailure { error = it.localizedMessage }; reload++ }; appointing = null
                    }) { Text("Leave it empty", color = WeatheredAsh) }
                    members.forEach { m ->
                        TextButton(onClick = {
                            scope.launch { repo.appoint(slot, title, m.id).onFailure { error = it.localizedMessage }; reload++ }; appointing = null
                        }) { Text(m.name, color = ParchmentIvory) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { appointing = null }) { Text("Close", color = CrownGold) } })
    }
}

@Composable
private fun DwSection(title: String, body: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, color = CrownGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        body()
    }
}

@Composable
private fun DwStructureRow(s: com.example.data.DistrictStructure, now: Long, siege: DistrictSiege?, onJump: ((Long, Long) -> Unit)?) {
    val state = when {
        siege?.active == true -> "⚔ under siege"
        siege != null -> "⚔ siege declared"
        s.state == "SEALED" -> "sealed"
        s.peaceUntilMs > now -> "peace ${DistrictRules.clock((s.peaceUntilMs - now) / 1000L)}"
        else -> null
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(s.name, color = ParchmentIvory, fontSize = 13.sp, modifier = Modifier.weight(1f), maxLines = 1)
        Text(listOfNotNull(s.holder?.let { "[$it]" } ?: if (s.state == "OPEN" || s.kind != "GATE") "unclaimed" else null, state).joinToString(" · "),
            color = if (siege != null) Color(0xFFFFB4A0) else WeatheredAsh, fontSize = 12.sp)
    }
}

/** New and migrating lords pick their district (part 171); the emptiest is suggested. */
@Composable
fun DistrictPickerDialog(choices: DistrictChoices, onPick: (Int, String, Boolean) -> Unit, onLater: () -> Unit) {
    AlertDialog(onDismissRequest = onLater,
        title = { Text("Choose your district", color = CrownGold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.testTag("district_picker")) {
                Text("The realm is split into four walled districts around the Crownlands. Your castle can move to any one that isn't full, free, today only.",
                    color = ParchmentIvory, fontSize = 13.sp)
                choices.districts.forEach { d ->
                    val mine = d.slot == choices.mine
                    Surface(color = BurnishedCharcoal, shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (mine) CrownGold else if (d.slot == choices.suggested) RoyalAzure else Color(0x33FFFFFF)),
                        modifier = Modifier.fillMaxWidth().clickable(enabled = !d.full) { onPick(d.slot, d.name, mine) }) {
                        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(d.name + if (mine) " (you are here)" else if (d.slot == choices.suggested) " (fewest lords)" else "",
                                    color = if (d.full) WeatheredAsh else ParchmentIvory, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                Text("${d.lords} / ${d.cap} lords" + (d.ruler?.let { " · ruled by [$it]" } ?: ""), color = WeatheredAsh, fontSize = 12.sp)
                            }
                            Text(if (d.full) "Full" else if (mine) "Stay" else "Move", color = if (d.full) WeatheredAsh else CrownGold, fontSize = 13.sp)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onLater) { Text("Decide later", color = WeatheredAsh) } })
}
