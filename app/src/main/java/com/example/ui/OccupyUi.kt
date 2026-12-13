package com.example.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.testTag
import kotlinx.coroutines.launch
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.Alliance
import com.example.data.Army
import com.example.data.GameCatalog
import com.example.data.PlayerEmpire
import com.example.data.Research
import com.example.data.ResearchType
import com.example.data.WorldMarch
import com.example.data.formatCompact
import com.example.ui.theme.CrownGold
import com.example.ui.theme.ForgedIron
import com.example.ui.theme.WeatheredAsh

/** The Dispatch screen for a march to one square (occupy, attack a held square, banner sites). Split out of RealmMapScreen. */
@Composable
fun MarchToSpot(empire: PlayerEmpire, alliance: Alliance?, name: String, line: String, x: Long, y: Long,
                onSend: (Army) -> Unit, onDismiss: () -> Unit) {
    DispatchScreen(
        empire = empire, targetName = name, targetLine = line, targetAvatar = null, gather = false,
        travelMs = GameCatalog.marchDurationMs(empire.coordX, empire.coordY, x, y, alliance, Research.bonusPct(empire, ResearchType.CARTOGRAPHY)),
        onDispatch = onSend, onDismiss = onDismiss)
}

/** part 189: the ring on a held square: Recall (yours), Attack (enemies), their profile, bookmark and share. */
@Composable
fun HeldSquareRing(m: WorldMarch, empire: PlayerEmpire, center: Offset, visiting: Boolean,
                   onRecall: () -> Unit, onAttack: () -> Unit, onInfo: () -> Unit,
                   onBookmark: (enemy: Boolean) -> Unit, onShare: () -> Unit, onDismiss: () -> Unit) {
    val mine = m.ownerUid == empire.userId
    val ally = !mine && empire.allianceId.isNotBlank() && m.allianceId == empire.allianceId
    val actions = buildList {
        if (mine) add(RingAction("↩", "Recall", "ring_recall_hold", onRecall))
        else if (!ally && !visiting) add(RingAction("⚔", "Attack", "ring_attack_hold", onAttack))
        if (!mine) add(RingAction("🪪", "User Info", "ring_info_hold", onInfo))
    }
    CastleRing(
        center = center,
        title = "🚩 Held by ${if (mine) "you" else m.ownerName} • ${formatCompact(m.troopPower)} power",
        coords = "X: ${m.toX}, Y: ${m.toY}",
        actions = actions,
        onDismiss = onDismiss,
        onBookmark = { onBookmark(!mine && !ally) },
        onShare = onShare
    )
}

/** "Build at X Y": stronghold, banner or mine. Split out of RealmMapScreen. */
@Composable
fun BuildSpotDialog(bx: Long, by: Long, canFound: Boolean, canBanner: Boolean, onStronghold: () -> Unit, onBanner: () -> Unit, onDismiss: () -> Unit,
                    canMove: Boolean = false, onMove: () -> Unit = {}) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ForgedIron,
        title = { Text("Alliance Territory", color = CrownGold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Build at X:$bx Y:$by", color = WeatheredAsh, fontSize = 13.sp)
                if (canFound) BuildChoice("🏰", "Alliance Stronghold", "Your alliance's centre. Claims the land around it.", "build_stronghold", onStronghold)
                if (canMove) BuildChoice("🏰", "Move Stronghold here", "Leader only. 50K Food, Wood, Stone + 25K Gold from the Treasury; then 7 days before it can move again.",
                    "build_move_stronghold", onMove)
                if (canBanner) BuildChoice("🚩", "Banner", "Extends alliance territory. Must touch your land.", "build_banner", onBanner)
                if (canBanner) BuildChoice("⛏", "Alliance Mine", "A resource mine inside your territory.", "build_mine", onBanner)
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close", color = WeatheredAsh) } }
    )
}

