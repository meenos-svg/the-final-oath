package com.example.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.data.BugReportRepository
import com.example.data.BugReports
import com.example.ui.theme.CrownGold
import com.example.ui.theme.EmberCrimson
import com.example.ui.theme.ParchmentIvory
import com.example.ui.theme.WeatheredAsh
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Part 233: the Report a bug card in Settings. */
@Composable
fun BugReportCard(modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    var sent by remember { mutableStateOf<Long?>(null) }
    ObsidianCard(modifier = modifier.fillMaxWidth(), highlightBorder = CrownGold.copy(alpha = 0.5f)) {
        Column(Modifier.fillMaxWidth()) {
            Text("Report a bug", color = CrownGold, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(sent?.let { "Thanks! Report #$it sent. You'll get a mail if we reply." }
                ?: "Something broken or confusing? Tell us. You can add a screenshot from your gallery.",
                color = WeatheredAsh, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
            GildedButton(text = "Report a bug", onClick = { open = true }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp).testTag("bug_report_open"))
        }
    }
    if (open) BugReportDialog(onDismiss = { open = false }, onSent = { sent = it; open = false })
}

@Composable
private fun BugReportDialog(onDismiss: () -> Unit, onSent: (Long) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember { BugReportRepository() }
    var text by remember { mutableStateOf("") }
    var shot by remember { mutableStateOf<ByteArray?>(null) }
    var err by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            val bytes = withContext(Dispatchers.IO) {
                runCatching { ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() }?.let(BugReports::shrink) }.getOrNull()
            }
            if (bytes == null) err = "Couldn't read that picture." else { shot = bytes; err = null }
        }
    }
    val preview = remember(shot) { shot?.let { android.graphics.BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() } }
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Report a bug", color = CrownGold, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                OutlinedTextField(text, { text = it.take(BugReports.MAX_CHARS); err = null }, minLines = 4,
                    label = { Text("What happened? What did you expect?") }, modifier = Modifier.fillMaxWidth().testTag("bug_report_text"))
                Text("${text.length} / ${BugReports.MAX_CHARS}", color = WeatheredAsh, fontSize = 11.sp)
                Row {
                    TextButton(onClick = { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                        Text(if (shot == null) "Add screenshot" else "Change screenshot", color = CrownGold)
                    }
                    if (shot != null) TextButton(onClick = { shot = null }) { Text("Remove", color = WeatheredAsh) }
                }
                preview?.let { Image(it, "Screenshot", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxWidth().height(160.dp)) }
                Text("Your phone model and game version are added automatically.", color = WeatheredAsh, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
                err?.let { Text(it, color = EmberCrimson, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp)) }
            }
        },
        confirmButton = {
            TextButton(enabled = !busy, onClick = {
                if (text.trim().length < BugReports.MIN_CHARS) { err = "Tell us a little more about what happened."; return@TextButton }
                busy = true
                scope.launch {
                    repo.submit(text, BuildConfig.VERSION_NAME, "Settings", shot)
                        .onSuccess { onSent(it) }
                        .onFailure { err = it.localizedMessage ?: "Couldn't send. Try again." }
                    busy = false
                }
            }) { Text(if (busy) "Sending…" else "Send", color = CrownGold, fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = onDismiss) { Text("Cancel", color = ParchmentIvory) } }
    )
}
