package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Forest
import androidx.compose.material.icons.filled.Grass
import androidx.compose.material.icons.filled.Landscape
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.Fortifications
import com.example.data.PlayerEmpire
import com.example.data.TrapType
import com.example.data.TrapWorkshop
import com.example.data.formatCompact
import com.example.data.formatCountdown
import com.example.ui.theme.CrownGold
import com.example.ui.theme.EmberCrimson
import com.example.ui.theme.FoodAmber
import com.example.ui.theme.GoldCoin
import com.example.ui.theme.ParchmentIvory
import com.example.ui.theme.StoneSilver
import com.example.ui.theme.TimberMoss
import com.example.ui.theme.WeatheredAsh
import kotlin.math.roundToLong

/**
 * Part 252: the Trap Workshop, built like the Training Hall. One trap on the stone dais, its stat banner on the right,
 * the four trap tiers along the bottom (the two traps of a tier are tabs on top), then the cost, a batch slider and
 * Build / Build + Speed Up. Crates in the bag are offered when loose resources fall short.
 */
@Composable
fun TrapWorkshopScreen(
    empire: PlayerEmpire,
    nowEpochMs: Long,
    onBuild: (TrapType, Long) -> Unit,
    onQuickBuild: (TrapType, Long) -> Unit,
    onFinish: () -> Unit,
    onRepair: () -> Unit,
    onDismiss: () -> Unit,
    start: TrapType? = null
) {
    val W = TrapWorkshop
    var picked by remember { mutableStateOf(start ?: W.bestUnlocked(empire)) }
    var viewTier by remember { mutableIntStateOf(picked.tier) }
    val tierTraps = W.ofTier(viewTier)
    val trap = if (picked.tier == viewTier) picked else tierTraps.first()

    val unlocked = W.unlocked(empire, trap)
    val room = W.room(empire)
    val cap = room.coerceAtLeast(1L)
    val unit = Fortifications.trapUnitCost(empire, trap, 1L)
    val affordable = maxAffordable(empire, unit).coerceAtMost(room)
    var qtyF by remember(trap) { mutableFloatStateOf(affordable.coerceAtLeast(1L).toFloat().coerceAtMost(cap.toFloat())) }
    val qty = qtyF.roundToLong().coerceIn(1L, cap)
    val cost = Fortifications.trapUnitCost(empire, trap, qty)
    val secs = Fortifications.trapSeconds(empire, trap, qty)
    val busy = W.busy(empire, nowEpochMs)
    val ready = W.readyToCollect(empire, nowEpochMs)
    val unpack = com.example.data.Bag.canUnpackFor(empire, cost)
    val canBuild = unlocked && !busy && room > 0 && (cost.canAfford(empire) || unpack)
    val owned = Fortifications.traps(empire, trap)

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().background(Color(0xFF14110F)).testTag("trap_workshop")) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                // ---- top: back + resources
                Row(Modifier.fillMaxWidth().background(Color(0xFF0E0C0A)).padding(end = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("traps_close")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = HallGold)
                    }
                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                        HallRes(Icons.Filled.Grass, FoodAmber, empire.food)
                        HallRes(Icons.Filled.Forest, TimberMoss, empire.timber)
                        HallRes(Icons.Filled.Landscape, StoneSilver, empire.stone)
                        HallRes(Icons.Filled.MonetizationOn, GoldCoin, empire.gold)
                    }
                }

                // ---- the two traps of this tier as tabs
                Row(Modifier.fillMaxWidth().background(Color(0xFF0E0C0A)).padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    tierTraps.forEach { t ->
                        val on = t == trap
                        Text("${t.icon} ${t.title}", color = if (on) Color(0xFF2A1F0A) else HallGold, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                            modifier = Modifier.clip(RoundedCornerShape(14.dp))
                                .background(if (on) Brush.verticalGradient(listOf(Color(0xFFFFE08A), Color(0xFFC9A04A))) else Brush.verticalGradient(listOf(Color(0xFF2A2420), Color(0xFF1A1612))))
                                .border(BorderStroke(1.dp, CrownGold.copy(alpha = 0.6f)), RoundedCornerShape(14.dp))
                                .clickable { picked = t }.padding(horizontal = 12.dp, vertical = 6.dp).testTag("traps_tab_${t.name}"))
                    }
                }

                // ---- the yard: trap on the dais, owned + wall room on the left, banner on the right
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                    Image(painterResource(R.drawable.img_auth_throne_1795493494572), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xCC14110F), Color(0x6614110F), Color(0xF214110F)))))
                    StoneDais(Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(0.30f))
                    val art = trapArt(trap)
                    val grey = if (unlocked) null else ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
                    if (art != 0) {
                        Image(painterResource(art), trap.title, contentScale = ContentScale.Fit, alignment = Alignment.BottomCenter, colorFilter = grey,
                            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = maxHeight * 0.10f).fillMaxWidth(0.62f).fillMaxHeight(0.62f))
                    } else {
                        Text(trap.icon, fontSize = 120.sp, modifier = Modifier.align(Alignment.Center).offset(y = 20.dp))
                    }

                    Column(Modifier.align(Alignment.TopStart).padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(Modifier.background(Brush.horizontalGradient(listOf(Color(0xE60E0C0A), Color(0x000E0C0A))))
                            .padding(start = 14.dp, end = 30.dp, top = 6.dp, bottom = 6.dp)) {
                            Text("🪤 Owned:", color = CrownGold, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Text("%,d".format(owned), color = ParchmentIvory, fontSize = 17.sp)
                            Text("Wall: ${formatCompact(Fortifications.trapsTotal(empire))} / ${formatCompact(Fortifications.trapCapacity(empire))}",
                                color = Color(0xFFBFB5A0), fontSize = 12.sp)
                            val broken = Fortifications.brokenTotal(empire)
                            if (broken > 0) Text("${formatCompact(broken)} broken", color = Color(0xFFFF8A80), fontSize = 12.sp)
                        }
                        Text("▲ Extra vs ${trap.counters}", color = Color(0xFFA5D6A7), fontSize = 12.sp,
                            modifier = Modifier.padding(start = 12.dp).width(140.dp).background(Color(0xB30E0C0A), RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 3.dp))
                        Text("◆ Fires in rounds 1-5 of a castle defence", color = Color(0xFFE8D8A8), fontSize = 12.sp,
                            modifier = Modifier.padding(start = 12.dp).width(140.dp).background(Color(0xB30E0C0A), RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 3.dp))
                    }

                    TrapBanner(trap, Modifier.align(Alignment.TopEnd).padding(end = 8.dp).width(150.dp).fillMaxHeight(0.62f))

                    if (!unlocked) {
                        Text("🔒 Needs Castle Wall Lv ${trap.unlockWall} and Workshop Lv ${trap.unlockWorkshop}", color = HallGold, fontSize = 14.sp,
                            fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                            modifier = Modifier.align(Alignment.Center).padding(horizontal = 30.dp).background(Color(0xCC000000), RoundedCornerShape(10.dp))
                                .padding(horizontal = 14.dp, vertical = 8.dp))
                    }
                }

                // ---- tiers along the bottom
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    HallArrow("◀", "traps_prev", enabled = viewTier > 1) { viewTier = (viewTier - 1).coerceAtLeast(1) }
                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.Bottom) {
                        for (n in 1..W.MAX_TIER) TrapMedal(W.ofTier(n).first(), n, reached = W.ofTier(n).any { W.unlocked(empire, it) },
                            selected = n == viewTier) { viewTier = n }
                    }
                    HallArrow("▶", "traps_next", enabled = viewTier < W.MAX_TIER) { viewTier = (viewTier + 1).coerceAtMost(W.MAX_TIER) }
                }
                Text("${trap.title} • Tier ${roman(trap.tier)}", color = CrownGold, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 16.sp,
                    modifier = Modifier.align(Alignment.CenterHorizontally))

                // ---- cost grid
                Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CostCell(Icons.Filled.Grass, FoodAmber, cost.food, empire.food, Modifier.weight(1f))
                        CostCell(Icons.Filled.Forest, TimberMoss, cost.timber, empire.timber, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CostCell(Icons.Filled.Landscape, StoneSilver, cost.stone, empire.stone, Modifier.weight(1f))
                        CostCell(Icons.Filled.MonetizationOn, GoldCoin, cost.gold, empire.gold, Modifier.weight(1f))
                    }
                }

                if (busy || ready) {
                    // ---- the Workshop is building (or repairing): timer + speed up, or collect
                    val t = TrapType.fromRaw(empire.trapKey)
                    val left = (empire.trapEndsAtMs - nowEpochMs).coerceAtLeast(0L)
                    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("${if (t == null) "Repairing" else "Building"} ${formatCompact(empire.trapQty)} ${t?.title ?: "traps"}", color = ParchmentIvory, fontSize = 14.sp)
                            Text(if (ready) "Done" else formatCountdown(left), color = HallGold, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        }
                        if (ready) HallButton("Collect ✓", gold = true, modifier = Modifier.weight(1f).testTag("traps_collect")) { onFinish() }
                        else HallButton(if (com.example.data.Speedups.any(empire)) "Speed Up ⏱" else "No speed-ups", gold = true,
                            enabled = com.example.data.Speedups.any(empire), modifier = Modifier.weight(1f).testTag("traps_speedup")) { onFinish() }
                    }
                } else {
                    // ---- batch slider
                    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        RoundKnob("⊘", "Fewest") { qtyF = 1f }
                        RoundKnob("−", "Less") { qtyF = (qty - stepFor(cap)).coerceAtLeast(1L).toFloat() }
                        Slider(
                            value = qtyF.coerceIn(1f, cap.toFloat()), onValueChange = { qtyF = it }, valueRange = 1f..maxOf(cap.toFloat(), 1.0001f),
                            enabled = room > 1,
                            colors = SliderDefaults.colors(thumbColor = HallGold, activeTrackColor = Color(0xFF3B82F6), inactiveTrackColor = Color(0xFF2A2420)),
                            modifier = Modifier.weight(1f).testTag("traps_slider")
                        )
                        RoundKnob("+", "More") { qtyF = (qty + stepFor(cap)).coerceAtMost(cap).toFloat() }
                        Text("%,d".format(qty), color = ParchmentIvory, fontSize = 15.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                            modifier = Modifier.width(58.dp).background(Color(0xFF0E0C0A), RoundedCornerShape(6.dp)).padding(vertical = 6.dp))
                        RoundKnob("⇈", "Most I can afford") { qtyF = affordable.coerceAtLeast(1L).toFloat() }
                    }
                    val why = when {
                        !unlocked -> "Needs Castle Wall Lv ${trap.unlockWall} and Workshop Lv ${trap.unlockWorkshop}."
                        room <= 0 -> "Your wall is full (${formatCompact(Fortifications.trapCapacity(empire))} traps, broken ones count). Upgrade the Castle Wall for more room."
                        unpack -> "🎒 Short " + com.example.data.Bag.missing(empire, cost).entries.joinToString(", ") { (r, n) -> "${formatCompact(n)} ${com.example.data.Bag.label(r)}" } +
                            ": you'll be asked to open crates from your bag."
                        !cost.canAfford(empire) -> "Not enough resources for ${"%,d".format(qty)}."
                        else -> null
                    }
                    if (why != null) Text(why, color = if (unpack && unlocked) ParchmentIvory else EmberCrimson, fontSize = 12.sp, textAlign = TextAlign.Center,
                        modifier = Modifier.align(Alignment.CenterHorizontally).padding(horizontal = 14.dp))
                    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        HallButton("Build + Speed Up ⏱", gold = true, enabled = canBuild, modifier = Modifier.weight(1f).testTag("traps_quick_build")) { onQuickBuild(trap, qty) }
                        HallButton("Build  ⏱ ${formatCountdown(secs * 1000L)}", gold = false, enabled = canBuild, modifier = Modifier.weight(1f).testTag("traps_build")) { onBuild(trap, qty) }
                    }
                    val broken = Fortifications.brokenTotal(empire)
                    if (broken > 0) {
                        val (rc, rs) = Fortifications.repairQuote(empire)
                        Text("🔧 Repair ${formatCompact(broken)} broken traps • ${formatCompact(rc.food)} F ${formatCompact(rc.timber)} W ${formatCompact(rc.stone)} S ${formatCompact(rc.gold)} G • ${formatCountdown(rs * 1000L)}",
                            color = if (rc.canAfford(empire)) HallGold else WeatheredAsh, fontSize = 13.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                            modifier = Modifier.align(Alignment.CenterHorizontally).clip(RoundedCornerShape(8.dp))
                                .clickable(enabled = rc.canAfford(empire)) { onRepair() }.padding(horizontal = 12.dp, vertical = 6.dp).testTag("traps_repair"))
                    }
                }
            }
        }
    }
}

