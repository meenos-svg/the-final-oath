package com.example.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp

/**
 * Part 196: a coordinate in a report that shows the spot on the realm map when tapped.
 * Inside chat (a shared report) it uses chat's own jump, which closes chat; elsewhere it goes through MapJump.
 * onDone closes the report it sits in.
 */
@Composable
internal fun CoordLink(x: Long, y: Long, text: String, color: Color, fontSize: TextUnit, modifier: Modifier = Modifier, onDone: () -> Unit = {}) {
    val chatJump = LocalChatJump.current
    Text("📍 $text", color = color, fontSize = fontSize, textDecoration = TextDecoration.Underline,
        modifier = modifier.clip(RoundedCornerShape(4.dp)).clickable {
            onDone()
            if (chatJump != null) chatJump(x, y) else com.example.data.MapJump.go(x, y)
        }.padding(vertical = 2.dp).testTag("coord_link_${x}_$y"))
}
