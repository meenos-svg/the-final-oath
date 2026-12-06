package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.MigrationPreview
import com.example.data.RealmInfo
import com.example.data.RealmMigrationRepository
import com.example.data.RealmStatus
import com.example.data.formatCompact
import com.example.ui.theme.CrownGold
import com.example.ui.theme.ForgedIron
import com.example.ui.theme.ParchmentIvory
import com.example.ui.theme.WeatheredAsh
import kotlinx.coroutines.launch

private val MOk = Color(0xFF5FD08A)
private val MBad = Color(0xFFE0614F)
private val MAmber = Color(0xFFF2A33A)
private val MCard = Color(0xFF1C1712)
private val MLine = Color(0xFF3A3024)

private fun statusColor(s: RealmStatus) = when (s) {
    RealmStatus.OPEN -> MOk
    RealmStatus.PROTECTED_NEW_REALM -> Color(0xFF6FB7FF)
    RealmStatus.FULL -> MAmber
    RealmStatus.MAINTENANCE -> MBad
    RealmStatus.CLOSED -> Color(0xFF8A8A8A)
}

/**
 * Part 156: the realm browser. Every realm with its status, population, king and top lords;
 * 👁 opens its map, "Move here" opens the pre-flight checklist.
 */
@Composable
fun RealmBrowserScreen(
    onViewMap: (String) -> Unit,
    onMigrate: (realmId: String, realmName: String, useItem: Boolean, acceptForfeit: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val repo = remember { RealmMigrationRepository() }
    val scope = rememberCoroutineScope()
    var realms by remember { mutableStateOf<List<RealmInfo>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var checking by remember { mutableStateOf<RealmInfo?>(null) }
    LaunchedEffect(Unit) {
        repo.directory().onSuccess { realms = it }.onFailure { error = it.localizedMessage ?: "Couldn't load the realms." }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(Modifier.fillMaxSize().background(ForgedIron).statusBarsPadding().navigationBarsPadding().testTag("realm_browser")) {
            ReportTitleBar("Realms", onBack = onDismiss)
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Browse any realm and look at its map. Moving your castle needs Castle 6+, no alliance, every march home, " +
                    "and 60,000 Gems or a Realm Passage.", color = WeatheredAsh, fontSize = 12.sp)
                when {
                    error != null -> Text(error!!, color = MBad)
                    realms == null -> Text("Reading the realm registry…", color = WeatheredAsh)
                    else -> realms!!.forEach { r -> RealmCard(r, onViewMap = { onViewMap(r.id); onDismiss() }, onMove = { checking = r }) }
                }
            }
        }
    }
    checking?.let { r ->
        MigrationChecklistDialog(r, repo,
            onMove = { useItem, accept -> onMigrate(r.id, r.name, useItem, accept); checking = null; onDismiss() },
            onDismiss = { checking = null; scope.launch { repo.directory().onSuccess { realms = it } } })
    }
}