/** part 152 / 189: the map ring's share, bookmark and occupy state, kept out of RealmMapScreen's own body. */
class MapRingState {
    /** "📣 Share" of a spot: x, y, label */
    var shareSpot by androidx.compose.runtime.mutableStateOf<Triple<Long, Long, String>?>(null)
    /** Occupy an open square */
    var occupySpot by androidx.compose.runtime.mutableStateOf<Pair<Long, Long>?>(null)
    /** The ring on a held square, and attacking one */
    var heldRing by androidx.compose.runtime.mutableStateOf<WorldMarch?>(null)
    var attackHeld by androidx.compose.runtime.mutableStateOf<WorldMarch?>(null)
    /** Part 243: the name tag of a marching army someone tapped */
    var marchTag by androidx.compose.runtime.mutableStateOf<WorldMarch?>(null)
    /** The bookmark book, and "📖 bookmark this spot" (spot, (suggested name, enemy?)) */
    var bookmarksOpen by androidx.compose.runtime.mutableStateOf(false)
    var bookmarkAdd by androidx.compose.runtime.mutableStateOf<Pair<Pair<Long, Long>, Pair<String, Boolean>>?>(null)
    var bookmarkTick by androidx.compose.runtime.mutableIntStateOf(0)
    /** part 194: "Move the stronghold here?" */
    var moveSpot by androidx.compose.runtime.mutableStateOf<Pair<Long, Long>?>(null)
}

/** part 194: confirm moving the alliance stronghold to a spot. */
@Composable
fun MoveStrongholdDialog(ui: MapRingState, onMove: (Long, Long) -> Unit) {
    val (mx, my) = ui.moveSpot ?: return
    AlertDialog(
        onDismissRequest = { ui.moveSpot = null },
        containerColor = ForgedIron,
        title = { Text("🏰 Move the stronghold to X:$mx Y:$my?", color = CrownGold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Costs 50K Food, 50K Wood, 50K Stone and 25K Gold from the Alliance Treasury.", color = WeatheredAsh, fontSize = 13.sp)
                Text("• Its garrison goes home; send troops to the new spot.", color = WeatheredAsh, fontSize = 13.sp)
                Text("• Banners stay. Any no longer linked to your land are cut off until new land reaches them.", color = WeatheredAsh, fontSize = 13.sp)
                Text("• It can't move again for 7 days, or while it's under attack.", color = WeatheredAsh, fontSize = 13.sp)
            }
        },
        confirmButton = { TextButton(onClick = { ui.moveSpot = null; onMove(mx, my) }, modifier = androidx.compose.ui.Modifier.testTag("move_stronghold_yes")) {
            Text("Move it", color = CrownGold) } },
        dismissButton = { TextButton(onClick = { ui.moveSpot = null }) { Text("Cancel", color = WeatheredAsh) } }
    )
}

/** The bookmark book, the add-bookmark box and the share-to-chat box for the map ring. */
@Composable
fun MapRingLayer(ui: MapRingState, realmId: String, onGo: (com.example.data.MapBookmark) -> Unit, onNotice: (String) -> Unit,
                 onShareSpot: (Long, Long, String, String, String) -> Unit) {
    val repo = androidx.compose.runtime.remember { com.example.data.BookmarkRepository() }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val bookmarks by androidx.compose.runtime.produceState<List<com.example.data.MapBookmark>?>(null, ui.bookmarkTick, ui.bookmarksOpen) {
        if (ui.bookmarksOpen || ui.bookmarkTick > 0) value = repo.list().getOrNull() ?: value
    }
    if (ui.bookmarksOpen) BookmarksScreen(bookmarks.orEmpty(), loading = bookmarks == null,
        onGo = { b -> ui.bookmarksOpen = false; onGo(b) },
        onRemove = { b -> scope.launch { repo.remove(b.id); ui.bookmarkTick++ } },
        onDismiss = { ui.bookmarksOpen = false })
    ui.bookmarkAdd?.let { (spot, hint) ->
        AddBookmarkDialog(spot.first, spot.second, hint.first, hint.second,
            onSave = { name, friendly ->
                ui.bookmarkAdd = null
                scope.launch {
                    repo.add(realmId, name, spot.first, spot.second, friendly)
                        .onSuccess { onNotice("📖 Bookmarked ${com.example.data.Bookmarks.cleanName(name)}"); ui.bookmarkTick++ }
                        .onFailure { onNotice(it.localizedMessage ?: "Couldn't save the bookmark.") }
                }
            },
            onDismiss = { ui.bookmarkAdd = null })
    }
    ui.shareSpot?.let { (sx, sy, label) ->
        ShareToChatDialog("$label (X:$sx Y:$sy)", onShare = { t, n -> ui.shareSpot = null; onShareSpot(sx, sy, label, t, n) },
            onDismiss = { ui.shareSpot = null })
    }
}
