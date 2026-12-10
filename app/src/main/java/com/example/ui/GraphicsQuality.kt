package com.example.ui

import android.app.ActivityManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CrownGold
import com.example.ui.theme.ParchmentIvory
import com.example.ui.theme.WeatheredAsh
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Part 206: graphics quality. MEDIUM is how the game looked before. */
enum class Quality(val title: String, val blurb: String) {
    LOW("Low", "Still art, no map scenery or weather, 30 fps: older phones and longer battery"),
    MEDIUM("Medium", "Animated castles, wings and armies, map scenery, drifting cloud shadows"),
    HIGH("High", "Everything, plus sun shafts, warm light and cleaner art when zoomed out")
}

/**
 * Part 206: the graphics quality, read while drawing (plain fields, so drawing never waits). Kept on the phone; the first
 * time, low-memory phones start on Low and everything else on Medium.
 */
object Gfx {
    private const val FILE = "crownfall_display"
    private const val KEY = "gfx_quality"
    private const val AUTO = "gfx_auto"   // part 231: tuned to the phone on every start until the player picks a level

    // Part 208: Compose state, so the map (and anything else drawing with it) redraws the moment it changes.
    private val state = androidx.compose.runtime.mutableStateOf(Quality.MEDIUM)
    val level: Quality get() = state.value
    private val _flow = MutableStateFlow(Quality.MEDIUM)
    val flow: StateFlow<Quality> = _flow
    private var loaded = false
    private val autoState = androidx.compose.runtime.mutableStateOf(true)
    /** Part 231: the level follows DeviceTune (on by default). */
    val auto: Boolean get() = autoState.value
    private var prefs: android.content.SharedPreferences? = null

    /** Painted sprites (castles, skins, wings, armies, effects, scenery). */
    val sprite: FilterQuality get() = when (level) { Quality.LOW -> FilterQuality.None; Quality.MEDIUM -> FilterQuality.Low; Quality.HIGH -> FilterQuality.High }
    /** The painted ground close up. */
    val ground: FilterQuality get() = if (level == Quality.HIGH) FilterQuality.Medium else FilterQuality.Low
    /** Animated sheets play (castle skins, wings, armies); off on Low (their first frame shows). */
    val animate: Boolean get() = level != Quality.LOW
    /** Trees, rocks and other small scenery on the map. */
    val decals: Boolean get() = level != Quality.LOW
    /** Wait between redraws while things move: 30 fps on Low, as fast as the screen on the others. */
    val frameDelayMs: Long get() = if (level == Quality.LOW) 33L else 0L
    /** Part 208: drifting cloud shadows and a soft vignette over the map (Medium and High). */
    val atmosphere: Boolean get() = level != Quality.LOW
    /** Part 208: sun shafts and a warm grade over the map; keeps the map animating (High). Part 215: no embers. */
    val ambience: Boolean get() = level == Quality.HIGH

    fun init(ctx: Context) {
        if (loaded) return
        loaded = true
        val p = ctx.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        prefs = p
        autoState.value = p.getBoolean(AUTO, true)
        val saved = p.getString(KEY, null)?.let { s -> Quality.entries.firstOrNull { it.name == s } }
        setLevel(saved ?: defaultFor(ctx))
        DeviceTune.probe(ctx)   // part 231: on Auto this sets the level for this phone
    }

    private fun setLevel(q: Quality) { state.value = q; _flow.value = q; applyMipmaps() }

    /** The player picked a level in Settings: it sticks, and Auto turns off. */
    fun set(q: Quality, ctx: Context?) {
        setLevel(q)
        autoState.value = false
        (ctx?.applicationContext?.getSharedPreferences(FILE, Context.MODE_PRIVATE) ?: prefs)?.edit()?.putString(KEY, q.name)?.putBoolean(AUTO, false)?.apply()
    }

    /** Part 231: Auto picked a level for this phone (not saved as the player's choice). */
    fun applyAuto(q: Quality) { if (auto && q != level) setLevel(q) }

