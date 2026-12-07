package com.example.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.Bag
import com.example.data.formatCompact
import com.example.ui.theme.CrownGold
import com.example.ui.theme.ParchmentIvory
import com.example.ui.theme.WeatheredAsh

/** part 188: you're short, but crates in your bag cover it. Open just enough and carry on? */
@Composable
fun BagUnpackDialog(what: String, missing: Map<String, Long>, onOpen: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1E1A16),
        title = { Text("🎒 Open crates from your bag?", color = CrownGold, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("You're short for $what:", color = ParchmentIvory, fontSize = 14.sp)
                missing.forEach { (res, n) ->
                    Text("${Bag.icon(res)} ${formatCompact(n)} ${Bag.label(res)}", color = ParchmentIvory, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
                Text("Your bag's resource crates cover it. Only as many as needed are opened.", color = WeatheredAsh, fontSize = 12.sp)
            }
        },
        confirmButton = {
            TextButton(onClick = onOpen, modifier = Modifier.testTag("bag_unpack_open")) {
                Text("Open & continue", color = CrownGold, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, modifier = Modifier.testTag("bag_unpack_cancel")) { Text("Cancel", color = WeatheredAsh) } },
        modifier = Modifier.testTag("bag_unpack_dialog")
    )
}