private fun roman(n: Int) = when (n) { 1 -> "I"; 2 -> "II"; 3 -> "III"; 4 -> "IV"; else -> "$n" }

/** The hanging banner on the right: icon, name, tier stars and stat bars (scaled to the strongest trap). */
@Composable
private fun TrapBanner(t: TrapType, modifier: Modifier) {
    val all = TrapType.entries
    Box(modifier) {
        androidx.compose.foundation.Canvas(Modifier.matchParentSize()) {
            val w = size.width; val h = size.height
            val cloth = Path().apply { moveTo(0f, 0f); lineTo(w, 0f); lineTo(w, h * 0.9f); lineTo(w / 2f, h); lineTo(0f, h * 0.9f); close() }
            drawPath(cloth, Brush.verticalGradient(listOf(BannerSlate.copy(alpha = 0.95f), BannerSlate.copy(alpha = 0.80f))))
            val trim = Path().apply { moveTo(6f, 0f); lineTo(6f, h * 0.89f - 4f); lineTo(w / 2f, h - 10f); lineTo(w - 6f, h * 0.89f - 4f); lineTo(w - 6f, 0f) }
            drawPath(trim, CrownGold.copy(alpha = 0.45f), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2f))
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(t.icon, fontSize = 34.sp)
            Text("★".repeat(t.tier), color = Color(0xFFFFD54F), fontSize = 14.sp, fontWeight = FontWeight.Bold)
            StatBar("⚔", "${t.atk}", t.atk.toFloat() / all.maxOf { it.atk }, Color(0xFFE05252))
            StatBar("❤", "${t.hp}", t.hp.toFloat() / all.maxOf { it.hp }, Color(0xFFEC407A))
            StatBar("⚡", "${t.power}", t.power.toFloat() / all.maxOf { it.power }, Color(0xFFFFB74D))
            Text("power ${t.power} • ${t.secs}s each", color = WeatheredAsh, fontSize = 9.sp, textAlign = TextAlign.Center)
        }
    }
}

