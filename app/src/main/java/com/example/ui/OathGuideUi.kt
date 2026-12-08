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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.OathGuide
import com.example.ui.theme.AntiqueBronze
import com.example.ui.theme.BurnishedCharcoal
import com.example.ui.theme.CrownGold
import com.example.ui.theme.DimmedSlateText
import com.example.ui.theme.ForgedIron
import com.example.ui.theme.GildedHighlight
import com.example.ui.theme.ParchmentIvory
import com.example.ui.theme.SubtleSteelBorder
import com.example.ui.theme.WeatheredAsh

/**
 * Part 220: the Statue of Oath's Strategy Center. Topics on the front page; tap one for its entries, or search
 * across them all.
 */
@Composable
fun OathGuideScreen(onClose: () -> Unit) {
    var topic by remember { mutableStateOf<OathGuide.Topic?>(null) }
    var query by remember { mutableStateOf("") }
    val back = { if (topic != null) topic = null else onClose() }
    Dialog(onDismissRequest = back, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(
            Modifier.fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0xFF15120E), Color(0xFF0B0A0D))))
                .statusBarsPadding().navigationBarsPadding()
                .testTag("oath_guide")
        ) {
            Column(Modifier.fillMaxSize()) {
                // header
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (topic != null) "‹" else "✕", color = CrownGold, fontSize = 22.sp,
                        modifier = Modifier.clickable { back() }.padding(end = 12.dp).testTag("oath_guide_back"))
                    Column(Modifier.weight(1f)) {
                        Text(topic?.title ?: "Statue of Oath", color = GildedHighlight, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                        Text(topic?.blurb ?: "Strategy Center: how the realm works", color = WeatheredAsh, fontSize = 12.sp)
                    }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(Brush.horizontalGradient(listOf(Color.Transparent, AntiqueBronze, Color.Transparent))))
                if (topic == null) {
                    // search
                    Box(
                        Modifier.padding(14.dp).fillMaxWidth()
                            .background(ForgedIron, RoundedCornerShape(10.dp))
                            .border(BorderStroke(1.dp, SubtleSteelBorder), RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        if (query.isEmpty()) Text("Search the guide (e.g. teleport, cavalry, hospital)", color = DimmedSlateText, fontSize = 13.sp)
                        BasicTextField(query, { query = it }, singleLine = true,
                            textStyle = TextStyle(color = ParchmentIvory, fontSize = 14.sp), cursorBrush = SolidColor(CrownGold),
                            modifier = Modifier.fillMaxWidth().testTag("oath_guide_search"))
                    }
                }
                val open = topic
                LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 14.dp, end = 14.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    when {
                        open != null -> items(open.entries) { GuideEntryCard(it) }
                        query.isNotBlank() -> {
                            val hits = OathGuide.search(query)
                            if (hits.isEmpty()) item { Text("Nothing found. Try another word.", color = WeatheredAsh, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp)) }
                            items(hits) { (t, e) -> GuideEntryCard(e, t.icon + " " + t.title) }
                        }
                        else -> items(OathGuide.TOPICS) { t -> GuideTopicCard(t) { topic = t } }
                    }
                }
            }
        }
    }
}

@Composable
private fun GuideTopicCard(t: OathGuide.Topic, onOpen: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .background(Brush.horizontalGradient(listOf(BurnishedCharcoal, ForgedIron)), RoundedCornerShape(12.dp))
            .border(BorderStroke(1.dp, AntiqueBronze.copy(alpha = 0.55f)), RoundedCornerShape(12.dp))
            .clickable { onOpen() }
            .padding(14.dp)
            .testTag("oath_topic_${t.key}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(t.icon, fontSize = 26.sp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(t.title, color = ParchmentIvory, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Text(t.blurb, color = WeatheredAsh, fontSize = 12.sp)
        }
        Text("${t.entries.size} ›", color = CrownGold, fontSize = 13.sp)
    }
}

@Composable
private fun GuideEntryCard(e: OathGuide.Entry, from: String? = null) {
    Column(
        Modifier.fillMaxWidth()
            .background(ForgedIron, RoundedCornerShape(12.dp))
            .border(BorderStroke(1.dp, SubtleSteelBorder), RoundedCornerShape(12.dp))
            .padding(14.dp)
    ) {
        if (from != null) Text(from, color = AntiqueBronze, fontSize = 11.sp)
        Text(e.title, color = GildedHighlight, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(4.dp))
        Text(e.body, color = ParchmentIvory.copy(alpha = 0.9f), fontSize = 13.sp, lineHeight = 19.sp)
    }
}
