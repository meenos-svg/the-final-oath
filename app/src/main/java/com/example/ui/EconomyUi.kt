package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.BonusStats
import com.example.data.Economy
import com.example.data.EconomyFormat
import com.example.data.ResourceProduction
import com.example.data.ResourceType
import com.example.data.StatRow
import com.example.data.StatSource
import com.example.data.formatCompact
import com.example.data.formatCountdown
import com.example.ui.theme.CrownGold
import com.example.ui.theme.ForgedIron
import com.example.ui.theme.ParchmentIvory
import com.example.ui.theme.WeatheredAsh

private val Emerald = Color(0xFF5FD08A)
private val Amber = Color(0xFFF2A33A)
private val Crimson = Color(0xFFE0402A)

private fun resName(r: ResourceType) = when (r) { ResourceType.FOOD -> "Food"; ResourceType.TIMBER -> "Wood"; ResourceType.STONE -> "Stone"; ResourceType.GOLD -> "Gold" }
private fun resIcon(r: ResourceType) = when (r) { ResourceType.FOOD -> "🌾"; ResourceType.TIMBER -> "🪵"; ResourceType.STONE -> "🪨"; ResourceType.GOLD -> "🪙" }
private fun plotName(r: ResourceType) = when (r) { ResourceType.FOOD -> "Farm"; ResourceType.TIMBER -> "Sawmill"; ResourceType.STONE -> "Quarry"; ResourceType.GOLD -> "Gold Mine" }

/**
 * Estate production overview (part 155): per resource, stock split into protected and lootable, the net hourly rate,
 * and the exact sum the game uses (base + bonus − upkeep). Opened from the HUD's resource icons.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResourceOverviewSheet(
    economy: Economy?,
    initial: ResourceType,
    nowMs: Long,
    boostsOwned: Long,
    onRefresh: () -> Unit,
    onSeeSources: () -> Unit,
    onUseBoost: () -> Unit,
    onDismiss: () -> Unit,
    /** Part 231: the bag's crates ("res:size" -> count) and opening them, so a tap on a HUD resource lists them. */
    crates: Map<String, Long> = emptyMap(),
    onOpenCrate: (String, Long, Int?) -> Unit = { _, _, _ -> }
) {
    LaunchedEffect(Unit) { onRefresh() }
    var tab by remember { mutableStateOf(initial) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = ForgedIron) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp).testTag("resource_overview"),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Estate production", color = CrownGold, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            if (economy == null) { CrateList(tab, crates, onOpenCrate); Text("Counting the harvest…", color = WeatheredAsh); Spacer(Modifier.height(40.dp)); return@Column }
            // ---- all-resources summary
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                economy.resources.forEach { r ->
                    val on = r.res == tab
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(if (on) Color(0xFF3A3220) else Color(0xFF221E1A))
                        .border(BorderStroke(1.dp, if (on) CrownGold else Color(0xFF3A3632)), RoundedCornerShape(10.dp))
                        .clickable { tab = r.res }.padding(vertical = 6.dp).testTag("res_tab_${r.res.name.lowercase()}"),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(resIcon(r.res), fontSize = 18.sp)
                        Text(resName(r.res), color = if (on) CrownGold else ParchmentIvory, fontSize = 12.sp)
                        Text((if (r.net >= 0) "+" else "") + formatCompact(r.net) + "/h", color = if (r.net >= 0) Emerald else Amber, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            CrateList(tab, crates, onOpenCrate)   // part 231: your crates of this resource, first
            economy.of(tab)?.let { r -> ResourceDetail(r, economy, nowMs, boostsOwned, onSeeSources, onUseBoost) }
            Spacer(Modifier.height(16.dp))
        }
    }
}

