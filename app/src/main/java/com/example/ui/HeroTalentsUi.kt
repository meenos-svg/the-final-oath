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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.HeroDef
import com.example.data.HeroTalentRepository
import com.example.data.HeroTalentState
import com.example.data.HeroTalents
import com.example.data.TalentNode
import com.example.ui.theme.CrownGold
import com.example.ui.theme.ForgedIron
import com.example.ui.theme.ParchmentIvory
import com.example.ui.theme.WeatheredAsh
import kotlinx.coroutines.launch

private val AbilityGlow = Color(0xFFB98AF0)

/** Part 199: a hero's talent tree. Three branches, each ending in a hidden ability; Insight Scrolls buy ranks. */
@Composable
fun HeroTalentScreen(d: HeroDef, onChanged: () -> Unit, onDismiss: () -> Unit) {
    val repo = remember { HeroTalentRepository() }
    val scope = rememberCoroutineScope()
    var st by remember { mutableStateOf<HeroTalentState?>(null) }
    var msg by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    var busy by remember { mutableStateOf(false) }
    var branch by remember { mutableIntStateOf(1) }
    var confirmReset by remember { mutableStateOf(false) }
    LaunchedEffect(d.key) { repo.load(d.key).onSuccess { st = it }.onFailure { msg = (it.message ?: "Couldn't open the talents.") to true } }
    fun act(ok: (HeroTalentState) -> String, call: suspend () -> Result<HeroTalentState>) {
        if (busy) return
        busy = true
        scope.launch {
            call().onSuccess { st = it; msg = ok(it) to false; onChanged() }.onFailure { msg = (it.message ?: "That didn't work.") to true }
            busy = false
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(color = ForgedIron, modifier = Modifier.fillMaxSize().testTag("hero_talents")) {
            Column(Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(d.name, color = CrownGold, fontSize = 22.sp, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold)
                        Text("Talents & hidden abilities", color = WeatheredAsh, fontSize = 12.sp)
                    }
                    Text("✕", color = ParchmentIvory, fontSize = 22.sp,
                        modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable(onClick = onDismiss).padding(8.dp).testTag("talents_close"))
                }
                val s = st
                if (s == null) {
                    msg?.let { Text(it.first, color = Color(0xFFE0786A), fontSize = 13.sp) }
                    Box(Modifier.fillMaxWidth().padding(30.dp), contentAlignment = Alignment.Center) { Text("Reading the tree…", color = WeatheredAsh) }
                    return@Column
                }
                // scrolls, ranks, reset
                Row(Modifier.fillMaxWidth().padding(top = 6.dp).clip(RoundedCornerShape(10.dp)).background(StorePanel)
                    .border(BorderStroke(1.dp, StoreEdge), RoundedCornerShape(10.dp)).padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("🔮 ${s.scrolls} Insight Scrolls", color = ParchmentIvory, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.testTag("talents_scrolls"))
                        Text("Ranks ${s.used} / ${s.cap}" + if (s.stars in 1..4) " • ${HeroTalents.cap(s.stars + 1)} at ${s.stars + 1}★" else "",
                            color = WeatheredAsh, fontSize = 12.sp, modifier = Modifier.testTag("talents_ranks"))
                    }
                    if (s.used > 0) StoreBuyButton(0, !busy, if (s.resetCost == 0) "Reset (free)" else "Reset 💎${s.resetCost}", "talents_reset") {
                        confirmReset = true
                    }
                }
                if (confirmReset) {
                    Column(Modifier.fillMaxWidth().padding(top = 6.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF3A2016)).padding(10.dp)) {
                        Text("Reset ${d.name}'s talents? Every Insight Scroll comes back." +
                            if (s.resetCost > 0) " Costs ${s.resetCost} Gems." else " Your first reset for this hero is free.",
                            color = ParchmentIvory, fontSize = 13.sp)
                        Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StoreBuyButton(0, true, "Reset", "talents_reset_yes", Modifier.weight(1f)) {
                                confirmReset = false
                                act({ r -> "Talents reset: ${r.refunded} 🔮 back." }) { repo.reset(d.key) }
                            }
                            StoreBuyButton(0, true, "Keep them", "talents_reset_no", Modifier.weight(1f)) { confirmReset = false }
                        }
                    }
                }
                msg?.let { (t, err) ->
                    Text(t, color = if (err) Color(0xFFE0786A) else Color(0xFF8FD18B), fontSize = 13.sp,
                        modifier = Modifier.padding(top = 6.dp).testTag("talents_msg"))
                }
                // branch tabs
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    s.branches.forEach { (b, name) ->
                        val on = b == branch
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).background(if (on) Color(0xFF5A4318) else StorePanel)
                            .border(BorderStroke(1.dp, if (on) CrownGold else StoreEdge), RoundedCornerShape(8.dp))
                            .clickable { branch = b }.padding(vertical = 6.dp, horizontal = 4.dp).testTag("talents_branch_$b"),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(name, color = if (on) CrownGold else ParchmentIvory, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                                maxLines = 1, softWrap = false, textAlign = TextAlign.Center)
                            Text("${s.inBranch(b)} ranks", color = WeatheredAsh, fontSize = 10.sp)
                        }
                    }
                }
                Column(Modifier.verticalScroll(rememberScrollState()).padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    val list = s.nodes.filter { it.branch == branch }.sortedBy { it.tier }
                    list.forEachIndexed { i, n ->
                        if (i > 0) Box(Modifier.width(3.dp).height(14.dp)
                            .background(if (s.inBranch(branch) >= n.needs) CrownGold else Color(0xFF4A4036)))
                        TalentCard(n, s) { act({ r -> "${n.name} → rank ${r.nodes.firstOrNull { it.key == n.key }?.rank ?: n.rank + 1}." }) { repo.learn(d.key, n.key) } }
                    }
                    if (s.effects.isNotEmpty()) {
                        StoreSection("From talents", "while ${d.name.substringBefore(' ')} leads")
                        Text(s.effects.entries.joinToString("\n") { (k, v) -> HeroTalents.effectLabel(k, v) }, color = ParchmentIvory, fontSize = 13.sp,
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp).testTag("talents_total"))
                    }
                    Text("Talents work while this hero leads or marches. Each branch's next talent opens at 3, 6 and 9 ranks in it. " +
                        "Get Insight Scrolls in the Hero Store and the Arena Store.", color = WeatheredAsh, fontSize = 11.sp,
                        modifier = Modifier.padding(top = 10.dp))
                    Spacer(Modifier.height(20.dp))
                }
            }
        }
    }
}

