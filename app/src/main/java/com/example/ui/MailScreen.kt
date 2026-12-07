package com.example.ui

import androidx.compose.ui.graphics.Brush
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import com.example.R
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.border
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AllianceMessage
import com.example.data.BattleLog
import com.example.data.Mail
import com.example.data.MailFolder
import com.example.data.MailItem
import com.example.data.ScoutReport
import com.example.data.formatCompact
import com.example.data.toEpochMs
import com.example.ui.theme.BasaltSlate
import com.example.ui.theme.CrownGold
import com.example.ui.theme.DarkInkOnGold
import com.example.ui.theme.EmberCrimson
import com.example.ui.theme.EtchedSteel
import com.example.ui.theme.ForgedIron
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.ParchmentIvory
import com.example.ui.theme.RoyalAzure
import com.example.ui.theme.WeatheredAsh

private fun com.google.firebase.Timestamp?.ms(): Long = this?.toDate()?.time ?: 0L

private fun reportFolders() = listOf(MailFolder.WAR, MailFolder.SCOUT, MailFolder.ALLIANCE, MailFolder.DRAGON, MailFolder.HARVEST)

/** Unread counts for the Mail tab's badge on the bottom bar. */
fun mailUnreadTotal(
    ctx: android.content.Context, myUid: String, mail: List<MailItem>, battleLogs: List<BattleLog>,
    scoutReports: List<ScoutReport>, allianceNotices: List<AllianceMessage>
): Int {
    val hidden = Mail.hidden(ctx)
    fun logs(f: MailFolder) = battleLogs.filter { Mail.folderOf(it) == f && it.id !in hidden && Mail.isMine(it, myUid) }.map { it.createdAt.ms() }
    return mail.count { it.isUnreadFor(myUid) } +
        Mail.unseen(logs(MailFolder.WAR), Mail.seenAt(ctx, MailFolder.WAR)) +
        Mail.unseen(logs(MailFolder.DRAGON), Mail.seenAt(ctx, MailFolder.DRAGON)) +
        Mail.unseen(scoutReports.filter { it.scoutId != myUid && it.id !in hidden }.map { it.createdAtMs }, Mail.seenAt(ctx, MailFolder.SCOUT)) +
        Mail.unseen(allianceNotices.filter { Mail.isAllianceNotice(it.messageType) }.map { it.createdAt.ms() }, Mail.seenAt(ctx, MailFolder.ALLIANCE))
}

/**
 * The Mail tab: a parchment page listing every folder with its unread count (Message, Alliance,
 * Battle Report, Scout Report, Events, System, and a Reports section for dragon fights and harvests).
 * Tap a folder to open it; tap a report for the full report.
 */