private fun bagKey(r: ResourceType) = when (r) { ResourceType.FOOD -> "food"; ResourceType.TIMBER -> "timber"; ResourceType.STONE -> "stone"; ResourceType.GOLD -> "gold" }
private fun crateArt(r: ResourceType) = when (r) {
    ResourceType.FOOD -> com.example.R.drawable.item_crate_food; ResourceType.TIMBER -> com.example.R.drawable.item_crate_wood
    ResourceType.STONE -> com.example.R.drawable.item_crate_stone; ResourceType.GOLD -> com.example.R.drawable.item_crate_gold
}
/** Grey, green, blue, purple, orange, red: one rarity colour per crate size, smallest first. */
private val CrateTiers = listOf(Color(0xFF6B6B6B), Color(0xFF2F8F3A), Color(0xFF2F68B8), Color(0xFF7A3DB8), Color(0xFFC9761E), Color(0xFFB8322A))

/**
 * Part 231: the crates of one resource in your bag, biggest first, each with Use 1 / Use all (open_crates). Crated
 * resources are safe from plunder and upkeep until opened. Nothing shown when you hold none.
 */
@Composable
private fun CrateList(res: ResourceType, crates: Map<String, Long>, onOpen: (String, Long, Int?) -> Unit) {
    val key = bagKey(res)
    val held = com.example.data.Bag.sizes(key).mapIndexedNotNull { i, size -> (crates["$key:$size"] ?: 0L).takeIf { it > 0 }?.let { Triple(i, size, it) } }
    if (held.isEmpty()) {
        Text("📦 No ${resName(res)} crates in your bag. Crates come from quests, chests, monsters and events.", color = WeatheredAsh,
            fontSize = 12.sp, modifier = Modifier.testTag("res_crates_none"))
        return
    }
    val total = held.sumOf { (_, size, n) -> size * n }
    Text("📦 Your ${resName(res)} crates: ${EconomyFormat.full(total)} ${resName(res)} inside", color = CrownGold, fontSize = 15.sp,
        fontWeight = FontWeight.Bold, modifier = Modifier.testTag("res_crates"))
    held.forEach { (tier, size, n) ->
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0xFF1C1915))
            .border(BorderStroke(1.dp, Color(0xFF3A3632)), RoundedCornerShape(10.dp)).padding(8.dp).testTag("res_crate_${key}_$size"),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(54.dp).clip(RoundedCornerShape(8.dp))
                .background(Brush.radialGradient(listOf(CrateTiers[tier.coerceIn(0, CrateTiers.lastIndex)], Color(0xFF15120F))))) {
                androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(crateArt(res)), null, modifier = Modifier.fillMaxSize().padding(4.dp))
                Text(formatCompact(n), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.BottomCenter).background(Color(0xCC000000), RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                        .padding(horizontal = 5.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("${"%,d".format(size)} ${resName(res)}", color = CrownGold, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text("Owned ${"%,d".format(n)} · ${formatCompact(size * n)} in all", color = WeatheredAsh, fontSize = 11.sp)
            }
            CrateButton("Use 1", "res_crate_use1_${key}_$size") { onOpen(key, size, 1) }
            if (n > 1) { Spacer(Modifier.width(6.dp)); CrateButton("Use all", "res_crate_all_${key}_$size") { onOpen(key, size, null) } }
        }
    }
}

@Composable
private fun CrateButton(label: String, tag: String, onClick: () -> Unit) {
    Text(label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(Brush.verticalGradient(listOf(Color(0xFF4A6FB0), Color(0xFF2C4777))))
            .border(BorderStroke(1.dp, Color(0xFF8FB0E8)), RoundedCornerShape(8.dp)).clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp).testTag(tag))
}