@Composable
private fun RealmCard(r: RealmInfo, onViewMap: () -> Unit, onMove: () -> Unit) {
    var open by remember(r.id) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(MCard)
        .border(BorderStroke(1.dp, if (r.home) CrownGold else MLine), RoundedCornerShape(12.dp))
        .clickable { open = !open }.padding(12.dp).testTag("realm_card_${r.id}"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(r.displayName, color = ParchmentIvory, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
            Text(if (r.home) "Home" else r.status.label, color = if (r.home) CrownGold else statusColor(r.status), fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.border(BorderStroke(1.dp, if (r.home) CrownGold else statusColor(r.status)), RoundedCornerShape(8.dp))
                    .padding(horizontal = 6.dp, vertical = 1.dp))
        }
        Text("${r.populationText} · ${r.ageDays} days old" + (r.powerCap?.let { " · power ≤ ${formatCompact(it)}" } ?: ""),
            color = WeatheredAsh, fontSize = 12.sp)
        Text("👑 " + (r.king?.let { (r.kingTag?.let { t -> "[$t] " } ?: "") + it } ?: "No sovereign yet"), color = ParchmentIvory, fontSize = 12.sp)
        r.warBanner?.let { Text("🏆 $it", color = CrownGold, fontSize = 12.sp) }   // part 173
        if (open) {
            if (r.topLords.isNotEmpty()) {
                Text("STRONGEST LORDS", color = CrownGold, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
                r.topLords.forEachIndexed { i, l ->
                    Row { Text("${i + 1}. " + (l.tag?.let { "[$it] " } ?: "") + l.name, color = ParchmentIvory, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        Text("C${l.castle} · ${formatCompact(l.power)}", color = WeatheredAsh, fontSize = 12.sp) }
                }
            }
            if (r.topAlliances.isNotEmpty()) {
                Text("TOP ALLIANCES", color = CrownGold, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
                r.topAlliances.forEachIndexed { i, a ->
                    Row { Text("${i + 1}. " + (a.tag?.let { "[$it] " } ?: "") + a.name, color = ParchmentIvory, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        Text("${a.members} · ${formatCompact(a.power)}", color = WeatheredAsh, fontSize = 12.sp) }
                }
            }
            if (r.topLords.isEmpty() && r.topAlliances.isEmpty()) Text("No lords have settled here yet.", color = WeatheredAsh, fontSize = 12.sp)
        } else Text("Tap for rankings", color = WeatheredAsh, fontSize = 11.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
            OutlinedButton(onClick = onViewMap, border = BorderStroke(1.dp, CrownGold.copy(alpha = 0.7f)), modifier = Modifier.weight(1f).testTag("realm_view_${r.id}")) {
                Text("👁 View map", color = CrownGold)
            }
            if (!r.home) OutlinedButton(onClick = onMove, enabled = r.status.canJoin, border = BorderStroke(1.dp, if (r.status.canJoin) CrownGold else MLine),
                modifier = Modifier.weight(1f).testTag("realm_move_${r.id}")) {
                Text("🏰 Move here", color = if (r.status.canJoin) CrownGold else WeatheredAsh)
            }
        }
    }
}

/** The pre-flight checklist: green ticks, red crosses, an amber resource warning with a confirm box. */
@Composable
private fun MigrationChecklistDialog(
    r: RealmInfo, repo: RealmMigrationRepository,
    onMove: (useItem: Boolean, acceptForfeit: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var p by remember(r.id) { mutableStateOf<MigrationPreview?>(null) }
    var error by remember(r.id) { mutableStateOf<String?>(null) }
    var useItem by remember(r.id) { mutableStateOf(false) }
    var accept by remember(r.id) { mutableStateOf(false) }
    LaunchedEffect(r.id) {
        repo.check(r.id).onSuccess { p = it; useItem = it.passages > 0 && it.gems < it.cost }
            .onFailure { error = it.localizedMessage ?: "Couldn't check that realm." }
    }
    Dialog(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(ForgedIron)
            .border(BorderStroke(1.dp, CrownGold.copy(alpha = 0.6f)), RoundedCornerShape(16.dp))
            .verticalScroll(rememberScrollState()).padding(16.dp).testTag("migration_checklist"),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Move to ${r.displayName}?", color = CrownGold, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            val pv = p
            when {
                error != null -> Text(error!!, color = MBad)
                pv == null -> Text("Checking…", color = WeatheredAsh)
                else -> {
                    pv.checks.forEach { c ->
                        val (icon, col) = when { !c.ok -> "✗" to MBad; c.warn -> "⚠" to MAmber; else -> "✓" to MOk }
                        Row(Modifier.fillMaxWidth().testTag("mig_check_${c.key}")) {
                            Text(icon, color = col, fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.width(22.dp))
                            Column(Modifier.weight(1f)) {
                                Text(c.title, color = if (c.ok) ParchmentIvory else col, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Text(c.detail, color = WeatheredAsh, fontSize = 12.sp)
                            }
                        }
                    }
                    if (pv.forfeitTotal > 0) {
                        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0x33F2A33A))
                            .border(BorderStroke(1.dp, MAmber), RoundedCornerShape(10.dp)).padding(10.dp)) {
                            Text("Excess unprotected open resources above your Storehouse protection will be forfeited:",
                                color = MAmber, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text(pv.forfeit.entries.joinToString("  ·  ") { (res, n) -> "${res.displayName} ${formatCompact(n)}" },
                                color = ParchmentIvory, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { accept = !accept }.testTag("mig_accept")) {
                                Checkbox(accept, { accept = it }, colors = CheckboxDefaults.colors(checkedColor = MAmber))
                                Text("I understand these resources will be lost", color = ParchmentIvory, fontSize = 12.sp)
                            }
                        }
                    }
                    // how to pay
                    Text("PAY WITH", color = CrownGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PayChip("💎 ${formatCompact(pv.cost)} Gems", "have ${formatCompact(pv.gems)}", !useItem, pv.canPay(false),
                            Modifier.weight(1f).testTag("mig_pay_gems")) { useItem = false }
                        PayChip("📜 Realm Passage", "have ${pv.passages}", useItem, pv.canPay(true),
                            Modifier.weight(1f).testTag("mig_pay_item")) { useItem = true }
                    }
                    Text("You arrive in the outer lands with an 8-hour shield. Bag items, Gems, heroes, gear and your hospital all travel with you.",
                        color = WeatheredAsh, fontSize = 11.sp)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = onDismiss, border = BorderStroke(1.dp, MLine), modifier = Modifier.weight(1f)) { Text("Cancel", color = WeatheredAsh) }
                val can = p?.canMove(useItem, accept) == true
                GildedButton("Move castle", onClick = { onMove(useItem, accept) }, enabled = can,
                    modifier = Modifier.weight(1f).testTag("migrate_confirm"))
            }
        }
    }
}

@Composable
private fun PayChip(title: String, sub: String, selected: Boolean, affordable: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.clip(RoundedCornerShape(10.dp)).background(if (selected) Color(0xFF3A3220) else Color.Transparent)
        .border(BorderStroke(1.dp, if (selected) CrownGold else MLine), RoundedCornerShape(10.dp))
        .clickable(onClick = onClick).padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, color = if (affordable) ParchmentIvory else WeatheredAsh, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Text(sub, color = if (affordable) MOk else MBad, fontSize = 11.sp)
    }
}

/** Admin panel section (part 156): migration price, castle minimum, cooldown, and each realm's status and caps. */
@Composable
fun AdminMigrationSection() {
    val repo = remember { RealmMigrationRepository() }
    val scope = rememberCoroutineScope()
    var s by remember { mutableStateOf<com.example.data.MigrationSettings?>(null) }
    var msg by remember { mutableStateOf<String?>(null) }
    fun reload() { scope.launch { repo.settings().onSuccess { s = it }.onFailure { msg = it.localizedMessage } } }
    LaunchedEffect(Unit) { reload() }
    fun done(r: Result<String>) { msg = r.getOrElse { it.localizedMessage ?: "Failed." }; reload() }

    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(MCard).border(BorderStroke(1.dp, MLine), RoundedCornerShape(10.dp))
        .padding(10.dp).testTag("admin_migration"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Realm migration", color = CrownGold, fontWeight = FontWeight.Bold)
        val st = s
        if (st == null) { Text(msg ?: "Loading…", color = WeatheredAsh, fontSize = 12.sp); return@Column }
        var cost by remember(st.cost) { mutableStateOf(st.cost.toString()) }
        var castle by remember(st.minCastle) { mutableStateOf(st.minCastle.toString()) }
        var cd by remember(st.cooldownHours) { mutableStateOf(st.cooldownHours.toString()) }
        ConfigRow("Gem cost", cost, { cost = it }) { cost.toLongOrNull()?.let { v -> scope.launch { done(repo.setConfig("migration_gem_cost", v)) } } }
        ConfigRow("Min castle", castle, { castle = it }) { castle.toLongOrNull()?.let { v -> scope.launch { done(repo.setConfig("migration_min_castle", v)) } } }
        ConfigRow("Cooldown (h)", cd, { cd = it }) { cd.toLongOrNull()?.let { v -> scope.launch { done(repo.setConfig("migration_cooldown_hours", v)) } } }
        Text("Give a free move: Give → Item → Realm Passage.", color = WeatheredAsh, fontSize = 11.sp)
        st.realms.forEach { r ->
            var status by remember(r.id, r.status) { mutableStateOf(r.status) }
            var pop by remember(r.id, r.maxPopulation) { mutableStateOf(r.maxPopulation?.toString().orEmpty()) }
            var cap by remember(r.id, r.powerCap) { mutableStateOf(r.powerCap?.toString().orEmpty()) }
            Column(Modifier.fillMaxWidth().border(BorderStroke(1.dp, MLine), RoundedCornerShape(8.dp)).padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("${r.name} · ${r.population} lords", color = ParchmentIvory, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    RealmStatus.entries.forEach { e ->
                        Text(e.label, color = if (status == e) Color.Black else statusColor(e), fontSize = 10.sp,
                            modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(if (status == e) statusColor(e) else Color.Transparent)
                                .border(BorderStroke(1.dp, statusColor(e)), RoundedCornerShape(6.dp)).clickable { status = e }
                                .padding(horizontal = 5.dp, vertical = 2.dp))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.OutlinedTextField(pop, { pop = it.filter(Char::isDigit) }, Modifier.weight(1f),
                        label = { Text("Max lords", fontSize = 10.sp) }, singleLine = true)
                    androidx.compose.material3.OutlinedTextField(cap, { cap = it.filter(Char::isDigit) }, Modifier.weight(1f),
                        label = { Text("Power cap", fontSize = 10.sp) }, singleLine = true)
                }
                OutlinedButton(onClick = { scope.launch { done(repo.setRealm(r.id, status, pop.toIntOrNull(), cap.toLongOrNull())) } },
                    border = BorderStroke(1.dp, CrownGold), modifier = Modifier.testTag("admin_realm_save_${r.id}")) { Text("Save ${r.name}", color = CrownGold) }
            }
        }
        if (st.recent.isNotEmpty()) {
            Text("Recent moves", color = CrownGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            st.recent.forEach { Text(it, color = WeatheredAsh, fontSize = 11.sp) }
        }
        msg?.let { Text(it, color = ParchmentIvory, fontSize = 12.sp) }
    }
}

@Composable
private fun ConfigRow(label: String, value: String, onChange: (String) -> Unit, onSave: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        androidx.compose.material3.OutlinedTextField(value, { onChange(it.filter(Char::isDigit)) }, Modifier.weight(1f),
            label = { Text(label, fontSize = 10.sp) }, singleLine = true)
        OutlinedButton(onClick = onSave, border = BorderStroke(1.dp, CrownGold)) { Text("Set", color = CrownGold) }
    }
}
