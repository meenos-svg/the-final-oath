package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
import com.example.data.Exchange
import com.example.data.ExchangeState
import com.example.data.GameSignals
import com.example.data.PlayerEmpire
import com.example.data.ResourceType
import com.example.data.StorehouseExchangeRepository
import com.example.data.formatCompact
import com.example.data.formatCountdown
import com.example.ui.theme.ArcaneEmerald
import com.example.ui.theme.BasaltSlate
import com.example.ui.theme.CrownGold
import com.example.ui.theme.EmberCrimson
import com.example.ui.theme.ParchmentIvory
import com.example.ui.theme.WeatheredAsh
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private fun exResName(r: ResourceType) = if (r == ResourceType.TIMBER) "Wood" else r.displayName
private fun exResArt(r: ResourceType) = when (r) {
    ResourceType.FOOD -> R.drawable.ic_res_food; ResourceType.TIMBER -> R.drawable.ic_res_wood
    ResourceType.STONE -> R.drawable.ic_res_stone; ResourceType.GOLD -> R.drawable.ic_res_gold
}
private fun PlayerEmpire.exOpen(r: ResourceType) = when (r) {
    ResourceType.FOOD -> food; ResourceType.TIMBER -> timber; ResourceType.STONE -> stone; ResourceType.GOLD -> gold
}
private val ExAmber = Color(0xFFFFB74D)

/**
 * Part 227: the Storehouse Exchange (phase 1: Transmute). Opened from the Storehouse. Open resource in, open resource out,
 * with a live preview using the server's own fee math; sealed while an enemy march or rally is on its way.
 */