@Composable
private fun ResourceDetail(r: ResourceProduction, e: Economy, nowMs: Long, boostsOwned: Long, onSeeSources: () -> Unit, onUseBoost: () -> Unit) {
    // ---- stock: protected vs lootable
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0xFF1C1915)).padding(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${resIcon(r.res)} ${EconomyFormat.full(r.stock)}", color = ParchmentIvory, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text((if (r.net >= 0) "+" else "") + EconomyFormat.full(r.net) + " / hr", color = if (r.net >= 0) Emerald else Amber,
                fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.testTag("res_net"))
        }
        val total = r.stock.coerceAtLeast(1)
        Row(Modifier.fillMaxWidth().padding(top = 6.dp).height(10.dp).clip(RoundedCornerShape(5.dp)).background(Color(0xFF3A3632))) {
            if (r.protectedAmount > 0) Box(Modifier.weight(r.protectedAmount.toFloat() / total).fillMaxHeight().background(Emerald))
            if (r.lootable > 0) Box(Modifier.weight(r.lootable.toFloat() / total).fillMaxHeight().background(Amber))
        }
        Text("🛡 Protected ${EconomyFormat.full(r.protectedAmount)} (Storehouse holds ${formatCompact(r.safeCap)})", color = Emerald, fontSize = 12.sp)
        Text("⚠ Lootable ${EconomyFormat.full(r.lootable)}" + if (r.raidTakes > 0) " — a raid can carry off up to ${EconomyFormat.full(r.raidTakes)} (${e.raidPct}%)" else "",
            color = if (r.lootable > 0) Amber else WeatheredAsh, fontSize = 12.sp, modifier = Modifier.testTag("res_lootable"))
    }
    // ---- the sum the game uses
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0xFF1C1915)).padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (!r.works) Text("${plotName(r.res)}s work from Castle level ${r.unlockKeep}.", color = Amber, fontSize = 13.sp)
        var plots by remember { mutableStateOf(false) }
        MathLine("Base building output", EconomyFormat.full(r.base) + " / hr", onClick = { plots = !plots })
        if (plots) Text("   ${r.plotsText(plotName(r.res))}: " + r.plots.joinToString(", ") { "Lv $it" }, color = WeatheredAsh, fontSize = 12.sp)
        MathLine("Production bonus (${EconomyFormat.pct(r.bonusPct)})", "+" + EconomyFormat.full(r.bonus) + " / hr")
        Text("🔍 See bonus sources", color = CrownGold, fontSize = 13.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onSeeSources).padding(vertical = 2.dp).testTag("res_sources"))
        r.parts.filterValues { it != 0.0 }.forEach { (src, v) -> Text("   ${src.label}: ${EconomyFormat.pct(v)}", color = WeatheredAsh, fontSize = 12.sp) }
        MathLine("Gross production", EconomyFormat.full(r.gross) + " / hr")
        if (r.res == ResourceType.FOOD) {
            MathLine("Troop upkeep (${EconomyFormat.pct(-e.upkeepCutPct)} applied)", "−" + EconomyFormat.full(r.upkeep) + " / hr", color = Amber)
            Text("   Before reductions: ${EconomyFormat.full(e.upkeepRaw)} / hr", color = WeatheredAsh, fontSize = 12.sp)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0x55D9B45A)))
        MathLine("Net hourly gain", (if (r.net >= 0) "+" else "") + EconomyFormat.full(r.net) + " / hr", bold = true, color = if (r.net >= 0) Emerald else Amber)
        if (r.res == ResourceType.FOOD && r.net < 0) Text("Upkeep is more than your farms make: loose Food drains, but troops never eat the Food your Storehouse protects, and never starve or desert.",
            color = Amber, fontSize = 12.sp)
        Text("Your estate stores up to ${e.storeHours} hours of output while you're away.", color = WeatheredAsh, fontSize = 12.sp)
        if (e.inTurf) Text("Inside your alliance's territory: +15% city output.", color = Emerald, fontSize = 12.sp)
    }
    // ---- production boost
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0xFF241F14))
        .border(BorderStroke(1.dp, CrownGold.copy(alpha = 0.5f)), RoundedCornerShape(10.dp)).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
        if (e.boostUntilMs > nowMs) {
            Text("📈 +${e.boostPct}% production boost: ${formatCountdown(e.boostUntilMs - nowMs)} left", color = Emerald, fontSize = 13.sp,
                fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f).testTag("res_boost_live"))
        } else {
            Text("📈 No production boost running (+${e.boostPct}% to every resource).", color = WeatheredAsh, fontSize = 13.sp, modifier = Modifier.weight(1f))
        }
        Text(if (boostsOwned > 0) "⚡ Use (${boostsOwned})" else "⚡ Get boost", color = Color(0xFF15120F), fontSize = 13.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(CrownGold).clickable(onClick = onUseBoost)
                .padding(horizontal = 10.dp, vertical = 6.dp).testTag("res_use_boost"))
    }
}