/** One tier on the strip: bright once unlocked, grey with a padlock until then. */
@Composable
private fun TrapMedal(t: TrapType, n: Int, reached: Boolean, selected: Boolean, onClick: () -> Unit) {
    val size = if (selected) 70.dp else 52.dp
    val art = trapArt(t)
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable(onClick = onClick).testTag("traps_tier_$n")) {
        Box(contentAlignment = Alignment.Center) {
            Box(
                Modifier.size(size).clip(CircleShape)
                    .background(Brush.radialGradient(listOf(if (reached) Color(0xFF3A4A58) else Color(0xFF2A2622), Color(0xFF0E0C0A))))
                    .border(BorderStroke(if (selected) 3.dp else 1.5.dp, if (selected) Color(0xFFFFC94D) else Color(0xFF5A5048)), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (art != 0) Image(painterResource(art), null, contentScale = ContentScale.Crop,
                    colorFilter = if (reached) null else ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }),
                    modifier = Modifier.matchParentSize().padding(4.dp))
                else Text(t.icon, fontSize = if (selected) 30.sp else 22.sp)
            }
            Text(roman(n), color = if (reached) HallGold else WeatheredAsh, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold,
                fontSize = if (selected) 18.sp else 14.sp, modifier = Modifier.align(Alignment.BottomCenter).offset(y = 6.dp))
            if (!reached) Text("🔒", fontSize = 12.sp, modifier = Modifier.align(Alignment.TopEnd))
        }
        Spacer(Modifier.height(8.dp))
        Text("Tier ${roman(n)}", color = if (selected) Color(0xFFFFC94D) else WeatheredAsh, fontSize = 11.sp)
    }
}
