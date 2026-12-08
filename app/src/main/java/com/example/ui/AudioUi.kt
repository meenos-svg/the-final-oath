package com.example.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.GameAudio
import com.example.data.BattleLog
import com.example.ui.theme.CrownGold
import com.example.ui.theme.ParchmentIvory
import com.example.ui.theme.WeatheredAsh

/** Part 205: which music fits the screen: war while an enemy march is coming, the realm on the map, the castle at home. */
fun musicFor(tab: Int, war: Boolean): String = when {
    war -> "war"
    tab == 1 -> "realm"
    else -> "castle"
}

/** Whether this lord's side won a battle report, or null when it isn't a fight of theirs that deserves a sound. */
fun reportOutcome(log: BattleLog, me: String): Boolean? = when {
    log.battleType == "GATHER" -> null
    log.attackerUid == me -> log.victory
    log.defenderUid == me -> !log.victory
    else -> null
}

/**
 * Part 205: plays the music for the screen and a fanfare (or a low drum) when a new battle report of yours arrives.
 * Kept out of CrownfallApp, which is near the JVM method-size limit.
 */
@Composable
fun GameAudioEffects(tab: Int, war: Boolean, battleLogs: List<BattleLog>, me: String) {
    val track = musicFor(tab, war)
    LaunchedEffect(track) { GameAudio.music(track) }
    val seen = remember { HashSet<String>() }
    LaunchedEffect(battleLogs) {
        val first = seen.isEmpty()
        val fresh = battleLogs.filter { seen.add(it.id) }
        if (first) return@LaunchedEffect   // the first load is history, not news
        fresh.firstNotNullOfOrNull { reportOutcome(it, me) }?.let { GameAudio.sfx(if (it) "victory" else "defeat") }
    }
}

/** A volume slider's 0..1 as a whole percent. */
fun volumePercent(v: Float): Int = Math.round(v.coerceIn(0f, 1f) * 100)

/** Part 205: music and sound settings. */
@Composable
fun SoundSettings(modifier: Modifier = Modifier) {
    val s by GameAudio.settings.collectAsState()
    ObsidianCard(modifier = modifier.fillMaxWidth(), highlightBorder = CrownGold.copy(alpha = 0.5f)) {
        Column(Modifier.fillMaxWidth().testTag("sound_settings")) {
            Text("Sound", color = CrownGold, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            AudioRow("Music", "Castle, realm and war themes", s.music, s.musicVol, "music",
                { GameAudio.update(s.copy(music = it)) }, { GameAudio.update(s.copy(musicVol = it)) })
            AudioRow("Sound effects", "Fanfares, horns, chimes and impacts", s.sfx, s.sfxVol, "sfx",
                { GameAudio.update(s.copy(sfx = it)) }, { GameAudio.update(s.copy(sfxVol = it)); GameAudio.sfx("collect") })
        }
    }
}

@Composable
private fun AudioRow(title: String, sub: String, on: Boolean, vol: Float, tag: String, onToggle: (Boolean) -> Unit, onVol: (Float) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = ParchmentIvory, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(sub, color = WeatheredAsh, fontSize = 12.sp)
        }
        Switch(checked = on, onCheckedChange = onToggle, modifier = Modifier.testTag("${tag}_switch"))
    }
    if (on) Row(verticalAlignment = Alignment.CenterVertically) {
        Text("🔈", fontSize = 14.sp)
        Slider(value = vol, onValueChange = onVol, valueRange = 0f..1f, modifier = Modifier.weight(1f).padding(horizontal = 6.dp).testTag("${tag}_volume"),
            colors = SliderDefaults.colors(thumbColor = CrownGold, activeTrackColor = CrownGold))
        Text("${volumePercent(vol)}%", color = ParchmentIvory, fontSize = 13.sp, modifier = Modifier.testTag("${tag}_percent"))
    }
}
