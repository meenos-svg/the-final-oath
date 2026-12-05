package com.example.ui

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.data.AnimSpec
import com.example.data.Decor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Animated decorations (part 144): frame sheets in assets/decoranim, decoded once on first use and shared by the
 * realm map, the Decorate window and chat.
 */
object DecorAnimArt {
    private val cache = HashMap<String, ImageBitmap>()

    fun cached(name: String): ImageBitmap? = synchronized(cache) { cache[name] }

    /** Decodes off the main thread; null when the art is missing. */
    suspend fun load(ctx: Context, name: String): ImageBitmap? {
        cached(name)?.let { return it }
        val img = withContext(Dispatchers.IO) {
            runCatching { ctx.assets.open("decoranim/$name.webp").use { android.graphics.BitmapFactory.decodeStream(it)?.asImageBitmap() } }.getOrNull()
        } ?: return null
        synchronized(cache) { cache[name] = img }
        return img
    }

    /** The source rectangle of the frame to show at [ms]; the whole image for art that isn't animated. */
    fun cell(name: String?, img: ImageBitmap, ms: Long): Pair<IntOffset, IntSize> {
        val spec: AnimSpec = name?.let { Decor.ANIMS[it] } ?: return IntOffset.Zero to IntSize(img.width, img.height)
        val cw = img.width / spec.cols; val ch = img.height / spec.rows
        val i = spec.index(ms)
        return IntOffset((i % spec.cols) * cw, (i / spec.cols) * ch) to IntSize(cw, ch)
    }
}

@Composable
fun rememberDecorAnim(name: String?): ImageBitmap? {
    val ctx = LocalContext.current
    val img by produceState<ImageBitmap?>(name?.let { DecorAnimArt.cached(it) }, name) {
        if (name != null && value == null) value = DecorAnimArt.load(ctx.applicationContext, name)
    }
    return img
}

/** A clock that ticks every frame while shown. */
@Composable
fun rememberAnimClock(): Long {
    var ms by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) withFrameMillis { ms = System.currentTimeMillis() } }
    return ms
}

/** One animated sheet, its current frame stretched to the modifier's size. */
@Composable
fun AnimatedDecor(name: String, modifier: Modifier) {
    val img = rememberDecorAnim(name) ?: return
    val ms = rememberAnimClock()
    Canvas(modifier) {
        val (src, sz) = DecorAnimArt.cell(name, img, ms)
        drawImage(img, src, sz, IntOffset.Zero, IntSize(size.width.toInt(), size.height.toInt()), filterQuality = FilterQuality.Medium)
    }
}

/**
 * The animated chat frame over a round portrait of [portrait] size. The art's hole sits a little below its centre,
 * so the sheet is drawn larger than the portrait and nudged to line the hole up.
 */
@Composable
fun BoxScope.AnimatedFrameOverlay(name: String, portrait: Dp) {
    val s = portrait / HOLE_FRACTION
    AnimatedDecor(name, Modifier.align(androidx.compose.ui.Alignment.Center).requiredSize(s)
        .offset(x = s * (0.5f - HOLE_CX), y = s * (0.5f - HOLE_CY)))
}

private const val HOLE_FRACTION = 0.52f   // the portrait's width over the frame art's width
private const val HOLE_CX = 0.506f
private const val HOLE_CY = 0.545f

/**
 * An animated bubble drawn in slices so the bull head (top middle), the corners and the tail keep their shape while the
 * plain stretches between them grow. [xs] / [ys] are slice edges in the art's pixels; segments 1 and 3 of [xs] and
 * segment 1 of [ys] stretch. [scale] is dp per art pixel.
 */
@Composable
fun AnimatedSliceBubble(name: String, xs: IntArray, ys: IntArray, scale: Dp, modifier: Modifier, mirror: Boolean = false) {
    val img = rememberDecorAnim(name) ?: return
    val ms = rememberAnimClock()
    val d = LocalDensity.current
    Canvas(modifier.graphicsLayer { if (mirror) scaleX = -1f }) {
        val (src, sz) = DecorAnimArt.cell(name, img, ms)
        val k = with(d) { scale.toPx() }
        val w = size.width; val h = size.height
        // fixed columns keep their size (shrunk evenly if the bubble is narrower than they are)
        val fixedW = ((xs[1] - xs[0]) + (xs[3] - xs[2]) + (xs[5] - xs[4])) * k
        val kx = if (fixedW > w) w / fixedW * k else k
        val stretchSrc = ((xs[2] - xs[1]) + (xs[4] - xs[3])).coerceAtLeast(1)
        val extra = (w - fixedW.coerceAtMost(w)).coerceAtLeast(0f)
        val dx = FloatArray(6); dx[0] = 0f
        for (c in 0 until 5) {
            val sw = xs[c + 1] - xs[c]
            dx[c + 1] = dx[c] + if (c == 1 || c == 3) extra * sw / stretchSrc else sw * kx
        }
        val fixedH = ((ys[1] - ys[0]) + (ys[3] - ys[2])) * k
        val ky = if (fixedH > h) h / fixedH * k else k
        val dy = floatArrayOf(0f, (ys[1] - ys[0]) * ky, h - (ys[3] - ys[2]) * ky, h)
        for (r in 0..2) for (c in 0..4) {
            val dw = (dx[c + 1] - dx[c]).toInt(); val dh = (dy[r + 1] - dy[r]).toInt()
            if (dw <= 0 || dh <= 0) continue
            drawImage(img, IntOffset(src.x + xs[c], src.y + ys[r]), IntSize(xs[c + 1] - xs[c], ys[r + 1] - ys[r]),
                IntOffset(dx[c].toInt(), dy[r].toInt()), IntSize(dw + 1, dh + 1), filterQuality = FilterQuality.Medium)
        }
    }
}

/** The Bullishness bubble's slices, in the art's pixels (320 x 173 per frame). */
val BULL_BUBBLE_XS = intArrayOf(0, 62, 128, 192, 258, 320)
val BULL_BUBBLE_YS = intArrayOf(0, 52, 128, 173)
val BULL_BUBBLE_SCALE: Dp = 0.42.dp