@Composable
fun MailScreen(
    myUid: String,
    mail: List<MailItem>,
    battleLogs: List<BattleLog>,
    scoutReports: List<ScoutReport>,
    allianceMessages: List<AllianceMessage>,
    inAlliance: Boolean,
    nowEpochMs: Long,
    onRefresh: () -> Unit,
    onOpenScoutReport: (ScoutReport) -> Unit,
    onRead: (MailItem) -> Unit,
    onDelete: (MailItem) -> Unit,
    onClaim: (MailItem) -> Unit = {},
    onSend: (to: String, subject: String, body: String, onSent: () -> Unit) -> Unit,
    composeTo: String? = null,
    onComposeConsumed: () -> Unit = {},
    onClose: () -> Unit = {},
    /** Part 147: open a private chat with the other lord of a letter (their id, the letter's subject). */
    onOpenChat: (String, String) -> Unit = { _, _ -> },
    /** Part 151: your private chats (one per lord), shown first under Messages; tap opens the live thread. */
    directChats: List<com.example.data.ChatRoom> = emptyList(),
    onOpenRoom: (String) -> Unit = {},
    onNewChat: (String) -> Unit = {},
    /** Part 152: share a report to a chat (kind, report id, target, note). */
    onShareReport: (String, String, String, String) -> Unit = { _, _, _, _ -> }
) {
    val ctx = LocalContext.current
    var folderName by rememberSaveable { mutableStateOf<String?>(null) }
    val folder = folderName?.let { n -> MailFolder.entries.firstOrNull { it.name == n } }
    var open by remember { mutableStateOf<MailItem?>(null) }
    var battle by remember { mutableStateOf<BattleLog?>(null) }
    var compose by remember { mutableStateOf<Triple<String, String, String>?>(null) }
    var newChat by remember { mutableStateOf(false) }
    val changes by Mail.changes.collectAsState()
    val hidden = remember(changes) { Mail.hidden(ctx) }
    val starred = remember(changes) { Mail.starred(ctx) }
    // when each report folder was last looked at (the phone remembers; kept in state so counts update)
    val seen = remember { mutableStateMapOf<MailFolder, Long>().apply { MailFolder.entries.forEach { put(it, Mail.seenAt(ctx, it)) } } }

    LaunchedEffect(Unit) { onRefresh() }
    LaunchedEffect(composeTo) {
        if (!composeTo.isNullOrBlank()) { folderName = MailFolder.MESSAGES.name; compose = Triple(composeTo, "", ""); onComposeConsumed() }
    }
    BackHandler(enabled = folder != null) { folderName = null }

    val playerMail = Mail.playerMail(mail)
    val systemMail = Mail.systemMail(mail)
    val eventMail = Mail.eventMail(mail)
    val notices = allianceMessages.filter { Mail.isAllianceNotice(it.messageType) }.sortedByDescending { it.createdAt.ms() }
    // part 105: War reports split into your own battles and your alliance's (the old War tab's list)
    var warAlliance by rememberSaveable { mutableStateOf(false) }
    fun logs(f: MailFolder) = battleLogs.filter {
        Mail.folderOf(it) == f && it.id !in hidden && when (f) {
            MailFolder.WAR -> Mail.isMine(it, myUid) != warAlliance
            MailFolder.HARVEST -> Mail.isMine(it, myUid)   // issue #180: your gathering is your own business
            else -> true
        }
    }
        .sortedWith(compareByDescending<BattleLog> { it.id in starred }.thenByDescending { it.createdAt.ms() })
    val scouts = scoutReports.filter { it.id !in hidden }
        .sortedWith(compareByDescending<ScoutReport> { it.id in starred }.thenByDescending { it.createdAtMs })
    val unread = mapOf(
        MailFolder.MESSAGES to playerMail.count { it.isUnreadFor(myUid) } + directChats.sumOf { it.unread },
        MailFolder.ALLIANCE to Mail.unseen(notices.map { it.createdAt.ms() }, seen[MailFolder.ALLIANCE] ?: 0L),
        MailFolder.WAR to Mail.unseen(logs(MailFolder.WAR).map { it.createdAt.ms() }, seen[MailFolder.WAR] ?: 0L),
        MailFolder.SCOUT to Mail.unseen(scouts.filter { it.scoutId != myUid }.map { it.createdAtMs }, seen[MailFolder.SCOUT] ?: 0L),
        MailFolder.EVENTS to eventMail.count { it.isUnreadFor(myUid) },
        MailFolder.SYSTEM to systemMail.count { it.isUnreadFor(myUid) },
        MailFolder.DRAGON to Mail.unseen(logs(MailFolder.DRAGON).map { it.createdAt.ms() }, seen[MailFolder.DRAGON] ?: 0L),
        MailFolder.HARVEST to Mail.unseen(logs(MailFolder.HARVEST).map { it.createdAt.ms() }, seen[MailFolder.HARVEST] ?: 0L)
    )
    // what was new when this folder was opened: those rows keep their red dot (until tapped) for this visit,
    // even though opening the folder marks it seen for the badge
    val newSince = remember(folder) { folder?.let { seen[it] } ?: 0L }
    val tapped = remember(folder) { mutableStateListOf<String>() }
    fun isNew(id: String, atMs: Long) = atMs > newSince && id !in tapped
    // opening a report folder marks it seen
    LaunchedEffect(folder) {
        if (folder != null && folder in reportFolders()) {
            kotlinx.coroutines.delay(600)
            Mail.markSeen(ctx, folder, nowEpochMs); seen[folder] = nowEpochMs
        }
    }

    if (folder == null) {   // part 137: the painted folder board
        MailBoard(unread, onOpen = { folderName = it.name }, onCompose = { compose = Triple("", "", "") }, onClose = onClose)
    } else
    Column(Modifier.fillMaxSize().background(Color(0xFF14110F))) {
        ReportTitleBar(folder?.label ?: "Mail", onBack = if (folder != null) ({ folderName = null }) else null) {
            IconButton(onClick = { compose = Triple("", "", "") }, modifier = Modifier.testTag("mail_compose")) {
                Icon(Icons.Filled.Edit, "Write a letter", tint = Color(0xFFD9B26A))
            }
        }
        ParchmentPage {
            if (folder == null) {
                // ---- folder list
                LazyColumn(Modifier.fillMaxSize()) {
                    items(MailFolder.entries.filter { it.section == 0 }, key = { it.name }) { f ->
                        FolderRow(f, unread[f] ?: 0) { folderName = f.name }
                    }
                    item {
                        Text("◇ Reports", color = PaperDim, fontSize = 17.sp,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp).background(Color(0x33000000)).padding(horizontal = 12.dp, vertical = 6.dp))
                    }
                    items(MailFolder.entries.filter { it.section == 1 }, key = { it.name }) { f ->
                        FolderRow(f, unread[f] ?: 0) { folderName = f.name }
                    }
                }
            } else {
                // ---- one folder
                LazyColumn(Modifier.fillMaxSize().padding(horizontal = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    item { Spacer(Modifier.height(6.dp)) }
                    when (folder) {
                        MailFolder.MESSAGES, MailFolder.EVENTS, MailFolder.SYSTEM -> {
                            val list = when (folder) { MailFolder.MESSAGES -> playerMail; MailFolder.EVENTS -> eventMail; else -> systemMail }
                            // part 151: private chats first, one row per lord, newest first; tapping opens the live chat
                            if (folder == MailFolder.MESSAGES) {
                                item(key = "dm_head") { DirectHeader(onNew = { newChat = true }) }
                                if (directChats.isEmpty()) item(key = "dm_none") {
                                    Text("No private chats yet. Tap ＋ Chat, or 💬 Chat on a letter or a lord's profile.", color = PaperDim, fontSize = 13.sp,
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp))
                                }
                                items(directChats, key = { "dm_" + it.id }) { r -> DirectRow(r, myUid, nowEpochMs) { onOpenRoom(r.id) } }
                                item(key = "letters_head") {
                                    Text("✉ Letters", color = PaperDim, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp, start = 4.dp))
                                }
                            }
                            if (list.isEmpty()) item { EmptyNote(if (folder == MailFolder.MESSAGES) "No letters yet. Tap ✎ to write to another lord." else "Nothing here yet.") }
                            items(list, key = { it.id }) { m ->
                                val sent = m.sentBy(myUid)
                                PaperListRow(
                                    icon = when { m.giftWaiting -> "🎁"; m.isSystem -> folder.icon; sent -> "📤"; m.isUnreadFor(myUid) -> "✉"; else -> "📭" },
                                    title = if (sent) "To ${m.recipientName}: ${m.subject}" else "${m.senderName}: ${m.subject}",
                                    line = m.body.replace('\n', ' '), time = agoText(m.createdAtMs, nowEpochMs),
                                    bold = m.isUnreadFor(myUid) || m.giftWaiting
                                ) { open = m; onRead(m) }
                            }
                        }
                        MailFolder.ALLIANCE -> {
                            if (!inAlliance) item { EmptyNote("Join an alliance to receive rally calls, aid and alliance news here.") }
                            else if (notices.isEmpty()) item { EmptyNote("No alliance news yet. Chat stays in Chat.") }
                            items(notices, key = { it.id }) { m ->
                                val (icon, title) = when (m.messageType) {
                                    "RALLY" -> "🚩" to "Rally call from ${m.senderName}"
                                    "AID" -> "🤝" to "Aid from ${m.senderName}"
                                    else -> "🛡" to "Alliance notice"
                                }
                                PaperListRow(icon, title, m.body, agoText(m.createdAt.ms(), nowEpochMs), bold = isNew(m.id, m.createdAt.ms()), maxLines = 4, onClick = null)
                            }
                        }
                        MailFolder.SCOUT -> {
                            if (scouts.isEmpty()) item { EmptyNote("No scout reports yet. Tap an enemy castle on the Realm map and choose Scout.") }
                            items(scouts, key = { it.id }) { r ->
                                val incoming = r.targetId == myUid && r.scoutId != myUid
                                PaperListRow(
                                    icon = if (incoming) "👁" else "🔭",
                                    title = (if (r.id in starred) "★ " else "") + if (incoming) "${r.scoutName} scouted you" else "Scouted ${r.targetName}",
                                    line = if (incoming) "They saw intel Lv ${r.intelLevel}" else "Keep Lv ${r.keepLevel} • Power ${formatCompact(r.power)} • X:${r.coordX} Y:${r.coordY}",
                                    time = agoText(r.createdAtMs, nowEpochMs),
                                    bold = incoming && isNew(r.id, r.createdAtMs)
                                ) { tapped += r.id; onOpenScoutReport(r) }
                            }
                        }
                        else -> {
                            if (folder == MailFolder.WAR) item {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(false to "My battles", true to "Alliance").forEach { (ally, label) ->
                                        val on = warAlliance == ally
                                        Text(label, color = if (on) Color(0xFF2A1A0A) else Color(0xFF5A4630), fontWeight = FontWeight.Bold,
                                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                            modifier = Modifier.weight(1f).clip(RoundedCornerShape(8.dp))
                                                .background(if (on) Color(0xFFD9B45A) else Color(0x33D9B45A))
                                                .clickable { warAlliance = ally }.padding(vertical = 8.dp)
                                                .testTag(if (ally) "mail_war_alliance" else "mail_war_mine"))
                                    }
                                }
                            }
                            if (folder == MailFolder.WAR && com.example.BuildConfig.DEBUG) item {
                                // debug builds only (part 110): the tactical report on a 200k layered mage march
                                Text("🧪 Sample battle report (debug)", color = Color(0xFF5A4630), fontWeight = FontWeight.Bold,
                                    modifier = Modifier.fillMaxWidth().clickable {
                                        runCatching { ctx.assets.open("fixtures/layered_mage_march.json").bufferedReader().use { it.readText() } }
                                            .getOrNull()?.let { battle = com.example.data.BattleFixtures.sampleLog(it) }
                                    }.padding(8.dp).testTag("mail_sample_report"))
                            }
                            val list = logs(folder)
                            if (list.isEmpty()) item { EmptyNote(when (folder) {
                                MailFolder.DRAGON -> "No dragon fights yet."
                                MailFolder.HARVEST -> "No harvest expeditions yet."
                                else -> "No battles yet. Raids, rallies and attacks on your walls are reported here."
                            }) }
                            items(list, key = { it.id }) { log ->
                                val won = Mail.iWon(log, myUid)
                                val wyrmHit = log.defenderTag == "WYRM"   // part 116: a strike, not a win or a loss
                                PaperListRow(
                                    icon = if (folder == MailFolder.HARVEST) "🌾" else if (wyrmHit) "🐲" else if (won) "🏆" else "💀",
                                    title = (if (log.id in starred) "★ " else "") + "${log.attackerName} vs ${log.defenderName}",
                                    line = (if (folder == MailFolder.HARVEST) "Harvest" else if (wyrmHit) (if (won) "Slain! ${formatCompact(log.defenderLosses)} damage" else "Strike • ${formatCompact(log.defenderLosses)} damage") else if (won) "Victory" else "Defeat") +
                                        " • losses ${formatCompact(log.troopsLost)}" +
                                        (log.lootFood + log.lootTimber + log.lootStone + log.lootGold).let { if (it > 0) " • plunder ${formatCompact(it)}" else "" },
                                    time = agoText(log.createdAt.ms(), nowEpochMs),
                                    bold = isNew(log.id, log.createdAt.ms()),
                                    titleColor = if (folder == MailFolder.HARVEST) PaperInk else if (won) Color(0xFF2E7A32) else PaperRed
                                ) { tapped += log.id; battle = log }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(10.dp)) }
                }
            }
        }
    }

    if (newChat) NewChatDialog(onOpen = { name -> newChat = false; onNewChat(name) }, onDismiss = { newChat = false })

    open?.let { item ->
        LetterDialog(
            item = item, myUid = myUid, nowEpochMs = nowEpochMs,
            onReply = { open = null; compose = Triple(item.senderName, Mail.replySubject(item.subject), "") },
            onDelete = { open = null; onDelete(item) },
            onDismiss = { open = null },
            onClaim = { onClaim(item); open = item.copy(claimedAt = "now") },
            onChat = { other -> open = null; onOpenChat(other, item.subject) }
        )
    }
    battle?.let { log ->
        BattleReportScreen(
            log = log, myUid = myUid, starred = log.id in starred,
            onStar = { Mail.toggleStar(ctx, log.id) },
            onDelete = { Mail.hide(ctx, log.id); battle = null },
            onDismiss = { battle = null },
            onShare = { t, n -> onShareReport("REPORT", log.id, t, n) }
        )
    }
    compose?.let { (to, subject, body) ->
        ComposeDialog(to, subject, body, onSend = { t, s, b -> onSend(t, s, b, { compose = null }) }, onDismiss = { compose = null })
    }
}