@Composable
private fun TalentCard(n: TalentNode, s: HeroTalentState, onLearn: () -> Unit) {
    val block = s.blocker(n)
    val open = s.inBranch(n.branch) >= n.needs
    val edge = when { n.ability && n.rank > 0 -> AbilityGlow; n.ability -> AbilityGlow.copy(alpha = 0.5f); n.maxed -> CrownGold; else -> StoreEdge }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
        .background(if (n.ability) Color(0xFF241A30) else StorePanel).border(BorderStroke(if (n.ability) 2.dp else 1.dp, edge), RoundedCornerShape(10.dp))
        .padding(10.dp).testTag("talent_${n.key}")) {
        if (n.ability) Text("✦ HIDDEN ABILITY", color = AbilityGlow, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(if (open || n.rank > 0) n.name else "🔒 ${n.name}", color = if (open) ParchmentIvory else WeatheredAsh,
                    fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(if (n.ability) n.effectText() else "${n.effectText()} a rank", color = if (n.ability) AbilityGlow else CrownGold, fontSize = 12.sp)
                Text(when {
                    n.ability -> if (n.rank > 0) "Unlocked" else "Unlocks at ${n.needs} ranks in ${n.branchName}"
                    else -> "Rank ${n.rank} / ${n.max}" + if (n.rank > 0) " • now ${n.effectText(n.rank)}" else ""
                }, color = WeatheredAsh, fontSize = 11.sp)
            }
            Spacer(Modifier.width(8.dp))
            StoreBuyButton(n.cost, block == null, if (n.maxed) (if (n.ability) "✦" else "Max") else "", "talent_learn_${n.key}", icon = "🔮", onClick = onLearn)
        }
        if (block != null && !n.maxed) Text(block, color = Color(0xFFE0A070), fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp))
    }
}