@Composable
private fun MathLine(label: String, value: String, bold: Boolean = false, color: Color = ParchmentIvory, onClick: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier), verticalAlignment = Alignment.CenterVertically) {
        Text(label + if (onClick != null) " ▾" else "", color = if (bold) color else ParchmentIvory, fontSize = 14.sp,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.weight(1f))
        Text(value, color = color, fontSize = 14.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold)
    }
}

/**
 * Castle & Lord bonus stats (part 155): Economy, Development and Military, each stat's total and, on tap, where it
 * comes from (sources at 0 are shown greyed with a shortcut to raise them).
 */
@Composable
fun CastleBonusStatsScreen(stats: BonusStats?, openGroup: String?, onLoad: () -> Unit, onUpgrade: (StatSource) -> Unit, onDismiss: () -> Unit) {
    LaunchedEffect(Unit) { onLoad() }
    val open = remember { mutableStateMapOf<String, Boolean>() }
    var group by remember { mutableStateOf(openGroup ?: "ECONOMY") }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(Modifier.fillMaxSize().background(Color(0xFF14110F)).statusBarsPadding().navigationBarsPadding().testTag("bonus_stats")) {
            ReportTitleBar("Stats & Bonuses", onBack = onDismiss)
            if (stats == null) { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Reading your bonuses…", color = WeatheredAsh) }; return@Column }
            Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                stats.groups.forEach { g ->
                    val on = g.key == group
                    Text(g.title, color = if (on) Color(0xFF15120F) else ParchmentIvory, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(if (on) CrownGold else Color(0xFF2A2620))
                            .clickable { group = g.key }.padding(vertical = 8.dp, horizontal = 4.dp).testTag("stats_tab_${g.key.lowercase()}"),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                stats.groups.firstOrNull { it.key == group }?.stats?.forEach { s -> StatLine(s, open[s.key] == true, onToggle = { open[s.key] = open[s.key] != true }, onUpgrade) }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun StatLine(s: StatRow, expanded: Boolean, onToggle: () -> Unit, onUpgrade: (StatSource) -> Unit) {
    val hasParts = s.parts.isNotEmpty()
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Color(0xFF1E1A16))
        .then(if (hasParts) Modifier.clickable(onClick = onToggle) else Modifier).padding(horizontal = 10.dp, vertical = 8.dp).testTag("stat_${s.key}")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(s.label + if (hasParts) (if (expanded) " ▾" else " ▸") else "", color = ParchmentIvory, fontSize = 14.sp, modifier = Modifier.weight(1f))
            Text(if (s.unit == "%") EconomyFormat.pct(s.total) else EconomyFormat.full(Math.round(s.total)),
                color = if (s.total < 0) Crimson else CrownGold, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
        if (expanded) {
            // every source: its share, or 0 greyed out with a shortcut to raise it
            val shown = StatSource.entries.filter { it != StatSource.OTHER || (s.parts[it] ?: 0.0) != 0.0 }
                .filter { src -> s.parts.containsKey(src) }
            shown.forEach { src ->
                val v = s.parts[src] ?: 0.0
                Row(Modifier.fillMaxWidth().padding(start = 12.dp, top = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(src.label, color = if (v == 0.0) Color(0xFF6A645C) else WeatheredAsh, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    if (v == 0.0 && src.upgrade != null) Text("${src.upgrade} →", color = CrownGold, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { onUpgrade(src) }.padding(horizontal = 6.dp, vertical = 2.dp))
                    else Text(if (s.unit == "%") EconomyFormat.pct(v) else EconomyFormat.full(Math.round(v), sign = true),
                        color = if (v < 0) Crimson else if (v == 0.0) Color(0xFF6A645C) else ParchmentIvory, fontSize = 12.sp)
                }
            }
        }
    }
}

/** "+3,500 base → +5,740/h with your +64% bonus" for a resource plot's next level (part 155). */
fun plotUpgradeGain(baseGain: Long, bonusPct: Double): Long = Math.round(baseGain * (1 + bonusPct / 100.0))