/** Each folder's icon tile and the line under its name (part 137, second look). */
private fun mailTile(f: MailFolder) = when (f) {
    MailFolder.MESSAGES -> R.drawable.mail_tile_message
    MailFolder.ALLIANCE -> R.drawable.mail_tile_alliance
    MailFolder.WAR -> R.drawable.mail_tile_battle
    MailFolder.SCOUT -> R.drawable.mail_tile_scout
    MailFolder.EVENTS -> R.drawable.mail_tile_events
    MailFolder.SYSTEM -> R.drawable.mail_tile_system
    MailFolder.DRAGON -> R.drawable.mail_tile_dragon
    MailFolder.HARVEST -> R.drawable.mail_tile_harvest
}

private fun mailBlurb(f: MailFolder) = when (f) {
    MailFolder.MESSAGES -> "Private messages"
    MailFolder.ALLIANCE -> "Alliance notifications"
    MailFolder.WAR -> "Combat results and losses"
    MailFolder.SCOUT -> "Scouting intelligence"
    MailFolder.EVENTS -> "Event updates and rewards"
    MailFolder.SYSTEM -> "System notices and announcements"
    MailFolder.DRAGON -> "Dragon and wyrm updates"
    MailFolder.HARVEST -> "Resource harvest summaries"
}

