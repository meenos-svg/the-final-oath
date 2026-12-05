package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.AllianceCitadel
import com.example.data.Army
import com.example.data.CitadelBuilding
import com.example.data.CitadelJob
import com.example.data.CitadelKind
import com.example.data.CitadelState
import com.example.data.CitadelUpgrade
import com.example.data.Loot
import com.example.data.PlayerEmpire
import com.example.data.formatCompact
import com.example.data.formatCountdown
import kotlin.math.roundToInt

private val CBg = Color(0xFF0E0A07)
private val CPanel = Color(0xFF1A130C)
private val CLine = Color(0xFF4A3920)
private val CGold = Color(0xFFD4AF37)
private val CText = Color(0xFFEDE3CF)
private val CDim = Color(0xFFA79C88)
private val CGreen = Color(0xFF5BE38F)
private val CRed = Color(0xFFE0614F)

/** Where each building stands on the estate art (fractions of the square map): centre x, bottom y, width. */
internal data class EstateSpot(val cx: Float, val bottom: Float, val w: Float, val art: Int)

internal fun estateSpot(kind: CitadelKind): EstateSpot = when (kind) {
    CitadelKind.GRANARY -> EstateSpot(0.703f, 0.877f, 0.27f, R.drawable.acit_granary)
    CitadelKind.QUARRY -> EstateSpot(0.273f, 0.842f, 0.27f, R.drawable.acit_quarry)
    CitadelKind.MINT -> EstateSpot(0.341f, 0.590f, 0.213f, R.drawable.acit_mint)
    CitadelKind.LUMBER -> EstateSpot(0.764f, 0.643f, 0.199f, R.drawable.acit_lumber)
    CitadelKind.DRILL -> EstateSpot(0.511f, 0.511f, 0.213f, R.drawable.acit_drill)
    CitadelKind.SCOUTS -> EstateSpot(0.146f, 0.700f, 0.135f, R.drawable.acit_scouts)
}

private val Grey = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

@Composable
fun AllianceCitadelScreen(
    state: CitadelState?,
    empire: PlayerEmpire,
    nowMs: Long,
    onLoad: () -> Unit,
    onStartJob: (CitadelKind, Int, Army) -> Unit,
    onRecall: (String) -> Unit,
    onCollect: (String) -> Unit,
    onQueue: (String) -> Unit,
    onStartUpgrade: (String) -> Unit,
    onCancelUpgrade: (String) -> Unit,
    onSetPreferred: (CitadelKind?) -> Unit,
    onDismiss: () -> Unit
) {
    LaunchedEffect(Unit) { onLoad() }
    // a job or upgrade that just finished: reload so its result shows
    val due = state != null && (state.running.any { it.endsMs <= nowMs } || (state.building?.finishesMs ?: Long.MAX_VALUE) <= nowMs)
    LaunchedEffect(due) { if (due) onLoad() }

    var openBuilding by remember { mutableStateOf<CitadelKind?>(null) }
    var sheet by remember { mutableStateOf<String?>(null) }   // JOBS, TREASURY, UPGRADES

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(Modifier.fillMaxSize().background(CBg).statusBarsPadding().navigationBarsPadding().testTag("alliance_citadel_screen")) {
            ReportTitleBar("Alliance Citadel", onBack = onDismiss)
            if (state == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Opening the gates…", color = CDim) }
                return@Column
            }
            if (!state.hasStronghold) {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text("Your alliance has no stronghold yet. The leader founds one on the realm map; the citadel opens inside it.",
                        color = CDim, textAlign = TextAlign.Center)
                }
                return@Column
            }
            CitadelHeader(state)
            Box(Modifier.weight(1f).fillMaxWidth()) {
                EstateMap(state, onBuilding = { openBuilding = it }, onKeep = { sheet = "UPGRADES" })
                state.building?.let { u ->
                    Text("🔨 ${AllianceCitadel.targetName(u.target)} → Lv ${u.toLevel} · ${formatCountdown(((u.finishesMs ?: nowMs) - nowMs).coerceAtLeast(0))}",
                        color = CText, fontSize = 12.sp, modifier = Modifier.align(Alignment.TopStart).padding(8.dp)
                            .background(Color(0xD90E0A07), RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 4.dp))
                }
                if (state.underSiege) Text("⚔ Under siege: no new jobs", color = CRed, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.TopEnd).padding(8.dp).background(Color(0xD90E0A07), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp))
                Text("Drag to walk the streets · pinch to zoom", color = CText, fontSize = 11.sp,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(6.dp).background(Color(0xD10E0A07), RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 3.dp))
            }
            MyJobsStrip(state, nowMs, onRecall = onRecall)
            Row(Modifier.fillMaxWidth().background(CPanel).padding(horizontal = 10.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("JOBS" to "Jobs", "TREASURY" to "Treasury", "UPGRADES" to "Upgrades").forEach { (k, label) ->
                    OutlinedButton(onClick = { sheet = k }, modifier = Modifier.weight(1f).testTag("citadel_btn_$k"),
                        border = BorderStroke(1.dp, Color(0xFF5A4626))) {
                        Text(label + if (k == "UPGRADES" && state.upgrades.isNotEmpty()) " (${state.upgrades.size})" else "", color = CText, fontSize = 12.sp, maxLines = 1)
                    }
                }
            }
        }

        openBuilding?.let { k ->
            state?.building(k)?.let { b ->
                CitadelBuildingSheet(state, b, empire, onDismiss = { openBuilding = null },
                    onSend = { hours, army -> onStartJob(k, hours, army); openBuilding = null },
                    onQueue = { onQueue(k.key) }, onSetPreferred = onSetPreferred)
            }
        }
        when (sheet) {
            "JOBS" -> CitadelSheet("Jobs", onDismiss = { sheet = null }) {
                JobsList(state ?: return@CitadelSheet, onOpen = { sheet = null; openBuilding = it })
            }
            "TREASURY" -> CitadelSheet("Alliance Treasury", onDismiss = { sheet = null }) { TreasuryPanel(state ?: return@CitadelSheet) }
            "UPGRADES" -> CitadelSheet("Pending Upgrades", onDismiss = { sheet = null }) {
                UpgradesPanel(state ?: return@CitadelSheet, nowMs, onQueue, onStartUpgrade, onCancelUpgrade)
            }
        }
        state?.finished?.firstOrNull()?.let { j -> JobDoneDialog(j, onCollect = { onCollect(j.id) }) }
    }
}