@Composable
fun StorehouseExchangeScreen(empire: PlayerEmpire, onDismiss: () -> Unit) {
    val repo = remember { StorehouseExchangeRepository() }
    val scope = rememberCoroutineScope()
    var st by remember { mutableStateOf<ExchangeState?>(null) }
    var err by remember { mutableStateOf<String?>(null) }
    var note by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var src by remember { mutableStateOf(ResourceType.FOOD) }
    var dst by remember { mutableStateOf(ResourceType.GOLD) }
    var amount by remember { mutableLongStateOf(0L) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }

    suspend fun reload() { repo.state().onSuccess { st = it; err = null }.onFailure { err = Exchange.cleanError(it.message) } }
    // live: the lockout and quota refresh every 10 s; the reset countdown ticks every second
    LaunchedEffect(Unit) { while (true) { reload(); repeat(10) { delay(1_000); now = System.currentTimeMillis() } } }
    LaunchedEffect(st?.resetsAtMs, now) { st?.let { if (it.resetsAtMs in 1..now) reload() } }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(Color(0xFF14110F)).statusBarsPadding()) {
            // title bar
            Row(Modifier.fillMaxWidth().background(BasaltSlate).padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("⚖ Storehouse Exchange", color = CrownGold, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 20.sp, modifier = Modifier.weight(1f))
                Text("✕", color = ParchmentIvory, fontSize = 22.sp, modifier = Modifier.clickable(onClick = onDismiss).padding(6.dp).testTag("exchange_close"))
            }
            val s = st
            if (s == null) {
                Text(err ?: "Opening the ledgers…", color = WeatheredAsh, modifier = Modifier.padding(20.dp))
                return@Column
            }
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ExOpenBar(empire, s)
                if (s.lockedIncoming) Text("🔒 Storehouse sealed: an enemy march is heading for your castle. Exchanges reopen once it lands or turns back.",
                    color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.fillMaxWidth().background(Color(0xFF8E1B26), RoundedCornerShape(8.dp)).padding(10.dp).testTag("exchange_locked"))

                // from / to
                Text("Give", color = CrownGold, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                ExResChips(selected = src, disabled = null) { r -> src = r; if (dst == r) dst = ResourceType.entries.first { it != r }; amount = 0L }
                Text("Receive", color = CrownGold, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                ExResChips(selected = dst, disabled = src) { r -> dst = r }
                Text(Exchange.ratio(src, dst) + " before fees", color = WeatheredAsh, fontSize = 12.sp)

                ExQuotaMeter(s, now)

                // amount
                val have = empire.exOpen(src)
                val cap = minOf(have, Exchange.maxByCap(s, src)).coerceAtLeast(0L)
                if (amount > cap) amount = cap
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Amount: ", color = WeatheredAsh, fontSize = 14.sp)
                    Text("%,d".format(amount), color = ParchmentIvory, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text("  / ${formatCompact(cap)} max", color = WeatheredAsh, fontSize = 12.sp)
                }
                Slider(value = if (cap > 0) amount.toFloat() / cap else 0f, onValueChange = { amount = (it * cap).toLong() }, enabled = cap > 0,
                    colors = SliderDefaults.colors(thumbColor = CrownGold, activeTrackColor = CrownGold), modifier = Modifier.testTag("exchange_slider"))
                val exposed = (have - (s.safe[src] ?: 0L)).coerceAtLeast(0L)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ExPill("25%", Modifier.weight(1f)) { amount = cap / 4 }
                    ExPill("50%", Modifier.weight(1f)) { amount = cap / 2 }
                    ExPill("Clean max", Modifier.weight(1f)) { amount = minOf(cap, Exchange.maxClean(s, src)) }
                    ExPill("Exposed only", Modifier.weight(1.3f)) { amount = minOf(cap, exposed) }
                }

                // preview
                val p = Exchange.preview(s, src, dst, amount)
                Column(Modifier.fillMaxWidth().background(Color(0xFF221A10), RoundedCornerShape(8.dp))
                    .border(BorderStroke(1.dp, CrownGold.copy(alpha = 0.6f)), RoundedCornerShape(8.dp)).padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    if (p == null) Text("Over today's limit.", color = EmberCrimson, fontWeight = FontWeight.Bold)
                    else {
                        val gross = if (amount > 0) (p.value / Exchange.weight(dst)).toLong() else 0L
                        ExLine("Before fees", "%,d ${exResName(dst)}".format(gross), ParchmentIvory)
                        ExLine("Fee (%.1f%%)".format(p.feePct), "−%,d".format((gross - p.output).coerceAtLeast(0L)), if (p.surcharged) ExAmber else WeatheredAsh)
                        ExLine("You receive", "%,d ${exResName(dst)}".format(p.output), ArcaneEmerald)
                        if (p.surcharged) Text("⚠ Part of this is past today's clean quota and pays the 40% surcharge.", color = ExAmber, fontSize = 11.sp)
                    }
                }
                note?.let { Text(it, color = ArcaneEmerald, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
                err?.let { Text(it, color = EmberCrimson, fontSize = 13.sp) }
                GildedButton(
                    text = if (busy) "Exchanging…" else "Exchange",
                    enabled = !busy && !s.lockedIncoming && p != null && p.output >= 1 && amount in 1..have,
                    onClick = {
                        busy = true; note = null; err = null
                        val give = amount; val from = src; val to = dst
                        scope.launch {
                            repo.transmute(from, to, give)
                                .onSuccess { got -> note = "Exchanged %,d ${exResName(from)} for %,d ${exResName(to)}.".format(give, got); amount = 0L; GameSignals.poke() }
                                .onFailure { err = Exchange.cleanError(it.message) }
                            reload(); busy = false
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("exchange_go")
                )
                Text("Exchanged resources land in your top bar (open, not in the Bag). Fees fall as your Storehouse levels up, " +
                    "and the daily quota grows from 250K at Lv 1 to 15M at Lv 25.", color = WeatheredAsh, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun ExOpenBar(e: PlayerEmpire, s: ExchangeState) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ResourceType.entries.forEach { r ->
            val have = e.exOpen(r); val exposed = (have - (s.safe[r] ?: 0L)).coerceAtLeast(0L)
            Column(Modifier.weight(1f).background(BasaltSlate, RoundedCornerShape(6.dp)).padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Image(painterResource(exResArt(r)), exResName(r), modifier = Modifier.size(24.dp))
                Text(formatCompact(have), color = ParchmentIvory, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text(if (exposed == 0L) "all safe" else "${formatCompact(exposed)} exposed", color = if (exposed == 0L) ArcaneEmerald else EmberCrimson,
                    fontSize = 10.sp, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun ExResChips(selected: ResourceType, disabled: ResourceType?, onPick: (ResourceType) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ResourceType.entries.forEach { r ->
            val on = r == selected; val off = r == disabled
            Row(Modifier.weight(1f).background(if (on) Color(0xFF3A2D0E) else BasaltSlate, RoundedCornerShape(8.dp))
                .border(BorderStroke(if (on) 2.dp else 1.dp, if (on) CrownGold else Color(0xFF3A3428)), RoundedCornerShape(8.dp))
                .clickable(enabled = !off) { onPick(r) }.padding(vertical = 6.dp).testTag("exchange_res_${r.name.lowercase()}"),
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(exResArt(r)), null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(3.dp))
                Text(exResName(r), color = if (off) WeatheredAsh.copy(alpha = 0.4f) else ParchmentIvory, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun ExQuotaMeter(s: ExchangeState, now: Long) {
    val frac = if (s.hardCap > 0) (s.quotaUsed.toFloat() / s.hardCap).coerceIn(0f, 1f) else 0f
    val cleanFrac = if (s.hardCap > 0) s.quotaMax.toFloat() / s.hardCap else 0.4f
    val (badge, color) = when {
        s.quotaUsed >= s.hardCap -> "Daily limit reached" to EmberCrimson
        s.quotaUsed >= s.quotaMax -> "40% surcharge" to ExAmber
        else -> "%.1f%% fee".format(s.baseTaxBps / 100.0) to CrownGold
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Daily quota (Storehouse Lv ${s.storehouseLevel})", color = ParchmentIvory, fontSize = 13.sp, modifier = Modifier.weight(1f))
            Text(badge, color = Color(0xFF14110F), fontSize = 11.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.background(color, RoundedCornerShape(10.dp)).padding(horizontal = 8.dp, vertical = 2.dp))
        }
        Box(Modifier.fillMaxWidth().height(12.dp).background(Color(0xFF0E0C0A), RoundedCornerShape(4.dp))) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(frac).background(color, RoundedCornerShape(4.dp)))
            Box(Modifier.fillMaxHeight().fillMaxWidth(cleanFrac.coerceIn(0f, 1f)).border(BorderStroke(1.dp, ParchmentIvory.copy(alpha = 0.5f)), RoundedCornerShape(4.dp)))
        }
        Text("${formatCompact(s.quotaUsed)} used · ${formatCompact(s.quotaMax)} at the normal fee · ${formatCompact(s.hardCap)} max · resets in ${formatCountdown(s.resetsAtMs - now)}",
            color = WeatheredAsh, fontSize = 11.sp)
    }
}

@Composable
private fun ExPill(label: String, modifier: Modifier, onClick: () -> Unit) {
    Text(label, color = CrownGold, fontSize = 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 1,
        modifier = modifier.background(BasaltSlate, RoundedCornerShape(12.dp)).border(BorderStroke(1.dp, CrownGold.copy(alpha = 0.5f)), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick).padding(vertical = 6.dp))
}

@Composable
private fun ExLine(label: String, value: String, color: Color) {
    Row { Text(label, color = WeatheredAsh, fontSize = 13.sp, modifier = Modifier.weight(1f)); Text(value, color = color, fontSize = 14.sp, fontWeight = FontWeight.Bold) }
}