private val MailGold = Color(0xFFCFAE6B)

/** The Mail folder list: gold MAIL title, back and write buttons, a row per folder, a hint at the foot. */
@Composable
private fun MailBoard(unread: Map<MailFolder, Int>, onOpen: (MailFolder) -> Unit, onCompose: () -> Unit, onClose: () -> Unit) {
    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF0E1218), Color(0xFF0A0D12), Color(0xFF12151A))))) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)) {
            SquareButton(Modifier.align(Alignment.CenterStart).testTag("mail_close"), onClose) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = MailGold, modifier = Modifier.size(24.dp))
            }
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("MAIL", color = MailGold, fontSize = 28.sp, fontWeight = FontWeight.Bold,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Serif, letterSpacing = 4.sp)
                GoldDivider(200.dp)
            }
            SquareButton(Modifier.align(Alignment.CenterEnd).testTag("mail_compose"), onCompose) {
                Icon(Icons.Filled.Edit, "Write a letter", tint = MailGold, modifier = Modifier.size(22.dp))
            }
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item { Spacer(Modifier.height(4.dp)) }
            items(MailFolder.entries.toList(), key = { it.name }) { f -> CleanFolderRow(f, unread[f] ?: 0) { onOpen(f) } }
            item {
                Column(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    GoldDivider(320.dp)
                    Text("Tap a category to view details", color = Color(0xFF8E8A82), fontSize = 13.sp, modifier = Modifier.padding(top = 10.dp))
                }
            }
        }
    }
}

