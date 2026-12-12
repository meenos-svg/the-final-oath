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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.Decor
import com.example.data.DecorItem
import com.example.data.DecorKind
import com.example.data.DecorState
import com.example.data.PlayerEmpire
import com.example.data.formatCountdown

private val DBg = Color(0xFF101114)
private val DPanel = Color(0xFF1B1C20)
private val DLine = Color(0xFF3A3A40)
private val DGold = Color(0xFFD9B45A)
private val DText = Color(0xFFEDE6D6)
private val DDim = Color(0xFF9C978C)
private val DGreen = Color(0xFF6FD08C)

/** Decorate (part 142): avatar frames, march looks, castle skins and wings, with their bonuses. */
@Composable
fun DecorateScreen(
    state: DecorState?,
    empire: PlayerEmpire,
    nowMs: Long,
    onLoad: () -> Unit,
    onEquip: (DecorKind, String?) -> Unit,
    onDismiss: () -> Unit
) {
    LaunchedEffect(Unit) { onLoad() }
    var tab by remember { mutableStateOf(DecorKind.FRAME) }
    var pickedKey by remember { mutableStateOf<String?>(null) }
    var fullSet by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(Modifier.fillMaxSize().background(DBg).statusBarsPadding().navigationBarsPadding().testTag("decorate_screen")) {
            ReportTitleBar("Decorate", onBack = onDismiss) {
                if (state != null) Text("Score ${state.score}", color = DGold, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(end = 12.dp).testTag("decor_score"))
            }
            if (state == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Opening the wardrobe…", color = DDim) }
                return@Column
            }
            val list = state.of(tab)
            val picked = list.firstOrNull { it.key == pickedKey } ?: state.equipped(tab) ?: list.firstOrNull()

            // ---- preview
            Box(Modifier.fillMaxWidth().height(300.dp).clipToBounds().background(Brush.verticalGradient(listOf(Color(0xFF2C3A24), Color(0xFF1A2216)))),
                contentAlignment = Alignment.Center) {
                // part 144: the whole look (castle with wings, portrait with frame, a chat line) with the picked piece swapped in.
                // #233: by default only the picked piece changes, so the rest is what you really wear; a set piece offers
                // a "Preview set" chip to see the full set
                if (picked != null && picked.kind != DecorKind.MARCH) {
                    val set = Decor.setOf(picked.key)
                    val showSet = set != null && fullSet
                    fun keyFor(k: DecorKind): String? =
                        if (picked.kind == k) picked.key
                        else (if (showSet) set!!.firstOrNull { s -> state.items.any { it.key == s && it.kind == k } } else null)
                            ?: state.equipped(k)?.key
                    LookPreview(keyFor(DecorKind.CASTLE), keyFor(DecorKind.WINGS), keyFor(DecorKind.FRAME), keyFor(DecorKind.BUBBLE), empire,
                        setName = if (showSet) "${Decor.setName(picked.key)} set (preview)" else null)
                    if (set != null) Text(if (fullSet) "✕ Just this piece" else "👁 Preview set", color = DGold, fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.align(Alignment.TopEnd).padding(8.dp).clip(RoundedCornerShape(12.dp))
                            .background(Color(0xCC101114)).border(BorderStroke(1.dp, DGold), RoundedCornerShape(12.dp))
                            .clickable { fullSet = !fullSet }.padding(horizontal = 10.dp, vertical = 4.dp).testTag("decor_preview_set"))
                } else if (picked != null) DecorPreview(picked, empire, castleKey = state.equipped(DecorKind.CASTLE)?.key)
                Text(tab.shows, color = DDim, fontSize = 11.sp,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(6.dp).background(Color(0xB3101114), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 2.dp))
            }

            // ---- the picked piece
            if (picked != null) DecorDetails(picked, nowMs, onUse = { onEquip(tab, if (picked.isDefault) null else picked.key) })

            // ---- slot tabs
            Row(Modifier.fillMaxWidth().background(DPanel).padding(horizontal = 8.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DecorKind.entries.forEach { k ->
                    val on = k == tab
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                        .background(if (on) Color(0xFF3A3220) else Color.Transparent)
                        .border(BorderStroke(1.dp, if (on) DGold else DLine), RoundedCornerShape(10.dp))
                        .clickable { tab = k; pickedKey = null }.padding(vertical = 6.dp).testTag("decor_tab_${k.key}"),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(k.icon, fontSize = 18.sp)
                        Text(k.title, color = if (on) DGold else DText, fontSize = 11.sp)
                        Text("${state.ownedCount(k)}/${state.of(k).size}", color = DDim, fontSize = 10.sp)
                    }
                }
            }

            // ---- pieces
            LazyVerticalGrid(GridCells.Fixed(3), Modifier.weight(1f).fillMaxWidth().padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(list, key = { it.key }) { item ->
                    DecorTile(item, selected = item.key == picked?.key, onClick = { pickedKey = item.key })
                }
            }
            if (state.freeTesting) Text("Testing: every lord has every piece for free for now.", color = DDim, fontSize = 11.sp,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp))
        }
    }
}

