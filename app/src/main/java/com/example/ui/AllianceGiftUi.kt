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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AllianceGifts
import com.example.ui.theme.CrownGold
import com.example.ui.theme.ParchmentIvory
import com.example.ui.theme.WeatheredAsh

/**
 * Part 233: the Alliance Gifts card on the alliance main screen, so gifts from rally bosses aren't forgotten
 * (they used to be opened only from the Hall of War or the Embassy). Always shown; "What are these?" explains them.
 */
@Composable
fun AllianceGiftCard(gifts: Long, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    var info by rememberSaveable { mutableStateOf(false) }
    val ready = gifts > 0
    Column(
        modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color(0xFF3A2A12), Color(0xFF1E1A12))), RoundedCornerShape(8.dp))
            .border(BorderStroke(2.dp, if (ready) CrownGold else Color(0xFF6B5A3A)), RoundedCornerShape(8.dp))
            .padding(10.dp).testTag("alliance_gifts"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("🎁", fontSize = 30.sp)
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                Text("Alliance Gifts", color = CrownGold, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Text(if (ready) "${AllianceGifts.label(gifts)} waiting to open!" else "None waiting. Kill a rally boss to earn one.",
                    color = if (ready) ParchmentIvory else WeatheredAsh, fontSize = 13.sp)
            }
        }
        if (ready) GildedButton(text = "Open ${AllianceGifts.label(gifts)}", onClick = onOpen,
            modifier = Modifier.fillMaxWidth().testTag("open_alliance_gifts"))
        Text(if (info) "▾ Hide info" else "ⓘ What are these?", color = CrownGold, fontSize = 13.sp,
            modifier = Modifier.clickable { info = !info }.padding(vertical = 2.dp).testTag("alliance_gifts_info"))
        if (info) {
            Text("When your alliance's rally defeats a rally boss on the world map, every member gets an Alliance Gift, " +
                "even if you didn't join the rally. The stronger the boss, the better the gift. Resources come as crates in your bag.",
                color = ParchmentIvory, fontSize = 12.sp)
            AllianceGifts.TIERS.forEach { t ->
                Column {
                    Text("${t.name} — ${t.boss}", color = CrownGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text(AllianceGifts.contents(t), color = WeatheredAsh, fontSize = 11.sp)
                }
            }
            Text("You can also open them from the Hall of War in your citadel.", color = WeatheredAsh, fontSize = 11.sp)
        }
    }
}