@Composable
private fun SquareButton(modifier: Modifier, onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(modifier.size(42.dp).border(1.dp, MailGold.copy(alpha = 0.8f)).background(Color(0x66000000)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center) { content() }
}

@Composable
private fun GoldDivider(width: androidx.compose.ui.unit.Dp) {
    Row(Modifier.padding(top = 4.dp).width(width), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f).height(1.dp).background(Brush.horizontalGradient(listOf(Color.Transparent, MailGold))))
        Text(" ◇ ", color = MailGold, fontSize = 10.sp)
        Box(Modifier.weight(1f).height(1.dp).background(Brush.horizontalGradient(listOf(MailGold, Color.Transparent))))
    }
}

@Composable
private fun CleanFolderRow(f: MailFolder, unread: Int, onClick: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(Brush.horizontalGradient(listOf(Color(0xFF15181E), Color(0xFF111419))))
            .border(1.dp, MailGold.copy(alpha = 0.35f), shape).clickable(onClick = onClick).padding(6.dp)
            .testTag("mail_folder_${f.name.lowercase()}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        androidx.compose.foundation.Image(painterResource(mailTile(f)), null, modifier = Modifier.size(64.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(f.label, color = Color(0xFFF0EAE0), fontSize = 19.sp, fontFamily = androidx.compose.ui.text.font.FontFamily.Serif, maxLines = 1)
            Text(mailBlurb(f), color = Color(0xFFA8A49C), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (unread > 0) Box(
            Modifier.padding(end = 6.dp).size(22.dp).clip(CircleShape).background(Color(0xFFD7263D)),
            contentAlignment = Alignment.Center
        ) { Text(if (unread > 99) "99" else "$unread", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
        Text("›", color = MailGold, fontSize = 34.sp, modifier = Modifier.padding(end = 8.dp, bottom = 4.dp))
    }
}

@Composable
private fun FolderRow(f: MailFolder, unread: Int, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).testTag("mail_folder_${f.name.lowercase()}")) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            FolderTile(f.icon, f.tint)
            Spacer(Modifier.width(14.dp))
            Text(f.label, color = PaperInk, fontSize = 20.sp, modifier = Modifier.weight(1f))
            if (unread > 0) Text("$unread", color = PaperInk, fontSize = 20.sp, modifier = Modifier.padding(end = 10.dp))
            Text("›", color = PaperBlue, fontSize = 34.sp, fontWeight = FontWeight.Bold)
        }
        Box(Modifier.fillMaxWidth().padding(horizontal = 14.dp).height(1.dp).background(Color(0x33000000)))
    }
}