/** Part 202: the landing effect playing over a castle, again every few seconds. */
@Composable
private fun LandingPreview(key: String) {
    val spec = Decor.landing(key)
    val castle = mapSprite("castle3")
    val sheet = rememberDecorAnim(spec.anim)
    val ms = rememberAnimClock()
    androidx.compose.foundation.Canvas(Modifier.size(300.dp, 220.dp).testTag("landing_preview")) {
        val cycle = spec.durationMs + 1200L
        val start = ms - ms % cycle
        val t = (ms - start).toFloat() / spec.durationMs
        val dw = size.width * 0.42f; val cx = size.width / 2; val cy = size.height * 0.80f
        val appear = if (t > 1f) 1f else ((t - spec.impactAt) / 0.08f).coerceIn(0f, 1f)
        if (t <= 1f) drawLanding(spec, t, cx, cy, dw, sheet, start, ms)
        castle?.let { c ->
            val dh = dw * c.height / c.width
            drawImage(c, dstOffset = androidx.compose.ui.unit.IntOffset((cx - dw / 2).toInt(), (cy - dh * 0.72f).toInt()),
                dstSize = androidx.compose.ui.unit.IntSize(dw.toInt(), dh.toInt()), alpha = appear)
        }
    }
}

@Composable
private fun mapSprite(name: String?): androidx.compose.ui.graphics.ImageBitmap? {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    return remember(name) {
        name?.let { n -> runCatching { ctx.assets.open("mapsprites/$n.webp").use { android.graphics.BitmapFactory.decodeStream(it)?.asImageBitmap() } }.getOrNull() }
    }
}

@Composable
private fun DecorPreview(item: DecorItem, empire: PlayerEmpire, castleKey: String?) {
    when (item.kind) {
        DecorKind.CASTLE, DecorKind.WINGS -> {   // the real realm-map art, as other lords will see it
            val castleName = Decor.castleSprite(if (item.kind == DecorKind.CASTLE) item.key else castleKey) ?: "castle3"
            val wingsName = if (item.kind == DecorKind.WINGS) Decor.wingsSprite(item.key) else null
            val castleAnim = Decor.ANIMS.containsKey(castleName); val wingsAnim = Decor.ANIMS.containsKey(wingsName ?: "")
            val castle = if (castleAnim) null else mapSprite(castleName)
            val wings = if (wingsAnim) null else mapSprite(wingsName)
            Box(Modifier.size(300.dp, 210.dp), contentAlignment = Alignment.BottomCenter) {
                // part 144: animated sheets (Bullishness) play here as they do on the map
                if (wingsAnim) AnimatedDecorFit(wingsName!!, Modifier.align(Alignment.TopCenter).size(300.dp, 166.dp))
                wings?.let { androidx.compose.foundation.Image(it, null, Modifier.align(Alignment.TopCenter).size(300.dp, 150.dp)) }
                if (castleAnim) AnimatedDecorFit(castleName, Modifier.size(210.dp, 200.dp))
                castle?.let { androidx.compose.foundation.Image(it, item.title, Modifier.size(190.dp, 165.dp)) }
            }
            return
        }
        DecorKind.TELEPORT -> { LandingPreview(item.key); return }   // part 202
        DecorKind.MARCH -> {   // part 204: the army as it walks on the realm map
            AnimatedDecorFit(Decor.marchSprite(item.key), Modifier.size(260.dp, 190.dp).testTag("march_preview")); return
        }
        else -> {}
    }
    when (item.kind) {
        DecorKind.FRAME -> Box(Modifier.size(200.dp), contentAlignment = Alignment.Center) {
            val art = Decor.frameArt(item.key)
            LordAvatar(avatar = empire.avatar, avatarUrl = empire.avatarUrl, size = if (art != null) 96.dp else 120.dp)
            if (art != null) AnimatedFrameOverlay(art, 96.dp)
            else frameBrush(item.key)?.let { b -> Box(Modifier.size(132.dp).border(BorderStroke(8.dp, b), CircleShape)) }
        }
        DecorKind.BUBBLE -> if (Decor.bubbleArt(item.key) != null) {
            val art = Decor.bubbleArt(item.key)!!; val spec = bubbleSpec(art)
            Box(Modifier.widthIn(max = 260.dp)) {
                AnimatedSliceBubble(art, spec, Modifier.matchParentSize())
                Text(when (item.key) { "BULL_BUBBLE" -> "The herd rides at dawn."; "FAIRY_BUBBLE" -> "Follow the lantern light."; "JADE_BUBBLE" -> "The sky dragon wakes."; else -> "My heart is sworn to the realm." }, color = Color(0xFFFFEBD2), fontSize = 16.sp,
                    modifier = Modifier.padding(start = spec.padStart, end = spec.padEnd, top = spec.padTop + 3.dp, bottom = spec.padBottom + 6.dp))
            }
        } else Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(130.dp).clip(RoundedCornerShape(16.dp)).background(decorSwatch(item.key)), contentAlignment = Alignment.Center) {
                Text(item.kind.icon, fontSize = 54.sp)
            }
        }
        else -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(130.dp).clip(RoundedCornerShape(16.dp)).background(decorSwatch(item.key)), contentAlignment = Alignment.Center) {
                Text(item.kind.icon, fontSize = 54.sp)
            }
            if (!item.isDefault) Text("Painted art coming soon", color = DDim, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
        }
    }
}

