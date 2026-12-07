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
import androidx.compose.runtime.mutableStateMapOf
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.ArenaStoreRepository
import com.example.data.ArenaStoreState
import com.example.data.HeroStoreItem
import com.example.data.Heroes
import com.example.data.Loot
import com.example.data.formatCountdown
import com.example.ui.theme.CrownGold
import com.example.ui.theme.ForgedIron
import com.example.ui.theme.ParchmentIvory
import com.example.ui.theme.WeatheredAsh
import kotlinx.coroutines.launch

/** Part 198: the Arena Store. Arena Coins buy daily, weekly and one-time stock; better tiers unlock better items. */
@Composable
fun ArenaStoreScreen(onChanged: () -> Unit, onDismiss: () -> Unit) {
    val repo = remember { ArenaStoreRepository() }
    val scope = rememberCoroutineScope()
    var st by remember { mutableStateOf<ArenaStoreState?>(null) }
    var msg by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    var busy by remember { mutableStateOf(false) }
    val picks = remember { mutableStateMapOf<String, String>() }
    LaunchedEffect(Unit) { repo.load().onSuccess { st = it }.onFailure { msg = (it.message ?: "Couldn't open the store.") to true } }
    fun buy(item: HeroStoreItem) {
        if (busy) return
        busy = true
        val pick = picks[item.key]
        scope.launch {
            repo.buy(item.key, pick).onSuccess {
                st = it; onChanged()
                msg = "Bought ${if (pick != null) optionName(pick) + ": " else ""}${if (item.qty > 1) "${item.qty} " else ""}${item.label}." to false
            }.onFailure { msg = (it.message ?: "That didn't work.") to true }
            busy = false
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(color = ForgedIron, modifier = Modifier.fillMaxSize().testTag("arena_store")) {
            Column(Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Arena Store", color = CrownGold, fontSize = 24.sp, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f))
                    Text("✕", color = ParchmentIvory, fontSize = 22.sp,
                        modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable(onClick = onDismiss).padding(8.dp).testTag("arena_store_close"))
                }
                val s = st
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(StorePanel)
                    .border(BorderStroke(1.dp, StoreEdge), RoundedCornerShape(10.dp)).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text("🪙", fontSize = 28.sp)
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text("%,d Arena Coins".format(s?.coins ?: 0), color = ParchmentIvory, fontSize = 18.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.testTag("arena_store_coins"))
                        Text("Your tier: ${ArenaStoreState.TIERS.getOrElse(s?.tierLevel ?: 0) { "Bronze" }}. Climb the Arena to unlock more.",
                            color = WeatheredAsh, fontSize = 11.sp)
                    }
                }
                msg?.let { (t, err) ->
                    Text(t, color = if (err) Color(0xFFE0786A) else Color(0xFF8FD18B), fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
                }
                if (s == null) {
                    Box(Modifier.fillMaxWidth().padding(30.dp), contentAlignment = Alignment.Center) { Text("Opening the store…", color = WeatheredAsh) }
                    return@Column
                }
                Column(Modifier.verticalScroll(rememberScrollState()).padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    @Composable
                    fun rows(list: List<HeroStoreItem>) = list.forEach { item ->
                        StoreItemRow(item, s.canBuy(item, picks[item.key]), icon = "🪙", pick = picks[item.key],
                            onPick = { picks[item.key] = it }, optionLabel = ::optionName) { buy(item) }
                    }
                    StoreSection("Daily", "Resets in ${formatCountdown(s.dayResetsInSec * 1000)}")
                    rows(s.items.filter { it.period == "D" })
                    StoreSection("Weekly", "Resets in ${formatCountdown(s.weekResetsInSec * 1000)}")
                    rows(s.items.filter { it.weekly })
                    StoreSection("Cosmetics", "Yours to keep")
                    rows(s.items.filter { it.once })
                    Spacer(Modifier.height(20.dp))
                }
            }
        }
    }
}

/** A pick option's name: a hero, or a gear family material. */
private fun optionName(key: String): String =
    Heroes.def(key)?.name ?: Loot.FAMILIES.firstOrNull { it.key == key }?.let { "${it.icon} ${it.title}" } ?: key