/** Unread mail: bright paper, gold edge and a red dot. Read mail: darker paper, faded (so new mail stands out). */
private val PaperUnread = Color(0xFFF7F3EA)
private val PaperRead = Color(0xFFD3CDC2)

@Composable
private fun UnreadDot(modifier: Modifier = Modifier) {
    Box(modifier.size(9.dp).clip(androidx.compose.foundation.shape.CircleShape).background(Color(0xFFD7263D)).testTag("mail_unread_dot"))
}

/** [bold] = unread / new. */
@Composable
private fun PaperListRow(
    icon: String, title: String, line: String, time: String, bold: Boolean, maxLines: Int = 1,
    titleColor: Color = PaperInk, onClick: (() -> Unit)?
) {
    Row(
        Modifier.fillMaxWidth().background(if (bold) PaperUnread else PaperRead, RoundedCornerShape(3.dp))
            .border(BorderStroke(if (bold) 1.5.dp else 1.dp, if (bold) Color(0xFFC4AE84) else Color(0xFFBDB6AA)), RoundedCornerShape(3.dp))
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }.padding(10.dp)
            .alpha(if (bold) 1f else 0.6f).testTag(if (bold) "mail_row_unread" else "mail_row_read"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(icon, fontSize = 24.sp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = titleColor, fontSize = 15.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(line, color = PaperDim, fontSize = 12.sp, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(6.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(time, color = PaperDim, fontSize = 11.sp)
            if (bold) UnreadDot(Modifier.padding(top = 5.dp))
        }
    }
}

/** "Private chats" with a ＋ Chat button (part 151). */
@Composable
private fun DirectHeader(onNew: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 4.dp, top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("💬 Private chats", color = PaperDim, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        Text("＋ Chat", color = Color(0xFF7A5A1E), fontSize = 14.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(Color(0x33C4AE84)).clickable(onClick = onNew)
                .padding(horizontal = 10.dp, vertical = 4.dp).testTag("mail_new_chat"))
    }
}

/** One private chat: the other lord's portrait and frame, tag and name, the last line, when, and unread count. */
@Composable
private fun DirectRow(r: com.example.data.ChatRoom, myUid: String, nowMs: Long, onClick: () -> Unit) {
    val peer = r.members.firstOrNull { it.id != myUid }
    val faces by com.example.data.ChatAvatars.faces.collectAsState()
    LaunchedEffect(peer?.id) { peer?.id?.let { com.example.data.ChatAvatars.ensure(listOf(it)) } }
    val face = peer?.id?.let { faces[it] }
    val avatar = face?.avatar ?: peer?.avatar ?: "crest:1"
    val frameArt = com.example.data.Decor.frameArt(peer?.frame)
    val fresh = r.unread > 0
    Row(Modifier.fillMaxWidth().background(if (fresh) PaperUnread else PaperRead, RoundedCornerShape(3.dp))
        .border(BorderStroke(if (fresh) 1.5.dp else 1.dp, if (fresh) Color(0xFFC4AE84) else Color(0xFFBDB6AA)), RoundedCornerShape(3.dp))
        .clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 8.dp).alpha(if (fresh) 1f else 0.6f).testTag("mail_dm_${r.id}"),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp)) {
            Box(Modifier.size(44.dp).clip(androidx.compose.foundation.shape.CircleShape)) { LordAvatar(avatar = avatar, avatarUrl = face?.url, size = 44.dp) }
            if (frameArt != null) AnimatedFrameOverlay(frameArt, 38.dp)
            else frameBrush(peer?.frame)?.let { b -> Box(Modifier.size(44.dp).border(BorderStroke(3.dp, b), androidx.compose.foundation.shape.CircleShape)) }
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text((peer?.tag?.let { "($it)" } ?: "") + r.name, color = PaperInk, fontSize = 16.sp,
                fontWeight = if (r.unread > 0) FontWeight.Bold else FontWeight.Normal, maxLines = 1)
            Text(r.lastBody ?: "No messages yet", color = PaperDim, fontSize = 13.sp, maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
        Column(horizontalAlignment = Alignment.End) {
            r.lastAt.toEpochMs().takeIf { it > 0 }?.let { Text(agoText(it, nowMs), color = PaperDim, fontSize = 11.sp) }
            if (r.unread > 0) Text("${r.unread}", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 3.dp).background(Color(0xFFC0392B), androidx.compose.foundation.shape.CircleShape)
                    .padding(horizontal = 7.dp, vertical = 1.dp))
        }
    }
}

