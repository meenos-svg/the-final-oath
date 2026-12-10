package com.example.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import com.example.data.AwayPost
import com.example.data.AwayPosts
import com.example.data.formatCompact
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Part 230: keeps AwayPosts fresh while the map is open (every 15 s, and right after anything pokes GameSignals). */
@Composable
fun AwayPostsPoller() {
    LaunchedEffect(Unit) {
        while (true) {
            AwayPosts.refresh()
            kotlinx.coroutines.withTimeoutOrNull(15_000L) { com.example.data.GameSignals.refresh.first() }
        }
    }
}

/** Part 230: garrisons and reinforcements in the march log, each with ↩ Recall. */
@Composable
fun AwayPostPills(posts: List<AwayPost>, onMessage: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    posts.forEach { p ->
        MarchPill(
            title = "${p.title} • ${formatCompact(p.troops)}", leftMs = 0L, progress = 1f, scout = false, onSpeedup = null,
            tag = "away_pill_${p.kind.lowercase()}", status = if (p.isGarrison) "Guarding" else "Defending",
            onRecall = {
                scope.launch {
                    AwayPosts.bringHome(p)
                        .onSuccess { onMessage("Troops are marching home from ${p.name}.") }
                        .onFailure { onMessage(it.localizedMessage ?: "Could not bring them home.") }
                }
            }
        )
    }
}

