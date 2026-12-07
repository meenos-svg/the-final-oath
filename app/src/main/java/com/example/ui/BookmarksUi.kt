package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.Bookmarks
import com.example.data.MapBookmark
import com.example.ui.theme.CrownGold
import com.example.ui.theme.ForgedIron
import com.example.ui.theme.ParchmentIvory
import com.example.ui.theme.WeatheredAsh

private val Friend = Color(0xFF3E8E4E)
private val Foe = Color(0xFFB0383A)

/** part 189: the bookmark book: Friendly / Enemy tabs, each spot's name and coordinates (tap to go), ✕ to remove. */
@Composable
fun BookmarksScreen(all: List<MapBookmark>, loading: Boolean, onGo: (MapBookmark) -> Unit, onRemove: (MapBookmark) -> Unit, onDismiss: () -> Unit) {
    var friendly by rememberSaveable { mutableStateOf(true) }
    var confirm by remember { mutableStateOf<MapBookmark?>(null) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(Modifier.fillMaxSize().background(Color(0xFF15120E)).statusBarsPadding().navigationBarsPadding().testTag("bookmarks_page")) {
            ReportTitleBar("Bookmarks", onBack = onDismiss)
            Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(true to "👍 Friendly", false to "💀 Enemy").forEach { (f, label) ->
                    val on = friendly == f
                    val n = all.count { it.friendly == f }
                    Text("$label ($n)", color = if (on) Color.White else ParchmentIvory.copy(alpha = 0.7f), fontSize = 15.sp, fontWeight = FontWeight.Bold,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                            .background(if (on) (if (f) Friend else Foe) else Color(0xFF2A2620))
                            .clickable { friendly = f }.padding(vertical = 10.dp).testTag(if (f) "bookmarks_friendly" else "bookmarks_enemy"))
                }
            }
            val list = Bookmarks.tab(all, friendly)
            LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 10.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFFEDE6D6)),
                contentPadding = PaddingValues(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (list.isEmpty()) item {
                    Text(if (loading) "Loading…" else "No ${if (friendly) "friendly" else "enemy"} bookmarks yet.\nTap a spot on the map, then 📖 under its coordinates.",
                        color = PaperDim, fontSize = 14.sp, modifier = Modifier.fillMaxWidth().padding(24.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
                items(list, key = { it.id }) { b -> BookmarkRow(b, onGo = { onGo(b) }, onRemove = { confirm = b }) }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
    confirm?.let { b ->
        AlertDialog(onDismissRequest = { confirm = null }, containerColor = ForgedIron,
            title = { Text("Remove bookmark?", color = CrownGold, fontWeight = FontWeight.Bold) },
            text = { Text("${b.name} (X:${b.x} Y:${b.y})", color = ParchmentIvory) },
            confirmButton = { TextButton(onClick = { onRemove(b); confirm = null }, modifier = Modifier.testTag("bookmark_remove_yes")) { Text("Remove", color = Foe, fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Keep", color = WeatheredAsh) } })
    }
}

@Composable
private fun BookmarkRow(b: MapBookmark, onGo: () -> Unit, onRemove: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(Color(0xFFF7F3EA))
        .border(BorderStroke(1.dp, Color(0xFFD2CCC0)), RoundedCornerShape(6.dp)).padding(10.dp).testTag("bookmark_${b.id}"),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(46.dp).clip(RoundedCornerShape(12.dp)).background(if (b.friendly) Friend else Foe), contentAlignment = Alignment.Center) {
            Text(if (b.friendly) "👍" else "💀", fontSize = 22.sp)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f).clickable(onClick = onGo)) {
            Text(b.name, color = PaperInk, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("X:${b.x}  Y:${b.y} · ${com.example.data.Districts.nameAt(b.x.toLong(), b.y.toLong())}", color = Color(0xFF1F5FBF), fontSize = 14.sp,
                textDecoration = TextDecoration.Underline)
            b.createdAt.take(10).takeIf { it.isNotBlank() }?.let { Text(it, color = PaperDim, fontSize = 11.sp) }
        }
        Box(Modifier.size(34.dp).clip(CircleShape).background(Color(0xFF9E2B25)).clickable(onClick = onRemove).testTag("bookmark_remove_${b.id}"),
            contentAlignment = Alignment.Center) { Text("✕", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold) }
    }
}

/** part 189: name a spot and pick Friendly / Enemy before saving it. */
@Composable
fun AddBookmarkDialog(x: Long, y: Long, suggested: String, suggestEnemy: Boolean, onSave: (name: String, friendly: Boolean) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(suggested.take(Bookmarks.MAX_NAME)) }
    var friendly by remember { mutableStateOf(!suggestEnemy) }
    AlertDialog(onDismissRequest = onDismiss, containerColor = ForgedIron,
        title = { Text("📖 Bookmark X:$x Y:$y", color = CrownGold, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(name, { name = it.take(Bookmarks.MAX_NAME) }, label = { Text("Name") }, singleLine = true,
                    placeholder = { Text("Rally point, farm, enemy keep…") }, modifier = Modifier.fillMaxWidth().testTag("bookmark_name"))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(true to "👍 Friendly", false to "💀 Enemy").forEach { (f, label) ->
                        val on = friendly == f
                        Text(label, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                                .background(if (on) (if (f) Friend else Foe) else Color(0xFF2A2620))
                                .clickable { friendly = f }.padding(vertical = 9.dp).testTag(if (f) "bookmark_kind_friendly" else "bookmark_kind_enemy"))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(name, friendly) }, enabled = Bookmarks.cleanName(name).isNotEmpty(), modifier = Modifier.testTag("bookmark_save")) {
                Text("Save", color = CrownGold, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = WeatheredAsh) } })
}
