package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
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
import com.example.data.HeroRarity
import com.example.data.HeroStoreDeal
import com.example.data.HeroStoreItem
import com.example.data.HeroStoreRepository
import com.example.data.HeroStoreState
import com.example.data.Heroes
import com.example.data.formatCountdown
import com.example.ui.theme.CrownGold
import com.example.ui.theme.ForgedIron
import com.example.ui.theme.ParchmentIvory
import com.example.ui.theme.WeatheredAsh
import kotlinx.coroutines.launch

internal val StorePanel = Color(0xFF2A2016)
internal val StoreEdge = Color(0xFF6B5222)

/** Part 197: the Hero Store. Hero Badges buy medals, tomes, keys and three daily hero deals; spare shards trade in. */
@Composable
fun HeroStoreScreen(onChanged: () -> Unit, onDismiss: () -> Unit) {
    val repo = remember { HeroStoreRepository() }
    val scope = rememberCoroutineScope()
    var st by remember { mutableStateOf<HeroStoreState?>(null) }
    var msg by remember { mutableStateOf<Pair<String, Boolean>?>(null) }   // text, is error
    var busy by remember { mutableStateOf(false) }
    fun run(okMsg: (HeroStoreState) -> String, call: suspend () -> Result<HeroStoreState>) {
        if (busy) return
        busy = true
        scope.launch {
            call().onSuccess { st = it; msg = okMsg(it) to false; onChanged() }
                .onFailure { msg = (it.message ?: "That didn't work.") to true }
            busy = false
        }
    }
    LaunchedEffect(Unit) { repo.load().onSuccess { st = it }.onFailure { msg = (it.message ?: "Couldn't open the store.") to true } }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(color = ForgedIron, modifier = Modifier.fillMaxSize().testTag("hero_store")) {
            Column(Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Hero Store", color = CrownGold, fontSize = 24.sp, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f))
                    Text("✕", color = ParchmentIvory, fontSize = 22.sp,
                        modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable(onClick = onDismiss).padding(8.dp).testTag("hero_store_close"))
                }
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(StorePanel)
                    .border(BorderStroke(1.dp, StoreEdge), RoundedCornerShape(10.dp)).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text("🏅", fontSize = 28.sp)
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text("%,d Hero Badges".format(st?.badges ?: 0), color = ParchmentIvory, fontSize = 18.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.testTag("hero_store_badges"))
                        Text("Earn them from every Tavern pull (Silver 1, Gold 10, Ember 25) and by trading spare shards.",
                            color = WeatheredAsh, fontSize = 11.sp)
                    }
                }
                msg?.let { (t, err) ->
                    Text(t, color = if (err) Color(0xFFE0786A) else Color(0xFF8FD18B), fontSize = 13.sp,
                        modifier = Modifier.padding(top = 6.dp).testTag("hero_store_msg"))
                }
                val s = st
                if (s == null) {
                    Box(Modifier.fillMaxWidth().padding(30.dp), contentAlignment = Alignment.Center) { Text("Opening the store…", color = WeatheredAsh) }
                    return@Column
                }
                Column(Modifier.verticalScroll(rememberScrollState()).padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    StoreSection("Today's deals", "New heroes in ${formatCountdown(s.dayResetsInSec * 1000)}")
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        s.deals.forEach { d ->
                            DealCard(d, s, Modifier.weight(1f)) {
                                run({ _ -> "Bought ${d.shards} ${Heroes.def(d.hero)?.name ?: d.hero} shards." }) { repo.buy(d.key) }
                            }
                        }
                    }
                    StoreSection("Daily", "Resets in ${formatCountdown(s.dayResetsInSec * 1000)}")
                    s.items.filter { !it.weekly }.forEach { item ->
                        StoreItemRow(item, s.canBuy(item.price, item.left, item.locked)) { run({ _ -> "Bought ${item.qty} ${item.label}." }) { repo.buy(item.key) } }
                    }
                    StoreSection("Weekly", "Resets in ${formatCountdown(s.weekResetsInSec * 1000)}")
                    s.items.filter { it.weekly }.forEach { item ->
                        StoreItemRow(item, s.canBuy(item.price, item.left, item.locked)) { run({ _ -> "Bought a ${item.label}." }) { repo.buy(item.key) } }
                    }
                    StoreSection("Spare shards", "Shards past what a hero needs for 5★")
                    SpareBox(s) { run({ r -> "Traded spare shards for ${r.traded} Hero Badges." }) { repo.tradeSpare() } }
                    Spacer(Modifier.height(20.dp))
                }
            }
        }
    }
}

@Composable
internal fun StoreSection(title: String, note: String) {
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.Bottom) {
        Text(title, color = CrownGold, fontSize = 16.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif, modifier = Modifier.weight(1f))
        Text(note, color = WeatheredAsh, fontSize = 11.sp)
    }
}