@Composable
private fun CitadelHeader(s: CitadelState) {
    Column(Modifier.fillMaxWidth().background(CPanel).padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Stronghold Lv ${s.level}", color = CGold, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text("🦪 ${formatCompact(s.pearls)} Pearls", color = CText, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.testTag("citadel_pearls"))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            AllianceCitadel.RESOURCES.forEach { r ->
                Column(Modifier.weight(1f).background(Color(0xFF241A0F), RoundedCornerShape(8.dp)).padding(horizontal = 6.dp, vertical = 4.dp)) {
                    Text("${AllianceCitadel.resIcon(r)} ${AllianceCitadel.resName(r)}", color = CDim, fontSize = 10.sp, maxLines = 1)
                    Text(formatCompact(s.treasury[r] ?: 0L), color = CText, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/** The estate art you drag around, with the citadel buildings standing on it. */
@Composable
private fun EstateMap(s: CitadelState, onBuilding: (CitadelKind) -> Unit, onKeep: () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize().clip(RoundedCornerShape(0.dp))) {
        val density = LocalDensity.current
        val wPx = with(density) { maxWidth.toPx() }
        val hPx = with(density) { maxHeight.toPx() }
        val basePx = maxOf(wPx, hPx)
        val base: Dp = with(density) { basePx.toDp() }
        var scale by remember { mutableFloatStateOf(1f) }
        var offset by remember(basePx) { mutableStateOf(Offset((wPx - basePx) / 2f, (hPx - basePx) / 2f)) }
        fun clamp(o: Offset, sc: Float): Offset {
            val size = basePx * sc
            return Offset(o.x.coerceIn(minOf(0f, wPx - size), 0f), o.y.coerceIn(minOf(0f, hPx - size), 0f))
        }
        Box(
            Modifier.fillMaxSize().pointerInput(basePx) {
                detectTransformGestures { centroid, pan, zoom, _ ->
                    val ns = (scale * zoom).coerceIn(1f, 2.2f)
                    val k = ns / scale
                    offset = clamp(Offset(centroid.x - (centroid.x - offset.x) * k, centroid.y - (centroid.y - offset.y) * k) + pan, ns)
                    scale = ns
                }
            }
        ) {
            Box(
                Modifier.wrapContentSize(Alignment.TopStart, unbounded = true).requiredSize(base)
                    .graphicsLayer {
                        transformOrigin = TransformOrigin(0f, 0f)
                        scaleX = scale; scaleY = scale
                        translationX = offset.x; translationY = offset.y
                    }
            ) {
                Image(painterResource(R.drawable.acit_estate), "The alliance citadel courtyard", contentScale = ContentScale.FillBounds,
                    modifier = Modifier.fillMaxSize())
                // painted keep gate and treasury hall
                MapTag("🏰 Stronghold Lv ${s.level}", null, base * 0.497f, base * 0.20f, "citadel_keep", onKeep)
                s.buildings.forEach { b -> EstateBuilding(b, s, base, onClick = { onBuilding(b.kind) }) }
            }
        }
    }
}

@Composable
private fun EstateBuilding(b: CitadelBuilding, s: CitadelState, base: Dp, onClick: () -> Unit) {
    val spot = estateSpot(b.kind)
    val painter = painterResource(spot.art)
    val aspect = painter.intrinsicSize.let { if (it.width > 0f && it.height > 0f) it.height / it.width else 0.85f }
    val w = base * spot.w
    val h = w * aspect
    val left = base * spot.cx - w / 2
    val top = base * spot.bottom - h
    Image(painter, b.kind.title, contentScale = ContentScale.Fit,
        colorFilter = if (b.open) null else Grey, alpha = if (b.open) 1f else 0.6f,
        modifier = Modifier.offset(left, top).size(w, h).clickable(onClick = onClick).testTag("citadel_bld_${b.kind.key}"))
    val sub = when {
        !b.open -> "🔒 Opens at Lv ${b.unlock}"
        s.preferred == b.kind -> "★ Treasury needs this"
        b.workers > 0 -> "${b.workers} working"
        else -> null
    }
    MapTag("${b.kind.title}${if (b.open) " ${b.level}" else ""}", sub, base * spot.cx, top + h * 0.15f, "citadel_tag_${b.kind.key}", onClick,
        glow = s.preferred == b.kind)
}

@Composable
private fun MapTag(title: String, sub: String?, cx: Dp, top: Dp, tag: String, onClick: () -> Unit, glow: Boolean = false) {
    val width = 128.dp
    Column(
        Modifier.offset(cx - width / 2, top).width(width).clickable(onClick = onClick).testTag(tag),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(title, color = CText, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1,
            modifier = Modifier.background(Color(0xD10E0A07), RoundedCornerShape(6.dp))
                .then(if (glow) Modifier.border(BorderStroke(1.dp, CGold), RoundedCornerShape(6.dp)) else Modifier)
                .padding(horizontal = 6.dp, vertical = 1.dp))
        if (sub != null) Text(sub, color = if (glow) CGold else CGreen, fontSize = 10.sp, maxLines = 1,
            modifier = Modifier.padding(top = 2.dp).background(Color(0xD10E0A07), RoundedCornerShape(6.dp)).padding(horizontal = 5.dp))
    }
}

@Composable
private fun MyJobsStrip(s: CitadelState, nowMs: Long, onRecall: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().background(CPanel).border(BorderStroke(1.dp, CLine)).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("MY JOBS ${s.running.size} / ${s.jobSlots} · Pearls today ${s.pearlsToday} / ${s.pearlsCap}", color = CDim, fontSize = 10.sp,
            fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp)
        if (s.running.isEmpty()) {
            Text(s.canWorkAtMs?.let { "You can work here in ${formatCountdown((it - nowMs).coerceAtLeast(0))} (new members wait 24 h)." }
                ?: "Tap a building to send troops to work.", color = CText, fontSize = 12.sp)
        }
        s.running.forEach { j ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${j.kind.icon} ${j.kind.title} · ${j.hours} h", color = CText, fontSize = 12.sp, modifier = Modifier.weight(1f))
                Text(formatCountdown((j.endsMs - nowMs).coerceAtLeast(0)), color = CGreen, fontSize = 12.sp)
                TextButton(onClick = { onRecall(j.id) }, modifier = Modifier.testTag("citadel_recall")) { Text("Recall", color = CDim, fontSize = 11.sp) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CitadelSheet(title: String, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = CPanel) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, color = CGold, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            content()
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun PayLine(pay: com.example.data.CitadelPay, kind: CitadelKind) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        if (kind.res != null && kind.res != "xp") Text("Treasury +${formatCompact(pay.amount)} ${AllianceCitadel.resName(kind.res)}", color = CText, fontSize = 13.sp)
        if (kind.res == "xp") Text("You +${formatCompact(pay.amount)} Lord XP", color = CText, fontSize = 13.sp)
        Text("You +${pay.pearls} Pearls${if (pay.box > 0) " and a ${AllianceCitadel.boxName(pay.box)}" else ""}", color = CGreen, fontSize = 13.sp)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CitadelBuildingSheet(
    s: CitadelState, b: CitadelBuilding, empire: PlayerEmpire, onDismiss: () -> Unit,
    onSend: (Int, Army) -> Unit, onQueue: () -> Unit, onSetPreferred: (CitadelKind?) -> Unit
) {
    val home = remember(empire) { Army.of(empire) }
    var hours by remember { mutableStateOf(8) }
    var army by remember(b.kind) { mutableStateOf(AllianceCitadel.fillTo(home, b.powerCap)) }
    val share = AllianceCitadel.share(army.power, b.powerCap)
    CitadelSheet("${b.kind.icon} ${b.kind.title}${if (b.open) " · Lv ${b.level}" else ""}", onDismiss) {
        Text(b.kind.blurb, color = CDim, fontSize = 13.sp)
        if (!b.open) {
            Text("Opens when the stronghold reaches level ${b.unlock}.", color = CText, fontSize = 14.sp)
            return@CitadelSheet
        }
        Text("Buff now: +${b.buffPct}% for every member · ${b.workers} / 20 working", color = CText, fontSize = 13.sp)
        Text("Job length", color = CDim, fontSize = 12.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AllianceCitadel.HOURS.forEach { h ->
                val on = h == hours
                OutlinedButton(onClick = { hours = h }, modifier = Modifier.weight(1f).testTag("citadel_hours_$h"),
                    border = BorderStroke(1.dp, if (on) CGold else Color(0xFF5A4626)),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = if (on) Color(0xFF2A1F12) else Color.Transparent)) {
                    Text("$h h", color = if (on) CGold else CText)
                }
            }
        }
        Text(when (hours) { 1 -> "Wooden box"; 4 -> "Iron box · pays ×1.15 per hour"; else -> "Gold box · pays ×1.35 per hour" }, color = CDim, fontSize = 12.sp)
        ArmyPicker(home = home, army = army, onChange = { army = it }, accent = CGold)
        Text("Troops fill ${(share * 100).roundToInt()}% of the job (full at ${formatCompact(b.powerCap)} power)", color = CDim, fontSize = 12.sp)
        LinearProgressIndicator(progress = { share.toFloat() }, modifier = Modifier.fillMaxWidth(), color = CGold, trackColor = Color(0xFF2A1F12))
        b.pay[hours]?.let { PayLine(AllianceCitadel.scaled(it, share), b.kind) }
        val blocker = when {
            s.underSiege -> "The stronghold is under siege."
            s.canWorkAtMs != null -> "New members wait 24 hours before their first job."
            s.freeSlots <= 0 -> "All ${s.jobSlots} of your job slots are busy."
            b.workers >= 20 -> "This building is full (20 workers)."
            army.power <= 0 -> "Pick some troops to send."
            else -> null
        }
        if (blocker != null) Text(blocker, color = CRed, fontSize = 12.sp)
        Button(onClick = { onSend(hours, army) }, enabled = blocker == null, modifier = Modifier.fillMaxWidth().testTag("citadel_send"),
            colors = ButtonDefaults.buttonColors(containerColor = CGold, contentColor = CBg)) { Text("Send troops to work") }
        if (s.isOfficer) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { onSetPreferred(if (s.preferred == b.kind) null else b.kind) }, modifier = Modifier.weight(1f),
                    border = BorderStroke(1.dp, Color(0xFF5A4626))) {
                    Text(if (s.preferred == b.kind) "Clear ★ marker" else "★ Treasury needs this", color = CText, fontSize = 12.sp)
                }
                if (b.level < 5) OutlinedButton(onClick = onQueue, modifier = Modifier.weight(1f).testTag("citadel_queue_bld"),
                    border = BorderStroke(1.dp, Color(0xFF5A4626))) {
                    Text("Queue Lv ${b.level + 1}", color = CText, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun JobsList(s: CitadelState, onOpen: (CitadelKind) -> Unit) {
    Text("Your share fills the Treasury for the next upgrade. Pearls and boxes are yours.", color = CDim, fontSize = 12.sp)
    s.buildings.sortedByDescending { it.kind == s.preferred }.forEach { b ->
        Row(Modifier.fillMaxWidth().background(Color(0xFF241A0F), RoundedCornerShape(10.dp))
            .border(BorderStroke(1.dp, if (b.kind == s.preferred) CGold else CLine), RoundedCornerShape(10.dp))
            .clickable { onOpen(b.kind) }.padding(10.dp).testTag("citadel_job_card_${b.kind.key}"), verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(estateSpot(b.kind).art), null, colorFilter = if (b.open) null else Grey, modifier = Modifier.size(52.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("${b.kind.title}${if (b.open) " · Lv ${b.level}" else ""}", color = CText, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                if (!b.open) Text("🔒 Opens at stronghold Lv ${b.unlock}", color = CDim, fontSize = 12.sp)
                else b.pay[8]?.let { p ->
                    Text(buildString {
                        append("8 h, full troops: ")
                        if (b.kind.res != null) append("${formatCompact(p.amount)} ${AllianceCitadel.resName(b.kind.res)} · ")
                        append("${p.pearls} Pearls")
                    }, color = CDim, fontSize = 12.sp)
                }
                if (b.kind == s.preferred) Text("★ Treasury needs this", color = CGold, fontSize = 11.sp)
            }
            Text("${b.workers}/20", color = CDim, fontSize = 11.sp)
        }
    }
}

@Composable
private fun TreasuryPanel(s: CitadelState) {
    Text("Everything made in the citadel lands here and pays for stronghold and building upgrades. Every spend is posted in alliance chat.",
        color = CDim, fontSize = 12.sp)
    AllianceCitadel.RESOURCES.forEach { r ->
        Row { Text("${AllianceCitadel.resIcon(r)} ${AllianceCitadel.resName(r)}", color = CText, modifier = Modifier.weight(1f))
            Text(formatCompact(s.treasury[r] ?: 0L), color = CText, fontWeight = FontWeight.Bold) }
    }
    Text("TOP WORKERS THIS WEEK", color = CDim, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    val total = s.topWorkers.sumOf { it.total }.coerceAtLeast(1L)
    if (s.topWorkers.isEmpty()) Text("No finished jobs yet this week.", color = CDim, fontSize = 12.sp)
    s.topWorkers.forEach { w ->
        Row { Text(w.name, color = CText, modifier = Modifier.weight(1f), fontSize = 13.sp)
            Text("${formatCompact(w.total)} · ${(w.total * 100 / total)}%", color = CGreen, fontSize = 13.sp) }
    }
    if (s.activity.isNotEmpty()) {
        Text("IN THE CITADEL", color = CDim, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        s.activity.forEach { a -> Text("${a.name} started ${a.hours} h at the ${a.kind?.title ?: "citadel"}", color = CText, fontSize = 12.sp) }
    }
}

@Composable
private fun UpgradesPanel(s: CitadelState, nowMs: Long, onQueue: (String) -> Unit, onStart: (String) -> Unit, onCancel: (String) -> Unit) {
    Text("Officers queue upgrades; one builds at a time, paid from the Treasury. Everyone sees what is still needed.", color = CDim, fontSize = 12.sp)
    if (s.upgrades.isEmpty()) Text("Nothing queued.", color = CText, fontSize = 13.sp)
    s.upgrades.forEach { u -> UpgradeCard(s, u, nowMs, onStart, onCancel) }
    if (s.isOfficer) {
        val queued = s.upgrades.map { it.target }.toSet()
        if (s.level < s.maxLevel && "STRONGHOLD" !in queued) {
            val cost = AllianceCitadel.strongholdCost(s.level + 1)
            OutlinedButton(onClick = { onQueue("STRONGHOLD") }, modifier = Modifier.fillMaxWidth().testTag("citadel_queue_sh"),
                border = BorderStroke(1.dp, CGold)) {
                Text("Queue Stronghold Lv ${s.level + 1} · ${costText(cost)}", color = CGold, fontSize = 12.sp)
            }
        }
        Text("Building upgrades are queued from each building.", color = CDim, fontSize = 11.sp)
    }
}

@Composable
private fun UpgradeCard(s: CitadelState, u: CitadelUpgrade, nowMs: Long, onStart: (String) -> Unit, onCancel: (String) -> Unit) {
    val building = u.status == "BUILDING"
    Column(Modifier.fillMaxWidth().background(Color(0xFF241A0F), RoundedCornerShape(10.dp))
        .border(BorderStroke(1.dp, if (building) CGreen else CLine), RoundedCornerShape(10.dp)).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("${AllianceCitadel.targetName(u.target)} → Lv ${u.toLevel}", color = CText, fontWeight = FontWeight.Bold)
        Text("Queued by ${u.by.ifBlank { "an officer" }} · builds in ${AllianceCitadel.buildHours(u.target, u.toLevel)} h", color = CDim, fontSize = 11.sp)
        if (building) {
            Text("🔨 Building · ${formatCountdown(((u.finishesMs ?: nowMs) - nowMs).coerceAtLeast(0))} left", color = CGreen, fontSize = 13.sp)
        } else {
            val p = AllianceCitadel.progress(u.cost, s.treasury)
            LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth(), color = CGold, trackColor = Color(0xFF2A1F12))
            Text("Cost ${costText(u.cost)}", color = CDim, fontSize = 12.sp)
            val miss = AllianceCitadel.missing(u.cost, s.treasury)
            Text(if (miss.isEmpty()) "The Treasury can pay for this." else "Still needs ${costText(miss)}",
                color = if (miss.isEmpty()) CGreen else CText, fontSize = 12.sp)
            if (s.isOfficer) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { onStart(u.id) }, enabled = miss.isEmpty() && s.building == null, modifier = Modifier.weight(1f).testTag("citadel_start_up"),
                    colors = ButtonDefaults.buttonColors(containerColor = CGold, contentColor = CBg)) { Text("Start", fontSize = 12.sp) }
                OutlinedButton(onClick = { onCancel(u.id) }, modifier = Modifier.weight(1f), border = BorderStroke(1.dp, Color(0xFF5A4626))) {
                    Text("Remove", color = CText, fontSize = 12.sp)
                }
            }
        }
    }
}

private fun costText(cost: Map<String, Long>): String =
    cost.entries.joinToString(", ") { "${formatCompact(it.value)} ${AllianceCitadel.resName(it.key)}" }

@Composable
private fun JobDoneDialog(j: CitadelJob, onCollect: () -> Unit) {
    val r = j.reward
    AlertDialog(
        onDismissRequest = onCollect,
        containerColor = CPanel,
        title = { Text("${j.kind.icon} ${j.kind.title} job ${if (j.worked >= 1.0) "done" else "ended early"}", color = CGold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                j.treasury.forEach { (k, v) -> Text("Treasury +${formatCompact(v)} ${AllianceCitadel.resName(k)}", color = CText) }
                if (r != null) {
                    if (r.xp > 0) Text("+${formatCompact(r.xp)} Lord XP", color = CText)
                    Text("+${r.pearls} Pearls${if (r.firstBonus) " (first-job bonus included)" else ""}", color = CGreen)
                    if (r.capped) Text("Daily Pearl limit reached; the rest was not paid.", color = CDim, fontSize = 12.sp)
                    if (r.box > 0) {
                        Text("${r.boxName}:", color = CText, fontWeight = FontWeight.Bold)
                        r.items.forEach { d -> Text("${Loot.icon(d.item)} ${d.label} ×${formatCompact(d.qty)}", color = CText, fontSize = 13.sp) }
                    }
                }
                Text("Your troops are home.", color = CDim, fontSize = 12.sp)
            }
        },
        confirmButton = { TextButton(onClick = onCollect, modifier = Modifier.testTag("citadel_collect")) { Text("Collect", color = CGold) } }
    )
}
