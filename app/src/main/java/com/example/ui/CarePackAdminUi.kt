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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CarePackInfo
import com.example.data.CarePackRepository
import com.example.ui.theme.CrownGold
import com.example.ui.theme.ParchmentIvory
import com.example.ui.theme.WeatheredAsh
import kotlinx.coroutines.launch

private val CCard = Color(0xFF1C1712)
private val CLine = Color(0xFF3A3024)

@Composable
private fun PackChip(label: String, on: Boolean, tag: String, onClick: () -> Unit) {
    Text(label, color = if (on) Color.Black else CrownGold, fontSize = 12.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(if (on) CrownGold else Color.Transparent)
            .border(BorderStroke(1.dp, CrownGold), RoundedCornerShape(6.dp)).clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp).testTag(tag))
}

/** Admin panel section (part 166): send a tier of world care pack to every lord in a realm, with a saying of the Oath. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminCarePackSection() {
    val repo = remember { CarePackRepository() }
    val scope = rememberCoroutineScope()
    var info by remember { mutableStateOf<CarePackInfo?>(null) }
    var msg by remember { mutableStateOf<String?>(null) }
    var tier by remember { mutableStateOf("SQUIRE") }
    var realm by remember { mutableStateOf<String?>(null) }   // null = every realm
    var saying by remember { mutableStateOf<Int?>(null) }     // 1-based; null = random
    var note by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf(false) }
    var sending by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { repo.info().onSuccess { info = it }.onFailure { msg = it.localizedMessage } }

    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(CCard).border(BorderStroke(1.dp, CLine), RoundedCornerShape(10.dp))
        .padding(10.dp).testTag("admin_care_packs"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("World care packs", color = CrownGold, fontWeight = FontWeight.Bold)
        val i = info
        if (i == null) { Text(msg ?: "Loading…", color = WeatheredAsh, fontSize = 12.sp); return@Column }

        Text("Tier", color = ParchmentIvory, fontSize = 12.sp)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            i.tiers.forEach { t -> PackChip("${t.icon} ${t.name}", tier == t.key, "care_tier_${t.key}") { tier = t.key } }
        }
        val t = i.tiers.firstOrNull { it.key == tier }
        t?.let { Text(it.lines, color = WeatheredAsh, fontSize = 11.sp) }

        Text("Send to", color = ParchmentIvory, fontSize = 12.sp)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            PackChip("Every realm (${i.allLords})", realm == null, "care_realm_all") { realm = null }
            i.realms.forEach { r -> PackChip("${r.name} (${r.lords})", realm == r.id, "care_realm_${r.id}") { realm = r.id } }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Saying", color = ParchmentIvory, fontSize = 12.sp)
            PackChip("Random", saying == null, "care_saying_random") { saying = null }
            PackChip("Pick next ›", saying != null, "care_saying_next") { saying = ((saying ?: 0) % i.sayings.size) + 1 }
        }
        Text(saying?.let { "“${i.sayings[it - 1]}”" } ?: "A random saying of the Oath is drawn when you send.",
            color = ParchmentIvory, fontSize = 12.sp, fontStyle = FontStyle.Italic)

        OutlinedTextField(note, { note = it.take(300) }, Modifier.fillMaxWidth(),
            label = { Text("Note from the stewards (optional)", fontSize = 10.sp) }, minLines = 2)

        OutlinedButton(onClick = { confirm = true }, enabled = !sending, border = BorderStroke(1.dp, CrownGold),
            modifier = Modifier.fillMaxWidth().testTag("care_send")) { Text(if (sending) "Sending…" else "Send care pack", color = CrownGold) }
        Text("Goes to real lords only (no bots) as mail; resources arrive as crates in their bag.", color = WeatheredAsh, fontSize = 11.sp)
        msg?.let { Text(it, color = ParchmentIvory, fontSize = 12.sp) }

        if (confirm && t != null) {
            val who = realm?.let { id -> i.realms.firstOrNull { it.id == id }?.let { "${it.lords} lords in ${it.name}" } } ?: "all ${i.allLords} lords in every realm"
            AlertDialog(onDismissRequest = { confirm = false },
                title = { Text("Send ${t.icon} ${t.name}?") },
                text = { Text("To $who. This can't be taken back.") },
                confirmButton = {
                    TextButton(onClick = {
                        confirm = false; sending = true
                        scope.launch {
                            msg = repo.send(tier, realm, saying, note).fold({ note = ""; it }, { it.localizedMessage ?: "Failed." })
                            sending = false
                        }
                    }, modifier = Modifier.testTag("care_confirm")) { Text("Send") }
                },
                dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } })
        }
    }
}
