package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import com.example.data.BotAdminRepository
import com.example.data.BotLevels
import com.example.data.BotSettings
import com.example.ui.theme.CrownGold
import com.example.ui.theme.ParchmentIvory
import com.example.ui.theme.WeatheredAsh
import kotlinx.coroutines.launch

private val BCard = Color(0xFF1C1712)
private val BLine = Color(0xFF3A3024)

/** A row of 1–5 chips; [allowDefault] adds a "Default" chip that means null. */
@Composable
private fun LevelChips(selected: Int?, allowDefault: Boolean, tag: String, onPick: (Int?) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        val opts: List<Int?> = (if (allowDefault) listOf<Int?>(null) else emptyList()) + (1..5).toList()
        opts.forEach { v ->
            val on = v == selected
            Text(v?.toString() ?: "Default", color = if (on) Color.Black else CrownGold, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(if (on) CrownGold else Color.Transparent)
                    .border(BorderStroke(1.dp, CrownGold), RoundedCornerShape(6.dp)).clickable { onPick(v) }
                    .padding(horizontal = 8.dp, vertical = 3.dp).testTag("${tag}_${v ?: "d"}"))
        }
    }
}

@Composable
private fun ToggleChip(label: String, on: Boolean, tag: String, onClick: () -> Unit) {
    Text(label, color = if (on) Color.Black else CrownGold, fontSize = 12.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(if (on) CrownGold else Color.Transparent)
            .border(BorderStroke(1.dp, CrownGold), RoundedCornerShape(6.dp)).clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 3.dp).testTag(tag))
}

/** Alliance settings row (part 162): may AI lords join or ask to join? Saved at once (R4/R5). */
@Composable
fun AcceptBotsRow(allianceId: String) {
    val repo = remember { BotAdminRepository() }
    val scope = rememberCoroutineScope()
    var on by remember(allianceId) { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(allianceId) { repo.acceptBots(allianceId).onSuccess { on = it } }
    val cur = on ?: return
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()
        .clickable { scope.launch { repo.setAcceptBots(!cur).onSuccess { on = it } } }.testTag("alliance_accept_bots")) {
        androidx.compose.material3.Checkbox(cur, { v -> scope.launch { repo.setAcceptBots(v).onSuccess { on = it } } })
        Column {
            Text("AI lords may join", color = ParchmentIvory, fontSize = 13.sp)
            Text("Bots (marked AI) can join or ask to join; never more bots than humans.", color = WeatheredAsh, fontSize = 11.sp)
        }
    }
}

/** Admin panel section (part 160): bot strength 1–5 for the game and per realm, and how many bots each realm has. */
@Composable
fun AdminBotsSection() {
    val repo = remember { BotAdminRepository() }
    val scope = rememberCoroutineScope()
    var s by remember { mutableStateOf<BotSettings?>(null) }
    var msg by remember { mutableStateOf<String?>(null) }
    fun reload() { scope.launch { repo.settings().onSuccess { s = it }.onFailure { msg = it.localizedMessage } } }
    LaunchedEffect(Unit) { reload() }
    fun done(r: Result<String>) { msg = r.getOrElse { it.localizedMessage ?: "Failed." }; reload() }

    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(BCard).border(BorderStroke(1.dp, BLine), RoundedCornerShape(10.dp))
        .padding(10.dp).testTag("admin_bots"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Bots", color = CrownGold, fontWeight = FontWeight.Bold)
        val st = s
        if (st == null) { Text(msg ?: "Loading…", color = WeatheredAsh, fontSize = 12.sp); return@Column }
        Text("Strength for every realm", color = ParchmentIvory, fontSize = 12.sp)
        LevelChips(st.strength, allowDefault = false, tag = "bots_default") { v -> if (v != null) scope.launch { done(repo.setDefault(v)) } }
        Text(BotLevels.INFO.first { it.first == st.strength }.second, color = WeatheredAsh, fontSize = 11.sp)
        // part 162: social life
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Social", color = ParchmentIvory, fontSize = 12.sp)
            ToggleChip(if (st.social) "On" else "Off", st.social, "bots_social") { scope.launch { done(repo.setConfig("bot_social", if (st.social) 0 else 1)) } }
            Text("Chat", color = ParchmentIvory, fontSize = 12.sp)
            ToggleChip(if (st.chat) "On" else "Off", st.chat, "bots_chat") { scope.launch { done(repo.setConfig("bot_chat", if (st.chat) 0 else 1)) } }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Drama", color = ParchmentIvory, fontSize = 12.sp)
            listOf(1 to "Calm", 2 to "Normal", 3 to "Dramatic").forEach { (v, l) ->
                ToggleChip(l, st.drama == v, "bots_drama_$v") { scope.launch { done(repo.setConfig("bot_drama", v)) } }
            }
        }
        Text("Teamwork: bots send helps, reinforce raided allies (and bring troops home later), join alliance rallies and defend alliance landmarks — more often at higher strength. From strength 3 they remember rivals they saw march nearby and like to hit a castle whose army just left.", color = WeatheredAsh, fontSize = 11.sp)
        Text("Bots have loyalty, ambition and temper. Unhappy bots grumble in alliance chat, leave, and join or ask to join other alliances (human ones too, if they accept AI lords; never more bots than humans there).",
            color = WeatheredAsh, fontSize = 11.sp)
        Text("Bots only see what a player could: public power, guessed with the level's error. Each bot lives in its own time zone, sleeps around 3 am there and plays in 3 sessions a day. 2 in 10 new bots are hermits (farm only, never war).",
            color = WeatheredAsh, fontSize = 11.sp)
        st.realms.forEach { r ->
            var strength by remember(r.id, r.strength) { mutableStateOf(r.strength) }
            var target by remember(r.id, r.target) { mutableStateOf(r.target?.toString().orEmpty()) }
            Column(Modifier.fillMaxWidth().border(BorderStroke(1.dp, BLine), RoundedCornerShape(8.dp)).padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("${r.name} · ${r.humans} lords · ${r.bots} bots (${r.awake} awake, ${r.inHuman} in human alliances)", color = ParchmentIvory, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                LevelChips(strength, allowDefault = true, tag = "bots_${r.id}") { strength = it }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(target, { target = it.filter(Char::isDigit).take(4) }, Modifier.weight(1f),
                        label = { Text("Bot count (empty = leave as is)", fontSize = 10.sp) }, singleLine = true)
                    OutlinedButton(onClick = { scope.launch { done(repo.setRealm(r.id, strength, target.toIntOrNull())) } },
                        border = BorderStroke(1.dp, CrownGold), modifier = Modifier.testTag("bots_save_${r.id}")) { Text("Apply", color = CrownGold) }
                }
            }
        }
        Text("Apply adds bots (new names, levels near the realm's lords, small bot alliances) or retires the weakest bots at home.",
            color = WeatheredAsh, fontSize = 11.sp)
        msg?.let { Text(it, color = ParchmentIvory, fontSize = 12.sp) }
    }
}
