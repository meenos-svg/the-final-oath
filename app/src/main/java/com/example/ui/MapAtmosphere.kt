package com.example.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.sin

/**
 * Part 208: the map's weather and light, drawn over the world and under the pins and labels.
 * Low: nothing. Medium: drifting cloud shadows and a soft vignette. High: also a warm grade, slow sun shafts and
 * floating embers. Clouds pan with the map at half speed, so they read as high above the land.
 */
object MapAtmosphere {
    /** One cloud shadow: where it sits in its tile (0..1), its size (dp) and how dark it is. */
    data class Cloud(val fx: Float, val fy: Float, val rx: Float, val ry: Float, val alpha: Float)

    /** One ember: start spot (0..1 of the screen), rise speed and sway (dp per second), size (dp) and phase. */
    data class Ember(val fx: Float, val fy: Float, val rise: Float, val sway: Float, val r: Float, val phase: Float)

    const val TILE_DP = 520f
    const val CLOUD_DRIFT_DP_S = 6f
    const val EMBERS = 46

    val clouds: List<Cloud> = List(5) { i ->
        Cloud(fx = hash(i, 1), fy = hash(i, 2), rx = 150f + 120f * hash(i, 3), ry = 70f + 60f * hash(i, 4),
            alpha = 0.10f + 0.08f * hash(i, 5))
    }

    val embers: List<Ember> = List(EMBERS) { i ->
        Ember(fx = hash(i, 11), fy = hash(i, 12), rise = 8f + 18f * hash(i, 13), sway = 4f + 10f * hash(i, 14),
            r = 0.8f + 1.8f * hash(i, 15), phase = hash(i, 16) * 2f * PI.toFloat())
    }

    /** 0..1, the same every run, so the weather doesn't jump between frames. */
    fun hash(i: Int, salt: Int): Float {
        var x = i * 374761393 + salt * 668265263
        x = (x xor (x ushr 13)) * 1274126177
        x = x xor (x ushr 16)
        return (x and 0xFFFFFF) / 16777216f
    }

    /** Keeps v in 0 until size. */
    fun wrap(v: Float, size: Float): Float = v - floor(v / size) * size

    /** An ember's screen spot (px) at time t (seconds), wrapping round the screen as it rises. */
    fun emberAt(e: Ember, t: Float, w: Float, h: Float, dp: Float): Offset {
        val x = wrap(e.fx * w + sin(t * 0.6f + e.phase) * e.sway * dp, w)
        val y = wrap(e.fy * h - t * e.rise * dp, h)
        return Offset(x, y)
    }
}

/**
 * Part 209: the soft shapes the weather stamps, made once (no gradients built while drawing): a dark cloud blob,
 * an ember halo, and a light shaft. Each is small and stretched to size.
 */
private object AtmosphereArt {
    private fun radial(size: Int, color: Int): ImageBitmap {
        val b = android.graphics.Bitmap.createBitmap(size, size, android.graphics.Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(b)
        val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        val r = size / 2f
        p.shader = android.graphics.RadialGradient(r, r, r, intArrayOf(color, color and 0x00FFFFFF),
            null, android.graphics.Shader.TileMode.CLAMP)
        c.drawCircle(r, r, r, p)
        return b.asImageBitmap()
    }

    val cloud: ImageBitmap by lazy { radial(64, 0xFF0A1420.toInt()) }
    val ember: ImageBitmap by lazy { radial(32, 0xFFFFC060.toInt()) }
    val shaft: ImageBitmap by lazy {
        val b = android.graphics.Bitmap.createBitmap(64, 1, android.graphics.Bitmap.Config.ARGB_8888)
        for (x in 0 until 64) {
            val k = 1f - kotlin.math.abs(x - 31.5f) / 32f                  // 0 at the edges, 1 in the middle
            val a = (255 * k * k).toInt().coerceIn(0, 255)
            b.setPixel(x, 0, (a shl 24) or 0xFFE2A0)
        }
        b.asImageBitmap()
    }

    // full-screen brushes, rebuilt only when the screen size changes
    private var bw = -1f; private var bh = -1f
    lateinit var grade: Brush; lateinit var haze: Brush; lateinit var vignetteMid: Brush; lateinit var vignetteHigh: Brush
    fun brushes(w: Float, h: Float) {
        if (w == bw && h == bh) return
        bw = w; bh = h
        grade = Brush.verticalGradient(listOf(Color(0x22FFB050), Color(0x00000000), Color(0x1A3050A0)))
        haze = Brush.verticalGradient(listOf(Color(0x30DCE6F2), Color(0x00DCE6F2)), startY = 0f, endY = h * 0.35f)
        val vr = maxOf(w, h) * 0.75f; val c = Offset(w / 2f, h / 2f)
        vignetteMid = Brush.radialGradient(0.55f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.30f), center = c, radius = vr)
        vignetteHigh = Brush.radialGradient(0.55f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.42f), center = c, radius = vr)
    }
}

