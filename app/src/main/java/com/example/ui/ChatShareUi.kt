package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.data.ChatCard
import com.example.data.formatCompact
import com.example.ui.theme.CrownGold
import com.example.ui.theme.ForgedIron
import com.example.ui.theme.ParchmentIvory
import com.example.ui.theme.WeatheredAsh

/** Where a shared card's tap goes inside Chat (part 152): open the report (kind, ref). Null: cards aren't tappable. */
internal val LocalChatReport = androidx.compose.runtime.staticCompositionLocalOf<((String, String) -> Unit)?> { null }

/**
 * Pick a chat to share to, with an optional short note (part 152). [onShare] gets "WORLD", "REALM" (Kingdom) or
 * "ALLIANCE" and the note.
 */
@Composable
fun ShareToChatDialog(what: String, onShare: (target: String, note: String) -> Unit, onDismiss: () -> Unit) {
    var note by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = ForgedIron,
        title = { Text("Share $what", color = CrownGold, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(note, { note = it.take(120) }, label = { Text("Note (optional)") }, singleLine = true,
                    placeholder = { Text("Need rally help here!") }, modifier = Modifier.fillMaxWidth().testTag("share_note"))
                listOf("ALLIANCE" to "🛡 Alliance chat", "REALM" to "🏰 Kingdom chat", "WORLD" to "🌍 World chat").forEach { (t, label) ->
                    Text(label, color = ParchmentIvory, fontSize = 16.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0xFF2A2620))
                            .border(BorderStroke(1.dp, CrownGold.copy(alpha = 0.6f)), RoundedCornerShape(10.dp))
                            .clickable { onShare(t, note.trim()) }.padding(horizontal = 14.dp, vertical = 10.dp).testTag("share_to_$t"))
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = WeatheredAsh) } }
    )
}

/** "📣 Share" for title bars and sheets. */
@Composable
fun ShareChip(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Text("📣 Share", color = Color(0xFFD9B26A), fontSize = 14.sp, fontWeight = FontWeight.Bold,
        modifier = modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp).testTag("share_button"))
}

/**
 * A shared card inside a chat line (part 152): a battle report (victory / defeat, who fought whom, losses and loot),
 * a scout report, or a map spot. The body opens the report; the 📍 badge jumps to the spot on the realm map.
 */
@Composable
internal fun ChatCardView(card: ChatCard) {
    if (card.kind == "RALLY") { card.ref?.let { RallyCardView(it) }; return }
    val jump = LocalChatJump.current
    val open = LocalChatReport.current
    val (banner, bannerColor) = when (card.kind) {
        "REPORT" -> when {
            card.type == "GATHER" -> "🌾 HARVEST" to Color(0xFF6FA34A)
            card.win -> "⚔ VICTORY" to Color(0xFFD9A93A)
            else -> "💀 DEFEAT" to Color(0xFFC0392B)
        }
        "SCOUT" -> "🔭 SCOUT REPORT" to Color(0xFF5B8DB8)
        else -> "📍 LOCATION" to Color(0xFF3FA7A0)
    }
    Column(
        Modifier.padding(top = 4.dp).widthIn(min = 200.dp, max = 260.dp).clip(RoundedCornerShape(10.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF241F1A), Color(0xFF15120F))))
            .border(BorderStroke(1.5.dp, bannerColor), RoundedCornerShape(10.dp))
            .then(if (open != null && card.ref != null) Modifier.clickable { open(card.kind, card.ref) } else Modifier)
            .testTag("chat_card_${card.kind.lowercase()}")
    ) {
        Text(banner, color = Color(0xFF15120F), fontSize = 12.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.fillMaxWidth().background(bannerColor).padding(horizontal = 10.dp, vertical = 3.dp))
        Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
            when (card.kind) {
                "REPORT" -> {
                    Text(tagged(card.attTag, card.att) + "  vs  " + tagged(card.defTag, card.def), color = ParchmentIvory, fontSize = 14.sp,
                        fontWeight = FontWeight.Bold, maxLines = 2)
                    Text(buildList {
                        if (card.attLost > 0 || card.defLost > 0) add("Losses ${formatCompact(card.attLost)} / ${formatCompact(card.defLost)}")
                        if (card.loot > 0) add("Loot ${formatCompact(card.loot)}")
                    }.joinToString(" • ").ifBlank { "Tap for the full report" }, color = WeatheredAsh, fontSize = 12.sp)
                }
                "SCOUT" -> {
                    Text(tagged(card.targetTag, card.target), color = ParchmentIvory, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text(buildList {
                        if (card.keep > 0) add("Keep Lv ${card.keep}")
                        if (card.power > 0) add("Power ${formatCompact(card.power)}")
                        add("Intel Lv ${card.intel}")
                    }.joinToString(" • "), color = WeatheredAsh, fontSize = 12.sp)
                }
                else -> Text(card.label.ifBlank { "A spot on the map" }, color = ParchmentIvory, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                if (open != null && card.ref != null) Text("Open report ›", color = CrownGold, fontSize = 12.sp)
                Spacer(Modifier.weight(1f))
                if (card.x != null && card.y != null) {
                    Text("📍 X:${card.x} Y:${card.y}", color = Color(0xFF15120F), fontSize = 12.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(Color(0xFFF2C14E))
                            .then(if (jump != null) Modifier.clickable { jump(card.x, card.y) } else Modifier)
                            .padding(horizontal = 8.dp, vertical = 2.dp).testTag("chat_card_xy"))
                }
            }
        }
    }
}

private fun tagged(tag: String?, name: String) = (tag?.takeIf { it.isNotBlank() }?.let { "[$it] " } ?: "") + name.ifBlank { "?" }