    /** Part 231: back to Auto; re-checks the phone. */
    fun setAuto(ctx: Context) {
        autoState.value = true
        ctx.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean(AUTO, true).apply()
        DeviceTune.probe(ctx)
    }

    // Part 209: map art keeps smaller copies of itself (mipmaps) on High, so castles and armies stay clean, not grainy,
    // when zoomed out. Android checks the flag each time it draws, so switching it on the loaded art works at once.
    private val mipArt = ArrayList<java.lang.ref.WeakReference<android.graphics.Bitmap>>()

    /** Whether map art should use mipmaps at this level. */
    val mipmaps: Boolean get() = level == Quality.HIGH

    /** Registers loaded map art so it follows the level; returns it for chaining. */
    fun mip(b: android.graphics.Bitmap): android.graphics.Bitmap {
        b.setHasMipMap(mipmaps)
        synchronized(mipArt) { mipArt.add(java.lang.ref.WeakReference(b)) }
        return b
    }

    /** How many pieces of art follow the level (tests). */
    fun mipCount(): Int = synchronized(mipArt) { mipArt.count { it.get() != null } }

    private fun applyMipmaps() {
        val on = mipmaps
        synchronized(mipArt) {
            mipArt.removeAll { it.get() == null }
            mipArt.forEach { it.get()?.setHasMipMap(on) }
        }
    }

    /** Low-memory phones (or under 3 GB of RAM) start on Low. */
    fun defaultFor(ctx: Context): Quality {
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return Quality.MEDIUM
        val info = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        return pick(am.isLowRamDevice, info.totalMem)
    }

    fun pick(lowRam: Boolean, totalMemBytes: Long): Quality =
        if (lowRam || (totalMemBytes in 1 until 3L * 1024 * 1024 * 1024)) Quality.LOW else Quality.MEDIUM
}

/** Part 206: Low / Medium / High in Settings. */
@Composable
fun GraphicsSettings(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val q by Gfx.flow.collectAsState()
    ObsidianCard(modifier = modifier.fillMaxWidth(), highlightBorder = CrownGold.copy(alpha = 0.5f)) {
        Column(Modifier.fillMaxWidth().testTag("graphics_settings")) {
            Text("Graphics", color = CrownGold, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                // part 231: Auto (tuned to this phone) plus the three fixed levels
                val autoOn = Gfx.auto
                Text("Auto", color = if (autoOn) Color(0xFF2A1A08) else ParchmentIvory, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).background(if (autoOn) CrownGold else Color(0xFF2A2016))
                        .border(BorderStroke(1.dp, if (autoOn) CrownGold else Color(0xFF6B5222)), RoundedCornerShape(8.dp))
                        .clickable { Gfx.setAuto(ctx) }.padding(vertical = 8.dp).testTag("gfx_auto"),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                Quality.entries.forEach { o ->
                    val on = !autoOn && o == q
                    Text(o.title, color = if (on) Color(0xFF2A1A08) else ParchmentIvory, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).background(if (on) CrownGold else Color(0xFF2A2016))
                            .border(BorderStroke(1.dp, if (on) CrownGold else Color(0xFF6B5222)), RoundedCornerShape(8.dp))
                            .clickable { Gfx.set(o, ctx) }.padding(vertical = 8.dp).testTag("gfx_${o.name.lowercase()}"),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
            }
            Text(if (Gfx.auto) "Auto: ${q.title} for this phone. ${q.blurb}" else q.blurb, color = WeatheredAsh, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
            val prof by DeviceTune.profile.collectAsState()
            val tune by DeviceTune.tuning.collectAsState()
            prof?.let { p ->
                Text("📱 ${p.model.ifBlank { "This phone" }}: ${DeviceTune.summary(p)}" +
                    (if (tune.scaled) " · layout fitted to ${(tune.uiScale * 100).toInt()}%" else "") +
                    (if (p.fontScale > DeviceTune.FONT_CAP) " · font size capped at ${(DeviceTune.FONT_CAP * 100).toInt()}% in game" else ""),
                    color = WeatheredAsh, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp).testTag("device_summary"))
            }
        }
    }
}
