package com.example.ui

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Part 231: the load screen checks the phone and tunes the game to it.
 *  - Graphics: Low / Medium / High from memory, cores, Android version and Battery Saver, then a quick frame-rate
 *    check on the load screen can drop it one step on a phone that struggles. Only while Graphics is on Auto.
 *  - Layout: very narrow screens (under 360dp) are scaled down to fit (to 85% at most), and the phone's font size is
 *    capped at 120% inside the game so big system fonts don't burst the painted panels.
 */
data class DeviceProfile(
    val ramGb: Double, val lowRam: Boolean, val cores: Int, val sdk: Int,
    val widthDp: Int, val heightDp: Int, val fontScale: Float, val refreshHz: Int, val powerSave: Boolean, val model: String = ""
)

data class DeviceTuning(val quality: Quality, val uiScale: Float, val fontScale: Float) {
    val scaled: Boolean get() = uiScale < 0.999f
}

object DeviceTune {
    const val NARROW_DP = 360
    const val MIN_UI_SCALE = 0.85f
    const val FONT_CAP = 1.2f

    /** Graphics level for a phone. */
    fun quality(p: DeviceProfile): Quality {
        val base = when {
            p.lowRam || (p.ramGb > 0 && p.ramGb < 3.0) || p.cores in 1..4 -> Quality.LOW
            p.ramGb >= 7.5 && p.cores >= 8 && p.sdk >= 31 -> Quality.HIGH
            else -> Quality.MEDIUM
        }
        return if (p.powerSave) step(base, -1) else base
    }

    /** Layout scale: 1 on normal phones; narrow screens shrink so the layouts fit. */
    fun uiScale(p: DeviceProfile): Float {
        val narrow = minOf(p.widthDp, p.heightDp)
        return if (narrow in 1 until NARROW_DP) (narrow / NARROW_DP.toFloat()).coerceAtLeast(MIN_UI_SCALE) else 1f
    }

    fun fontScale(p: DeviceProfile): Float = p.fontScale.coerceIn(0.85f, FONT_CAP)

    fun decide(p: DeviceProfile) = DeviceTuning(quality(p), uiScale(p), fontScale(p))

    /** After the load-screen frame check: a median frame slower than ~33 fps drops one step (never below Low). */
    fun afterFrameCheck(q: Quality, medianFrameMs: Double): Quality = if (medianFrameMs > 30.0) step(q, -1) else q

    fun step(q: Quality, by: Int): Quality = Quality.entries[(q.ordinal + by).coerceIn(0, Quality.entries.size - 1)]

    /** One line for the load screen / Settings, e.g. "8 GB · 8 cores · 412×915 · 120 Hz". */
    fun summary(p: DeviceProfile): String = buildList {
        if (p.ramGb > 0) add("${if (p.ramGb >= 10) "%.0f".format(p.ramGb) else "%.1f".format(p.ramGb).removeSuffix(".0")} GB")
        if (p.cores > 0) add("${p.cores} cores")
        add("${p.widthDp}×${p.heightDp}")
        if (p.refreshHz > 60) add("${p.refreshHz} Hz")
        if (p.powerSave) add("Battery Saver")
    }.joinToString(" · ")

    // ---- live state (read by the app root and the load screen)
    private val _profile = MutableStateFlow<DeviceProfile?>(null)
    val profile: StateFlow<DeviceProfile?> = _profile
    private val _tuning = MutableStateFlow(DeviceTuning(Quality.MEDIUM, 1f, 1f))
    val tuning: StateFlow<DeviceTuning> = _tuning

    /** Reads the phone (cheap; call on start-up and when the window size changes). */
    fun probe(ctx: Context): DeviceProfile {
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val mem = ActivityManager.MemoryInfo().also { am?.getMemoryInfo(it) }
        val cfg = ctx.resources.configuration
        val pm = ctx.getSystemService(Context.POWER_SERVICE) as? PowerManager
        @Suppress("DEPRECATION")
        val hz = runCatching {
            (if (Build.VERSION.SDK_INT >= 30) ctx.display else (ctx.getSystemService(Context.WINDOW_SERVICE) as android.view.WindowManager).defaultDisplay)
                ?.refreshRate?.toInt() ?: 60
        }.getOrDefault(60)
        val p = DeviceProfile(
            ramGb = mem.totalMem / (1024.0 * 1024 * 1024), lowRam = am?.isLowRamDevice == true,
            cores = Runtime.getRuntime().availableProcessors(), sdk = Build.VERSION.SDK_INT,
            widthDp = cfg.screenWidthDp, heightDp = cfg.screenHeightDp, fontScale = cfg.fontScale, refreshHz = hz,
            powerSave = pm?.isPowerSaveMode == true, model = "${Build.MANUFACTURER} ${Build.MODEL}".trim()
        )
        _profile.value = p
        _tuning.value = decide(p)
        if (Gfx.auto) Gfx.applyAuto(_tuning.value.quality)
        return p
    }

    /** The load screen's frame check result (Auto only). */
    fun frameCheck(medianFrameMs: Double) {
        if (!Gfx.auto) return
        val q = afterFrameCheck(_tuning.value.quality, medianFrameMs)
        if (q != _tuning.value.quality) { _tuning.value = _tuning.value.copy(quality = q); Gfx.applyAuto(q) }
    }
}

/**
 * Part 231: wraps the whole app. Re-checks the phone when the window changes (rotation, folding, font size) and
 * applies the layout scale and font cap from [DeviceTune].
 */
@androidx.compose.runtime.Composable
fun DeviceFit(content: @androidx.compose.runtime.Composable () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val cfg = androidx.compose.ui.platform.LocalConfiguration.current
    androidx.compose.runtime.LaunchedEffect(cfg.screenWidthDp, cfg.screenHeightDp, cfg.fontScale) { DeviceTune.probe(ctx) }
    val tune by DeviceTune.tuning.collectAsState()
    val sys = androidx.compose.ui.platform.LocalDensity.current
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(sys.density * tune.uiScale, tune.fontScale),
        content = content
    )
}

/** Part 231: the load screen's frame check: times ~90 frames of its own animation and drops a level on a struggling phone. */
@androidx.compose.runtime.Composable
fun DeviceFrameCheck() {
    androidx.compose.runtime.LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(1_200)   // let start-up settle first
        val gaps = ArrayList<Double>(90)
        var last = androidx.compose.runtime.withFrameNanos { it }
        repeat(90) {
            val t = androidx.compose.runtime.withFrameNanos { it }
            gaps += (t - last) / 1_000_000.0; last = t
        }
        gaps.sort()
        DeviceTune.frameCheck(gaps[gaps.size / 2])
    }
}

/** Part 231: "Tuned for your phone" line on the load screen. */
@androidx.compose.runtime.Composable
fun DeviceTuneLine(modifier: androidx.compose.ui.Modifier = androidx.compose.ui.Modifier) {
    val p by DeviceTune.profile.collectAsState()
    val t by DeviceTune.tuning.collectAsState()
    val gfx by Gfx.flow.collectAsState()
    val prof = p ?: return
    androidx.compose.material3.Text(
        "⚙ Tuned for your phone: ${gfx.title} graphics" + (if (t.scaled) " · fitted layout" else "") + " · ${DeviceTune.summary(prof)}" +
            (if (!Gfx.auto) " (your choice)" else ""),
        color = androidx.compose.ui.graphics.Color(0x99E6DCC6), fontSize = androidx.compose.ui.unit.TextUnit(10f, androidx.compose.ui.unit.TextUnitType.Sp),
        maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = modifier
    )
}