/** The full look: castle and wings as the realm map draws them, then a chat line with the frame and bubble. */
@Composable
private fun LookPreview(castleKey: String?, wingsKey: String?, frameKey: String?, bubbleKey: String?, empire: PlayerEmpire, setName: String?) {
    val castleName = Decor.castleSprite(castleKey) ?: "castle3"
    val wingsName = Decor.wingsSprite(wingsKey)
    val castleImg = if (Decor.ANIMS.containsKey(castleName)) rememberDecorAnim(castleName) else mapSprite(castleName)
    val wingsImg = when { wingsName == null -> null; Decor.ANIMS.containsKey(wingsName) -> rememberDecorAnim(wingsName); else -> mapSprite(wingsName) }
    val ms = rememberAnimClock()
    val aura = Decor.skinAura(castleKey)
    Column(Modifier.fillMaxSize().padding(top = 6.dp, bottom = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (setName != null) Text(setName, color = DGold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().weight(1f).testTag("decor_look_castle")) {
            val img = castleImg ?: return@Canvas
            val (src, sz) = DecorAnimArt.cell(castleName, img, ms)
            val dw = size.height * 0.95f * sz.width / sz.height
            val dh = dw * sz.height / sz.width
            val cx = size.width / 2f; val top = size.height - dh
            aura?.let { a ->
                val c = Color(a); val pulse = (ms % 1600L) / 1600f
                drawOval(c.copy(alpha = 0.18f), androidx.compose.ui.geometry.Offset(cx - dw * 0.5f, size.height - dh * 0.28f),
                    androidx.compose.ui.geometry.Size(dw, dh * 0.3f))
                drawOval(c.copy(alpha = 0.85f - 0.35f * pulse), androidx.compose.ui.geometry.Offset(cx - dw * 0.5f, size.height - dh * 0.28f),
                    androidx.compose.ui.geometry.Size(dw, dh * 0.3f), style = androidx.compose.ui.graphics.drawscope.Stroke(3f))
            }
            wingsImg?.let { w ->
                if (Decor.ANIMS.containsKey(wingsName ?: "")) drawAnimatedWings(w, DecorAnimArt.cell(wingsName, w, ms), cx, top, dw, dh, 1f)
                else drawFlappingWings(w, cx, top, dw, dh, (ms % 1600L) / 1600f, 1f)
            }
            drawImage(img, src, sz, androidx.compose.ui.unit.IntOffset((cx - dw / 2).toInt(), top.toInt()),
                androidx.compose.ui.unit.IntSize(dw.toInt(), dh.toInt()), filterQuality = androidx.compose.ui.graphics.FilterQuality.Medium)
        }
        Row(Modifier.padding(top = 10.dp, start = 16.dp, end = 16.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(46.dp)) {
                Box(Modifier.size(46.dp).clip(CircleShape)) { LordAvatar(avatar = empire.avatar, avatarUrl = empire.avatarUrl, size = 46.dp) }
                val art = Decor.frameArt(frameKey)
                if (art != null) AnimatedFrameOverlay(art, 40.dp)
                else frameBrush(frameKey)?.let { b -> Box(Modifier.size(46.dp).border(BorderStroke(4.dp, b), CircleShape)) }
            }
            Spacer(Modifier.size(12.dp))
            val bubbleArt = Decor.bubbleArt(bubbleKey)
            val line = "For the realm!"
            if (bubbleArt != null) Box(Modifier.widthIn(min = 150.dp, max = 240.dp)) {
                val spec = bubbleSpec(bubbleArt)
                AnimatedSliceBubble(bubbleArt, spec, Modifier.matchParentSize())
                Text(line, color = Color(0xFFFFEBD2), fontSize = 15.sp, modifier = Modifier.padding(start = spec.padStart, end = spec.padEnd, top = spec.padTop, bottom = spec.padBottom))
            } else if (bubbleKey == "ADMIN_CROWN") {
                Text(line, color = Color(0xFFFFF4DC), fontSize = 15.sp, modifier = Modifier
                    .background(Brush.verticalGradient(listOf(Color(0xFF6A1818), Color(0xFF3A0C0C))), RoundedCornerShape(12.dp))
                    .border(BorderStroke(2.dp, Color(0xFFF2C14E)), RoundedCornerShape(12.dp)).padding(horizontal = 14.dp, vertical = 10.dp))
            } else {
                Text(line, color = Color(0xFF2A2218), fontSize = 15.sp, modifier = Modifier
                    .background(Color(0xFFEDE3C8), RoundedCornerShape(12.dp))
                    .border(BorderStroke(1.5.dp, Color(0xFF8A6A3A)), RoundedCornerShape(12.dp)).padding(horizontal = 14.dp, vertical = 10.dp))
            }
        }
    }
}

/** Placeholder colours for pieces whose painted art hasn't arrived yet. */
internal fun decorSwatch(key: String): Brush = when (key) {
    "PHANTOM_RIDERS" -> Brush.radialGradient(listOf(Color(0xFF5FE0C8), Color(0xFF0E2A2A)))
    "BANNER_GUARD" -> Brush.radialGradient(listOf(Color(0xFFD94A3A), Color(0xFF2A1210)))
    "BONE_LEGION" -> Brush.radialGradient(listOf(Color(0xFFCFE8E0), Color(0xFF1A2A28)))
    "RISE_CITADEL" -> Brush.radialGradient(listOf(Color(0xFFE8C66A), Color(0xFF2A2214)))
    "OBSIDIAN_BASTION" -> Brush.radialGradient(listOf(Color(0xFFB0281E), Color(0xFF0A0A0C)))
    "FROST_CITADEL" -> Brush.radialGradient(listOf(Color(0xFFCDEBFF), Color(0xFF1A2A3A)))
    "EMBER_WINGS" -> Brush.radialGradient(listOf(Color(0xFFFFA04A), Color(0xFF3A0E08)))
    "SILVER_SERAPH" -> Brush.radialGradient(listOf(Color(0xFFF2F6FF), Color(0xFF3A4458)))
    "ADMIN_CROWN" -> Brush.radialGradient(listOf(Color(0xFFF2C14E), Color(0xFF5A1414)))
    "PLAIN_BUBBLE" -> Brush.radialGradient(listOf(Color(0xFFEDE3C8), Color(0xFF5A5040)))
    "BULL_KEEP", "BULL_WINGS", "BULL_FRAME", "BULL_BUBBLE" -> Brush.radialGradient(listOf(Color(0xFFFF7A2A), Color(0xFF1A0806)))
    "HEART_KEEP", "HEART_WINGS", "HEART_FRAME", "HEART_BUBBLE" -> Brush.radialGradient(listOf(Color(0xFFE8455E), Color(0xFF2A0A10)))
    "ZOMBIE_HORDE" -> Brush.radialGradient(listOf(Color(0xFF8CFF5A), Color(0xFF16200E)))
    "INFERNAL_LEGION" -> Brush.radialGradient(listOf(Color(0xFFFF7A2A), Color(0xFF200804)))
    "ROYAL_VANGUARD" -> Brush.radialGradient(listOf(Color(0xFF6FA0E8), Color(0xFF0E1A2E)))
    "ROYAL_ARMY" -> Brush.radialGradient(listOf(Color(0xFFE8C46F), Color(0xFF0E1A2E)))
    "METEOR_LANDING" -> Brush.radialGradient(listOf(Color(0xFFFFB347), Color(0xFF2A0E04)))
    "ZOMBIE_KEEP", "ZOMBIE_WINGS", "ZOMBIE_FRAME", "ZOMBIE_BUBBLE" -> Brush.radialGradient(listOf(Color(0xFF8CFF5A), Color(0xFF16200E)))
    "OATH_KEEP" -> Brush.radialGradient(listOf(Color(0xFFFFC46A), Color(0xFF2A0E08)))
    "JADE_KEEP", "JADE_WINGS", "JADE_FRAME", "JADE_BUBBLE" -> Brush.radialGradient(listOf(Color(0xFF8FE8D0), Color(0xFF0E2A26)))
    "FAIRY_KEEP", "FAIRY_WINGS", "FAIRY_FRAME", "FAIRY_BUBBLE" -> Brush.radialGradient(listOf(Color(0xFF6FD8A8), Color(0xFF0E2416)))
    else -> Brush.radialGradient(listOf(Color(0xFF5A5A50), Color(0xFF1A1A18)))
}

@Composable
private fun DecorDetails(item: DecorItem, nowMs: Long, onUse: () -> Unit) {
    Column(Modifier.fillMaxWidth().background(DPanel).padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(item.title, color = DGold, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(item.blurb, color = DDim, fontSize = 12.sp)
            }
            if (item.score > 0) Text("Score ${item.score}", color = DGreen, fontSize = 12.sp)
        }
        item.ownText?.let { Text("Own to gain: $it", color = DText, fontSize = 13.sp) }
        item.useTexts.takeIf { it.isNotEmpty() }?.let { Text("Use to gain: ${it.joinToString(", ")}", color = DText, fontSize = 13.sp) }
        if (item.ownText == null && item.useTexts.isEmpty()) Text("Looks only, no bonus.", color = DDim, fontSize = 12.sp)
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
            Text(when {
                !item.owned -> "Get it from: ${item.source}"
                item.untilMs != null -> "Timed: ${formatCountdown((item.untilMs - nowMs).coerceAtLeast(0))} left"
                else -> if (item.isDefault) "Free for every lord" else "Owned forever"
            }, color = if (item.owned) DGreen else DDim, fontSize = 12.sp, modifier = Modifier.weight(1f))
            Button(onClick = onUse, enabled = item.owned && !item.equipped, modifier = Modifier.testTag("decor_use"),
                colors = ButtonDefaults.buttonColors(containerColor = DGold, contentColor = DBg)) {
                Text(if (item.equipped) "In use" else "Use")
            }
        }
    }
}