/** Part 208: draws the weather for the current graphics level. ox/oy are the camera's screen offset. */
fun DrawScope.drawMapAtmosphere(ox: Float, oy: Float, density: Float, nowMs: Long) {
    if (!Gfx.atmosphere) return
    val w = size.width; val h = size.height
    val t = (nowMs % 3_600_000L) / 1000f
    val tile = MapAtmosphere.TILE_DP * density
    val art = AtmosphereArt
    art.brushes(w, h)

    // cloud shadows: a repeating field, panned at half the map's speed and drifting with the wind
    val cloud = art.cloud
    val sx = ox * 0.5f + t * MapAtmosphere.CLOUD_DRIFT_DP_S * density
    val sy = oy * 0.5f + t * MapAtmosphere.CLOUD_DRIFT_DP_S * 0.4f * density
    val baseX = MapAtmosphere.wrap(sx, tile) - tile
    val baseY = MapAtmosphere.wrap(sy, tile) - tile
    var ty = baseY
    while (ty < h + tile) {
        var tx = baseX
        while (tx < w + tile) {
            for (c in MapAtmosphere.clouds) {
                val cx = tx + c.fx * tile; val cy = ty + c.fy * tile
                val rx = c.rx * density; val ry = c.ry * density
                if (cx + rx < 0 || cx - rx > w || cy + ry < 0 || cy - ry > h) continue
                drawImage(cloud, IntOffset.Zero, IntSize(cloud.width, cloud.height),
                    IntOffset((cx - rx).toInt(), (cy - ry).toInt()), IntSize((rx * 2).toInt(), (ry * 2).toInt()),
                    alpha = c.alpha, filterQuality = FilterQuality.Low)
            }
            tx += tile
        }
        ty += tile
    }

    if (Gfx.ambience) {
        drawRect(art.grade)                                   // warm late-day grade
        drawRect(art.haze)                                    // a light haze far up the map: depth
        // slow sun shafts from the top left
        val shaft = art.shaft
        val sway = sin(t * 0.15f) * 0.5f + 0.5f
        rotate(degrees = -28f + sway * 4f, pivot = Offset(0f, 0f)) {
            for (k in 0 until 3) {
                val bx = w * (0.15f + 0.3f * k) + sway * 30f * density
                val bw = (60f + 50f * k) * density
                val a = 0.10f + 0.06f * sin(t * 0.4f + k * 1.7f)
                drawImage(shaft, IntOffset.Zero, IntSize(shaft.width, 1), IntOffset(bx.toInt(), (-h).toInt()),
                    IntSize(bw.toInt(), (h * 3f).toInt()), alpha = a, filterQuality = FilterQuality.Low, blendMode = BlendMode.Screen)
            }
        }
        // floating embers: a glow that lightens what's under it, and a bright core
        val ember = art.ember
        for (e in MapAtmosphere.embers) {
            val p = MapAtmosphere.emberAt(e, t, w, h, density)
            val flicker = 0.45f + 0.35f * sin(t * 2.3f + e.phase)
            val r = e.r * density
            val hr = r * 4f
            drawImage(ember, IntOffset.Zero, IntSize(ember.width, ember.height),
                IntOffset((p.x - hr).toInt(), (p.y - hr).toInt()), IntSize((hr * 2).toInt(), (hr * 2).toInt()),
                alpha = flicker * 0.7f, filterQuality = FilterQuality.Low, blendMode = BlendMode.Screen)
            drawCircle(EMBER_CORE, radius = r, center = p, alpha = flicker)
        }
    }

    // vignette: darker edges pull the eye to the middle
    drawRect(if (Gfx.ambience) art.vignetteHigh else art.vignetteMid)
}

private val EMBER_CORE = Color(0xFFFFE8B0)