/** Start a private chat by a lord's name (part 151). */
@Composable
private fun NewChatDialog(onOpen: (String) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = ForgedIron,
        title = { Text("New private chat", color = CrownGold, fontWeight = FontWeight.Bold) },
        text = {
            androidx.compose.material3.OutlinedTextField(name, { name = it.take(28) }, label = { Text("Lord's name") }, singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("mail_new_chat_name"))
        },
        confirmButton = { TextButton(onClick = { onOpen(name.trim()) }, enabled = name.isNotBlank()) { Text("Open chat", color = CrownGold, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = WeatheredAsh) } }
    )
}

@Composable
private fun EmptyNote(text: String) {
    Text(text, color = PaperDim, fontSize = 15.sp, textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(top = 60.dp, start = 20.dp, end = 20.dp))
}

private val reportTime = java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
fun reportStamp(ms: Long): String = if (ms <= 0) "" else java.time.Instant.ofEpochMilli(ms).atZone(java.time.ZoneId.systemDefault()).format(reportTime)

@Composable
private fun LetterDialog(item: MailItem, myUid: String, nowEpochMs: Long, onReply: () -> Unit, onDelete: () -> Unit, onDismiss: () -> Unit,
                         onChat: (String) -> Unit = {}, onClaim: () -> Unit = {}) {
    val canReply = !item.isSystem && !item.sentBy(myUid) && item.senderId != null
    // part 147: the other lord of a player letter, for a private chat
    val chatWith = if (item.kind != "PLAYER") null else if (item.sentBy(myUid)) item.recipientId.ifBlank { null } else item.senderId
    val mine = item.recipientId == myUid
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ForgedIron,
        title = {
            Column {
                Text(item.subject, color = CrownGold, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 19.sp)
                Text((if (item.sentBy(myUid)) "To ${item.recipientName}" else "From ${item.senderName}") + " • " + agoText(item.createdAtMs, nowEpochMs),
                    color = WeatheredAsh, fontSize = 12.sp)
            }
        },
        text = {
            Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState())) {
                Text(item.body, color = ParchmentIvory, fontSize = 15.sp, lineHeight = 21.sp)
                if (item.hasGift) GiftBox(item, mine, onClaim)
            }
        },
        confirmButton = {
            if (canReply) TextButton(onClick = onReply) { Text("Reply", color = CrownGold, fontWeight = FontWeight.Bold) }
            else TextButton(onClick = onDismiss) { Text("Close", color = CrownGold) }
        },
        dismissButton = {
            Row {
                if (chatWith != null) TextButton(onClick = { onChat(chatWith) }, modifier = Modifier.testTag("mail_open_chat")) {
                    Text("💬 Chat", color = CrownGold, fontWeight = FontWeight.Bold)
                }
                if (mine && !item.giftWaiting) TextButton(onClick = onDelete) { Text("Delete", color = EmberCrimson) }
                if (canReply) TextButton(onClick = onDismiss) { Text("Close", color = WeatheredAsh) }
            }
        }
    )
}

