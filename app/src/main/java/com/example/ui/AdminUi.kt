package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.Admin
import com.example.data.AdminLord
import com.example.data.AdminState
import com.example.data.formatCompact
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val ABg = Color(0xFF121216)
private val ACard = Color(0xFF1E1E24)
private val ALine = Color(0xFF3A3A44)
private val AGold = Color(0xFFF2C14E)
private val AText = Color(0xFFEDE8DE)
private val ADim = Color(0xFF9C978C)
private val ARed = Color(0xFFE0614F)
private val logFmt = DateTimeFormatter.ofPattern("MM-dd HH:mm")

/** Admin panel (part 143): find a lord by name or account id, give, warn, mute, announce. Admins only (the server checks). */
@Composable
fun AdminScreen(
    state: AdminState,
    found: List<AdminLord>,
    onLoad: () -> Unit,
    onFind: (String) -> Unit,
    onGive: (String, String, Long, String?, String) -> Unit,
    onAnnounce: (String) -> Unit,
    onWarn: (String, String) -> Unit,
    onMute: (String, Int, String) -> Unit,
    onDismiss: () -> Unit
) {
    LaunchedEffect(Unit) { onLoad() }
    var query by remember { mutableStateOf("") }
    LaunchedEffect(query) { delay(350); if (query.trim().length >= 2) onFind(query.trim()) }
    var picked by remember { mutableStateOf<AdminLord?>(null) }
    var announce by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(Modifier.fillMaxSize().background(ABg).statusBarsPadding().navigationBarsPadding().testTag("admin_screen")) {
            ReportTitleBar("Admin", onBack = onDismiss)
            if (!state.isAdmin) {
                Text("Admins only.", color = ADim, modifier = Modifier.padding(24.dp)); return@Column
            }
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Section("Preview: new march armies") {   // part 235, part 238: choose the army
                    val ctx = androidx.compose.ui.platform.LocalContext.current
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Your own marches walk as a 5-unit squad of the army below, in all 16 directions (Sprite Forge test). Only you see it.",
                            color = ADim, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        androidx.compose.material3.Switch(com.example.data.MarchPreview.on, { com.example.data.MarchPreview.set(ctx, it) },
                            modifier = Modifier.testTag("admin_preview_oathguard"))
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        com.example.data.MarchPreview.ARMIES.forEach { (sheetName, label) ->
                            val picked = com.example.data.MarchPreview.SHEET == sheetName
                            androidx.compose.material3.FilterChip(
                                selected = picked,
                                onClick = { com.example.data.MarchPreview.choose(ctx, sheetName) },
                                label = { Text(label) },
                                modifier = Modifier.testTag("admin_preview_$sheetName"),
                            )
                        }
                    }
                }
                Section("Announcement to kingdom chat") {
                    OutlinedTextField(announce, { announce = it.take(300) }, Modifier.fillMaxWidth().testTag("admin_announce_text"),
                        label = { Text("Message (pinned for 24 h)") }, minLines = 2)
                    Button(onClick = { onAnnounce(announce); announce = "" }, enabled = announce.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = AGold, contentColor = ABg), modifier = Modifier.testTag("admin_announce")) {
                        Text("Post announcement")
                    }
                }
                Section("Find a lord") {
                    OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth().testTag("admin_search"),
                        label = { Text("Name or account id") }, singleLine = true)
                    found.forEach { l ->
                        val on = picked?.id == l.id
                        Row(Modifier.fillMaxWidth().background(if (on) Color(0xFF2E2A1C) else Color.Transparent, RoundedCornerShape(8.dp))
                            .border(BorderStroke(1.dp, if (on) AGold else ALine), RoundedCornerShape(8.dp))
                            .clickable { picked = l }.padding(8.dp).testTag("admin_lord_${l.id}"), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text((l.tag?.let { "[$it] " } ?: "") + l.name + (if (l.bot) " (AI)" else "") + (if (l.admin) " · admin" else ""),
                                    color = AText, fontWeight = FontWeight.Bold)
                                Text("Castle ${l.keep} · ${formatCompact(l.power)} power · ${l.id.take(8)}…", color = ADim, fontSize = 11.sp)
                            }
                            if (l.mutedUntilMs != null) Text("muted", color = ARed, fontSize = 11.sp)
                        }
                    }
                }
                picked?.let { lord ->
                    GiveSection(lord, onGive)
                    ModerateSection(lord, onWarn, onMute)
                }
                AdminMigrationSection()   // part 156
                AdminBotsSection()        // part 160
                AdminCarePackSection()    // part 166
                AdminDistrictWarSection() // part 172
                AdminRealmWarSection()    // part 173
                if (state.mutes.isNotEmpty()) Section("Muted now") {
                    state.mutes.forEach { (name, until) -> Text("$name · until ${fmt(until)}", color = AText, fontSize = 13.sp) }
                }
                Section("Log") {
                    if (state.log.isEmpty()) Text("Nothing yet.", color = ADim, fontSize = 12.sp)
                    state.log.forEach { l ->
                        Text("${fmt(l.atMs)} · ${l.admin} · ${l.action}${l.target?.let { " → $it" } ?: ""}${if (l.label.isNotBlank()) ": ${l.label}" else ""}",
                            color = AText, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

private fun fmt(ms: Long) = if (ms <= 0) "" else Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(logFmt)

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().background(ACard, RoundedCornerShape(12.dp)).border(BorderStroke(1.dp, ALine), RoundedCornerShape(12.dp)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title.uppercase(), color = AGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        content()
    }
}

@Composable
private fun Chips(options: List<Pair<String, String>>, selected: String?, tagPrefix: String, onPick: (String) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { (k, label) ->
            val on = k == selected
            Text(label, color = if (on) ABg else AText, fontSize = 12.sp,
                modifier = Modifier.background(if (on) AGold else Color(0xFF2A2A32), RoundedCornerShape(14.dp))
                    .clickable { onPick(k) }.padding(horizontal = 10.dp, vertical = 6.dp).testTag("${tagPrefix}_$k"))
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun WrapChips(options: List<Pair<String, String>>, selected: String?, tagPrefix: String, onPick: (String) -> Unit) {
    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { (k, label) ->
            val on = k == selected
            Text(label, color = if (on) ABg else AText, fontSize = 12.sp,
                modifier = Modifier.background(if (on) AGold else Color(0xFF2A2A32), RoundedCornerShape(14.dp))
                    .clickable { onPick(k) }.padding(horizontal = 10.dp, vertical = 6.dp).testTag("${tagPrefix}_$k"))
        }
    }
}

@Composable
private fun GiveSection(lord: AdminLord, onGive: (String, String, Long, String?, String) -> Unit) {
    var what by remember(lord.id) { mutableStateOf("GEMS") }
    var key by remember(lord.id) { mutableStateOf<String?>(null) }
    var qty by remember(lord.id) { mutableStateOf("") }
    var note by remember(lord.id) { mutableStateOf("") }
    Section("Give to ${lord.name}") {
        Chips(Admin.GIFTS, what, "admin_gift") { what = it; key = null }
        if (what == "ITEM") Chips(Admin.ITEMS, key, "admin_item") { key = it }
        if (what == "DECOR") WrapChips(Admin.DECORS, key, "admin_decor") { key = it }   // part 145: all pieces in view, Bullishness first
        OutlinedTextField(qty, { qty = it.filter(Char::isDigit).take(9) }, Modifier.fillMaxWidth().testTag("admin_qty"),
            label = { Text(if (what == "DECOR") "Days (0 or empty = permanent)" else "Amount") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        OutlinedTextField(note, { note = it.take(200) }, Modifier.fillMaxWidth(), label = { Text("Note in their mail (optional)") })
        val amount = qty.toLongOrNull() ?: 0L
        val ready = when (what) { "DECOR" -> key != null; "ITEM" -> key != null && amount > 0; else -> amount > 0 }
        Button(onClick = { onGive(lord.id, what, amount, key, note); qty = ""; note = "" }, enabled = ready,
            colors = ButtonDefaults.buttonColors(containerColor = AGold, contentColor = ABg), modifier = Modifier.testTag("admin_give")) {
            Text("Send gift")
        }
    }
}

@Composable
private fun ModerateSection(lord: AdminLord, onWarn: (String, String) -> Unit, onMute: (String, Int, String) -> Unit) {
    var reason by remember(lord.id) { mutableStateOf("") }
    Section("Moderate ${lord.name}") {
        if (lord.admin) { Text("Admins can't be warned or muted.", color = ADim, fontSize = 12.sp); return@Section }
        OutlinedTextField(reason, { reason = it.take(300) }, Modifier.fillMaxWidth().testTag("admin_reason"), label = { Text("Reason") })
        OutlinedButton(onClick = { onWarn(lord.id, reason) }, enabled = reason.isNotBlank(), modifier = Modifier.testTag("admin_warn"),
            border = BorderStroke(1.dp, AGold)) { Text("Send warning by mail", color = AGold) }
        Text("Mute in kingdom and alliance chat:", color = ADim, fontSize = 12.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(1 to "1 h", 24 to "1 day", 72 to "3 days", 168 to "7 days").forEach { (h, label) ->
                OutlinedButton(onClick = { onMute(lord.id, h, reason) }, modifier = Modifier.weight(1f).testTag("admin_mute_$h"),
                    border = BorderStroke(1.dp, ARed)) { Text(label, color = ARed, fontSize = 11.sp) }
            }
        }
        if (lord.mutedUntilMs != null) OutlinedButton(onClick = { onMute(lord.id, 0, "") }, modifier = Modifier.testTag("admin_unmute"),
            border = BorderStroke(1.dp, ALine)) { Text("Lift mute", color = AText) }
    }
}
