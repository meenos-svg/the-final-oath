package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DistrictRules
import com.example.data.RealmWarStatus
import com.example.data.formatCompact
import com.example.ui.theme.BurnishedCharcoal
import com.example.ui.theme.CrownGold
import com.example.ui.theme.EmberCrimson
import com.example.ui.theme.ForgedIron
import com.example.ui.theme.GildedHighlight
import com.example.ui.theme.ParchmentIvory
import com.example.ui.theme.WeatheredAsh

/** Part 173: the Realm War screen: score, clock, the four Rift Gates and the top scorers. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RealmWarSheet(war: RealmWarStatus, phoneNowMs: Long, myCastle: Long, onCross: (Int) -> Unit, onReturnHome: () -> Unit, onDismiss: () -> Unit) {
    val now = phoneNowMs + war.clockSkewMs
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = ForgedIron) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp).testTag("realm_war_sheet"),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("⚔ Realm War", color = CrownGold, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(war.mine.name, color = CrownGold, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text(formatCompact(war.mine.score), color = ParchmentIvory, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                }
                Text("vs", color = WeatheredAsh, fontSize = 14.sp)
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                    Text(war.enemy.name, color = EmberCrimson, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text(formatCompact(war.enemy.score), color = ParchmentIvory, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                }
            }
            Text(when {
                war.prep -> "The Rift Gates open in ${DistrictRules.clock((war.invasionStartsAtMs - now) / 1000L)}. Bring your armies home and get ready."
                war.invasion -> "The war ends in ${DistrictRules.clock((war.endsAtMs - now) / 1000L)}."
                else -> war.winner?.let { "$it won the Realm War." } ?: "The Realm War ended in a draw."
            }, color = GildedHighlight, fontSize = 13.sp)
            Text("Your points: ${formatCompact(war.myPoints)}", color = ParchmentIvory, fontSize = 14.sp)
            Text("Points: 1 per enemy troop killed · 1 per 1,000 resources gathered in their realm · +50 a minute per enemy Capital Keep or Grand Fortress your alliance holds · +200 a minute for their Throne.",
                color = WeatheredAsh, fontSize = 12.sp)
            if (war.truce && !war.ended) Text("Civil truce: lords of the same realm can't attack each other until the war ends. Realm Passage is closed.", color = WeatheredAsh, fontSize = 12.sp)

            if (war.invader) {
                Surface(color = Color(0x33B0102A), shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, EmberCrimson)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("You are in ${war.enemy.name}.", color = ParchmentIvory, fontWeight = FontWeight.Bold)
                        Text("If your walls fall, or when the war ends, you're brought home with a 1-hour shield. Your marches come back with you.",
                            color = WeatheredAsh, fontSize = 12.sp)
                        OutlinedButton(onClick = onReturnHome, border = BorderStroke(1.dp, CrownGold), modifier = Modifier.fillMaxWidth().testTag("war_return_home")) {
                            Text("Return home through the rift", color = CrownGold)
                        }
                    }
                }
            } else if (!war.ended) {
                Text("RIFT GATES INTO ${war.enemy.name.uppercase()}", color = CrownGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                if (myCastle < war.minCastle) Text("The free War Teleport needs Castle level ${war.minCastle}.", color = WeatheredAsh, fontSize = 12.sp)
                war.rifts.forEach { r ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("${r.name} Rift", color = ParchmentIvory, fontSize = 14.sp)
                            Text("${r.invaders} of your realm there", color = WeatheredAsh, fontSize = 11.sp)
                        }
                        OutlinedButton(onClick = { onCross(r.slot) }, enabled = war.canTeleport, border = BorderStroke(1.dp, if (war.canTeleport) EmberCrimson else BurnishedCharcoal),
                            modifier = Modifier.testTag("war_cross_${r.slot}")) {
                            Text("Cross (free)", color = if (war.canTeleport) ParchmentIvory else WeatheredAsh, fontSize = 12.sp)
                        }
                    }
                }
            }
            if (war.top.isNotEmpty()) {
                Text("TOP SCORERS", color = CrownGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                war.top.forEachIndexed { i, s ->
                    Row(Modifier.fillMaxWidth()) {
                        Text("${i + 1}. ${s.name}", color = ParchmentIvory, fontSize = 13.sp, modifier = Modifier.weight(1f), maxLines = 1)
                        Text("${s.realm} · ${formatCompact(s.points)}", color = WeatheredAsh, fontSize = 12.sp)
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
        }
    }
}