@Composable
private fun ComposeDialog(to0: String, subject0: String, body0: String, onSend: (String, String, String) -> Unit, onDismiss: () -> Unit) {
    var to by remember { mutableStateOf(to0) }
    var subject by remember { mutableStateOf(subject0) }
    var body by remember { mutableStateOf(body0) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ForgedIron,
        title = { Text("Write a letter", color = CrownGold, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(to, { if (it.length <= 28) to = it }, label = { Text("To (lord's name)") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("mail_to"))
                OutlinedTextField(subject, { if (it.length <= Mail.SUBJECT_MAX) subject = it }, label = { Text("Subject") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth())
                OutlinedTextField(body, { if (it.length <= Mail.BODY_MAX) body = it }, label = { Text("Message") },
                    minLines = 4, maxLines = 8, modifier = Modifier.fillMaxWidth().testTag("mail_body"))
                Text("${body.length}/${Mail.BODY_MAX}", color = WeatheredAsh, fontSize = 11.sp, modifier = Modifier.align(Alignment.End))
            }
        },
        confirmButton = {
            TextButton(onClick = { onSend(to, subject, body) }, enabled = to.isNotBlank() && body.isNotBlank()) {
                Text("Send", color = if (to.isNotBlank() && body.isNotBlank()) CrownGold else WeatheredAsh, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = WeatheredAsh) } }
    )
}

/** Part 167: the gift a letter carries, with its Claim button. */
@Composable
private fun GiftBox(item: MailItem, mine: Boolean, onClaim: () -> Unit) {
    Column(Modifier.padding(top = 12.dp).fillMaxWidth()
        .background(Color(0xFF2A2216), androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
        .border(androidx.compose.foundation.BorderStroke(1.dp, CrownGold), androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
        .padding(10.dp).testTag("mail_gift"), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text("🎁 Gift", color = CrownGold, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        item.attachments.orEmpty().forEach { g -> Text("• ${g.label}", color = ParchmentIvory, fontSize = 13.sp) }
        if (item.claimedAt != null) Text("✓ Claimed", color = Color(0xFF5FD08A), fontWeight = FontWeight.Bold, fontSize = 13.sp)
        else if (mine) androidx.compose.material3.Button(onClick = onClaim,
            colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = CrownGold, contentColor = Color.Black),
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp).testTag("mail_claim")) { Text("Claim", fontWeight = FontWeight.Bold) }
    }
}
