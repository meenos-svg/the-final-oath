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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import com.example.data.AutoRally
import com.example.data.AutoRallyRepository
import com.example.ui.theme.CrownGold
import com.example.ui.theme.ParchmentIvory
import com.example.ui.theme.WeatheredAsh
import kotlinx.coroutines.launch

/** Part 168: "Auto-join rallies" with the share of troops to send. Saves at once. */
@Composable
fun AutoRallySettings(modifier: Modifier = Modifier) {
    val repo = remember { AutoRallyRepository() }
    val scope = rememberCoroutineScope()
    var s by remember { mutableStateOf<AutoRally?>(null) }
    var err by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { repo.get().onSuccess { s = it } }
    fun save(n: AutoRally) {
        val old = s; s = n
        scope.launch { repo.set(n).onSuccess { s = it; err = null }.onFailure { s = old; err = it.localizedMessage } }
    }
    val cur = s ?: return

    Column(modifier.fillMaxWidth().padding(vertical = 6.dp).testTag("auto_rally"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("⚔ Auto-join rallies", color = ParchmentIvory, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text("Answer every rally your alliance sounds, even when you're away.", color = WeatheredAsh, fontSize = 11.sp)
            }
            Switch(cur.on, { save(cur.copy(on = it)) }, modifier = Modifier.testTag("auto_rally_switch"),
                colors = SwitchDefaults.colors(checkedTrackColor = CrownGold, checkedThumbColor = Color.Black))
        }
        if (cur.on) {
            Text("Send ${cur.pct}% of the troops at home", color = ParchmentIvory, fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(10, 25, 50, 75, 100).forEach { v ->
                    val on = cur.pct == v
                    Text("$v%", color = if (on) Color.Black else CrownGold, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(if (on) CrownGold else Color.Transparent)
                            .border(BorderStroke(1.dp, CrownGold), RoundedCornerShape(6.dp)).clickable { save(cur.copy(pct = v)) }
                            .padding(horizontal = 8.dp, vertical = 3.dp).testTag("auto_rally_pct_$v"))
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()
                .clickable { save(cur.copy(shield = !cur.shield)) }.testTag("auto_rally_shield")) {
                Checkbox(cur.shield, { save(cur.copy(shield = it)) })
                Text("Join castle rallies even if it drops my shield", color = ParchmentIvory, fontSize = 12.sp)
            }
            Text("Your march limit, the rally's room and boss stamina still apply. You get a mail each time your troops join.",
                color = WeatheredAsh, fontSize = 11.sp)
        }
        err?.let { Text(it, color = Color(0xFFE0614F), fontSize = 11.sp) }
    }
}