/**
 * The live rallies a RALLY card reads from (part 153): the alliance's rally list (already polled every few seconds),
 * the shared game clock, and what the card's button does. One clock for every card on screen.
 */
internal class RallyBoard(
    val rallies: List<com.example.data.AllianceRally>,
    val myUid: String,
    val nowMs: Long,
    val onJoin: (com.example.data.AllianceRally) -> Unit,
    val onReport: ((String) -> Unit)? = null,
    /** Part 154: join with chosen troops (the join sheet); null falls back to [onJoin]. */
    val actions: RallyActions? = null
)
internal val LocalRallyBoard = androidx.compose.runtime.compositionLocalOf<RallyBoard?> { null }

/** A rally card: war (crimson) or boss (purple) banner with a live countdown, leader and target, fill bar, and one button. */
@Composable
internal fun RallyCardView(rallyId: String) {
    val board = LocalRallyBoard.current
    val jump = LocalChatJump.current
    val r = board?.rallies?.firstOrNull { it.id == rallyId }
    val st = com.example.data.RallyCards.state(r, board?.myUid.orEmpty(), board?.nowMs ?: System.currentTimeMillis())
    val color = if (st.pvp) Color(0xFFB8322A) else Color(0xFF7B4FC4)
    val dim = st.action == com.example.data.RallyAction.ENDED
    var joining by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    if (joining && r != null && board?.actions != null) JoinRallySheet(r, board.actions, onDismiss = { joining = false })
    Column(
        Modifier.padding(top = 4.dp).widthIn(min = 220.dp, max = 270.dp).clip(RoundedCornerShape(10.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF241F1A), Color(0xFF15120F))))
            .border(BorderStroke(1.5.dp, if (dim) Color(0xFF55504A) else color), RoundedCornerShape(10.dp))
            .testTag("rally_card")
    ) {
        Row(Modifier.fillMaxWidth().background(if (dim) Color(0xFF3A3632) else color).padding(horizontal = 10.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text(if (st.pvp) "⚔ WAR RALLY" else "🐉 BOSS RALLY", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f))
            Text(st.pill, color = Color(0xFFFFE9B0), fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.testTag("rally_pill"))
        }
        Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
            if (r == null) {
                Text("This rally is over.", color = WeatheredAsh, fontSize = 13.sp)
                return@Column
            }
            Text("👑 ${r.leaderName.ifBlank { "Leader" }}  →  ${r.targetName}", color = ParchmentIvory, fontSize = 14.sp,
                fontWeight = FontWeight.Bold, maxLines = 2)
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                Text("Target", color = WeatheredAsh, fontSize = 12.sp)
                Spacer(Modifier.weight(1f))
                Text("📍 X:${r.targetX} Y:${r.targetY}", color = Color(0xFF15120F), fontSize = 12.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(Color(0xFFF2C14E))
                        .then(if (jump != null) Modifier.clickable { jump(r.targetX, r.targetY) } else Modifier)
                        .padding(horizontal = 8.dp, vertical = 2.dp).testTag("rally_target_xy"))
            }
            if (st.cap > 0) {
                val f = (st.pooled.toFloat() / st.cap).coerceIn(0f, 1f)
                androidx.compose.material3.LinearProgressIndicator(progress = { f }, color = color, trackColor = Color(0xFF3A3632),
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
                Text("${formatCompact(st.pooled)} / ${formatCompact(st.cap)} troops • Joiners ${st.joiners}/${st.maxJoiners}",
                    color = WeatheredAsh, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
            }
            st.filter?.let { Text("🎯 $it", color = Color(0xFFF2C14E), fontSize = 12.sp, fontWeight = FontWeight.Bold) }
            // part 154: joiners march to the leader's castle first
            if (st.enRoute > 0) Text("🐎 ${st.enRoute} on the way to ${r.leaderName.ifBlank { "the leader" }}", color = WeatheredAsh, fontSize = 12.sp)
            if (st.myArrivalMs > 0) Text(
                (if (st.late) "⚠ You arrive in " else "Your army arrives in ") +
                    com.example.data.RallyCards.clock(st.myArrivalMs - (board?.nowMs ?: 0L)) + if (st.late) " — after it marches! Speed up." else "",
                color = if (st.late) Color(0xFFF2A33A) else Color(0xFF8FD08C), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            val rally = r
            val label: String; val onClick: (() -> Unit)?
            when (st.action) {
                com.example.data.RallyAction.JOIN -> { label = "⚔ Join Rally"
                    onClick = board?.let { b -> { if (b.actions != null) joining = true else b.onJoin(rally) } } }
                com.example.data.RallyAction.JOINED -> { label = "✓ Joined"; onClick = null }
                com.example.data.RallyAction.LEADER -> { label = "👑 Your rally"; onClick = null }
                com.example.data.RallyAction.FULL -> { label = "Rally full"; onClick = null }
                com.example.data.RallyAction.MARCHING -> { label = "👁 Watch on map"; onClick = jump?.let { j -> { j(rally.targetX, rally.targetY) } } }
                com.example.data.RallyAction.REPORT -> { label = "📜 View battle report"; onClick = board?.onReport?.let { rep -> { rep(rally.id) } } }
                com.example.data.RallyAction.ENDED -> { label = "Rally disbanded"; onClick = null }
            }
            val enabled = onClick != null
            Text(label, color = if (enabled) Color(0xFF15120F) else WeatheredAsh, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.padding(top = 6.dp).fillMaxWidth().clip(RoundedCornerShape(8.dp))
                    .background(if (enabled) Brush.horizontalGradient(listOf(Color(0xFFF2C14E), Color(0xFFD9A93A)))
                        else Brush.horizontalGradient(listOf(Color(0xFF2E2A26), Color(0xFF2E2A26))))
                    .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                    .padding(vertical = 8.dp).testTag("rally_action"))
        }
    }
}