@Composable
internal fun StoreBuyButton(price: Int, enabled: Boolean, label: String, tag: String, modifier: Modifier = Modifier, icon: String = "🏅", onClick: () -> Unit) {
    Box(modifier.height(36.dp).clip(RoundedCornerShape(7.dp))
        .background(if (enabled) Color(0xFFC9882A) else Color(0xFF3A3328))
        .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 10.dp).testTag(tag),
        contentAlignment = Alignment.Center) {
        Text(if (label.isNotEmpty()) label else "$icon $price", color = if (enabled) Color(0xFF2A1A08) else WeatheredAsh,
            fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun DealCard(d: HeroStoreDeal, s: HeroStoreState, modifier: Modifier, onBuy: () -> Unit) {
    val def = Heroes.def(d.hero)
    val r = HeroRarity.of(d.rarity)
    val color = Color(r.color)
    Column(modifier.clip(RoundedCornerShape(10.dp)).background(StorePanel).border(BorderStroke(1.5.dp, color), RoundedCornerShape(10.dp))
        .padding(6.dp).testTag("hero_store_${d.key}"), horizontalAlignment = Alignment.CenterHorizontally) {
        val art = heroArt(d.hero)
        Box(Modifier.size(64.dp).clip(RoundedCornerShape(8.dp)).background(color.copy(alpha = 0.25f)), contentAlignment = Alignment.Center) {
            if (art != 0) Image(painterResource(art), def?.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            else Text(def?.icon ?: "🛡", fontSize = 30.sp)
        }
        Text(def?.name ?: d.hero, color = ParchmentIvory, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, textAlign = TextAlign.Center)
        Text("${r.title} · ×${d.shards} shards", color = color, fontSize = 11.sp, maxLines = 1)
        Spacer(Modifier.height(4.dp))
        StoreBuyButton(d.price, s.canBuy(d.price, d.left), if (d.left <= 0) "Bought" else "", "hero_store_buy_${d.key}", Modifier.fillMaxWidth(), onClick = onBuy)
    }
}

/** One stock row; [pick] / [onPick] for items with options (a hero or a family to choose). Shared with the Arena Store. */
@Composable
internal fun StoreItemRow(item: HeroStoreItem, canBuy: Boolean, icon: String = "🏅", pick: String? = null,
                          onPick: (String) -> Unit = {}, optionLabel: (String) -> String = { it }, onBuy: () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(StorePanel).padding(10.dp).testTag("store_${item.key}")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(item.icon, fontSize = 26.sp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text((if (item.qty > 1) "${item.qty} " else "") + item.label, color = ParchmentIvory, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(item.locked ?: when {
                        item.once -> if (item.left <= 0) "Owned" else "One-time purchase"
                        else -> "${item.left} of ${item.limit} left this ${if (item.weekly) "week" else "day"}"
                    }, color = if (item.locked != null) Color(0xFFE0786A) else WeatheredAsh, fontSize = 12.sp)
            }
            StoreBuyButton(item.price, canBuy, when {
                item.locked != null -> "Locked"; item.left <= 0 -> if (item.once) "Owned" else "Sold out"; else -> "" },
                "store_buy_${item.key}", icon = icon, onClick = onBuy)
        }
        if (item.options.isNotEmpty() && item.locked == null && item.left > 0) {
            Row(Modifier.fillMaxWidth().padding(top = 6.dp).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item.options.forEach { o ->
                    val on = o == pick
                    Text(optionLabel(o), color = if (on) Color(0xFF2A1A08) else ParchmentIvory, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(if (on) CrownGold else Color(0xFF3A3328))
                            .clickable { onPick(o) }.padding(horizontal = 10.dp, vertical = 6.dp).testTag("store_pick_$o"))
                }
            }
        }
    }
}

@Composable
private fun SpareBox(s: HeroStoreState, onTrade: () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(StorePanel).padding(10.dp).testTag("hero_store_spare"),
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (s.spare.isEmpty()) {
            Text("No spare shards yet. Once a hero has enough shards for 5★, any extra can be traded here for badges.",
                color = WeatheredAsh, fontSize = 12.sp)
            return@Column
        }
        s.spare.forEach { x ->
            Row {
                Text("${Heroes.def(x.hero)?.name ?: x.hero}: ${x.spare} spare", color = ParchmentIvory, fontSize = 13.sp, modifier = Modifier.weight(1f))
                Text("🏅 ${x.badges}", color = CrownGold, fontSize = 13.sp)
            }
        }
        Text("Badges a shard: Rare 2 · Epic 5 · Legendary 15 · Sovereign 40", color = WeatheredAsh, fontSize = 11.sp)
        StoreBuyButton(0, true, "Trade all for 🏅 ${s.spareBadges}", "hero_store_trade", Modifier.fillMaxWidth(), onClick = onTrade)
    }
}