@Composable
private fun DecorTile(item: DecorItem, selected: Boolean, onClick: () -> Unit) {
    Box(Modifier.aspectRatio(1f).clip(RoundedCornerShape(10.dp)).background(decorSwatch(item.key))
        .border(BorderStroke(if (selected) 2.dp else 1.dp, if (selected) DGold else DLine), RoundedCornerShape(10.dp))
        .clickable(onClick = onClick).testTag("decor_tile_${item.key}")) {
        Box(Modifier.fillMaxSize().alpha(if (item.owned) 1f else 0.4f), contentAlignment = Alignment.Center) {
            if (item.kind == DecorKind.FRAME && Decor.frameArt(item.key) != null) {
                AnimatedDecor(Decor.frameArt(item.key)!!, Modifier.size(70.dp))
            } else if (item.kind == DecorKind.FRAME) {
                Box(Modifier.size(54.dp).border(BorderStroke(6.dp, frameBrush(item.key) ?: Brush.linearGradient(listOf(DGold, DGold))), CircleShape))
            } else Text(item.kind.icon, fontSize = 30.sp)
        }
        Text(item.title, color = DText, fontSize = 10.sp, maxLines = 1, textAlign = TextAlign.Center,
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color(0xB3000000)).padding(vertical = 2.dp))
        when {
            item.equipped -> Text("✓", color = DGreen, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.TopEnd).padding(4.dp))
            !item.owned -> Text("🔒", fontSize = 12.sp, modifier = Modifier.align(Alignment.TopEnd).padding(4.dp))
            item.untilMs != null -> Text("⏳", fontSize = 12.sp, modifier = Modifier.align(Alignment.TopEnd).padding(4.dp))
        }
    }
    Spacer(Modifier.height(0.dp))
}
