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
            // part 248: on Low graphics (which shows one frame anyway) the big 16-direction sheets decode at half size,
            // a quarter of the memory, so every lord's march stays light on small phones
            val opts = android.graphics.BitmapFactory.Options().apply { if (!Gfx.animate && name.endsWith("_dirs")) inSampleSize = 2 }
            runCatching { ctx.assets.open("decoranim/$name.webp").use { android.graphics.BitmapFactory.decodeStream(it, null, opts)?.let(Gfx::mip)?.asImageBitmap() } }.getOrNull()
        } ?: return null
        synchronized(cache) { cache[name] = img }
        return img
    }

    /** The source rectangle of the frame to show at [ms]; the whole image for art that isn't animated. */
    fun cell(name: String?, img: ImageBitmap, ms: Long, dir: Int = 0): Pair<IntOffset, IntSize> {
        val spec: AnimSpec = name?.let { Decor.ANIMS[it] } ?: return IntOffset.Zero to IntSize(img.width, img.height)
        val cw = img.width / spec.cols; val ch = img.height / spec.rows
        val i = if (Gfx.animate) spec.index(ms) else 0   // part 206: Low shows the first frame
        if (spec.dirs > 1) return IntOffset(i * cw, dir.coerceIn(0, spec.dirs - 1) * ch) to IntSize(cw, ch)   // part 235
        return IntOffset((i % spec.cols) * cw, (i / spec.cols) * ch) to IntSize(cw, ch)
    }
}

/**
 * The sheet for [name], or null while it loads. The image is kept with its name, so when [name] changes (picking
 * another piece in Decorate) the old sheet is never laid out on the new sheet's grid, which showed two stacked wings.
 */
@Composable
fun rememberDecorAnim(name: String?): ImageBitmap? {
    val ctx = LocalContext.current
    val loaded by produceState<Pair<String, ImageBitmap>?>(name?.let { n -> DecorAnimArt.cached(n)?.let { n to it } }, name) {
        if (name == null) { value = null; return@produceState }
        val img = DecorAnimArt.cached(name) ?: DecorAnimArt.load(ctx.applicationContext, name)
        value = img?.let { name to it }
    }
    return loaded?.takeIf { it.first == name }?.second
}

/** A clock that ticks every frame while shown. */
@Composable
fun rememberAnimClock(): Long {
    var ms by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) withFrameMillis { ms = System.currentTimeMillis() } }
    return ms
}

/** One animated sheet, its current frame fitted inside the modifier's size (aspect kept, bottom-centred). */
@Composable
fun AnimatedDecorFit(name: String, modifier: Modifier) {
    val img = rememberDecorAnim(name) ?: return
    val ms = rememberAnimClock()
    Canvas(modifier) {
        val (src, sz) = DecorAnimArt.cell(name, img, ms)
        val k = minOf(size.width / sz.width, size.height / sz.height)
        val w = sz.width * k; val h = sz.height * k
        drawImage(img, src, sz, IntOffset(((size.width - w) / 2).toInt(), (size.height - h).toInt()), IntSize(w.toInt(), h.toInt()),
            filterQuality = FilterQuality.Medium)
    }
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
    val hole = FRAME_HOLES[name] ?: FrameHole(0.52f, 0.506f, 0.545f)
    val s = portrait / hole.fraction
    AnimatedDecor(name, Modifier.align(androidx.compose.ui.Alignment.Center).requiredSize(s)
        .offset(x = s * (0.5f - hole.cx), y = s * (0.5f - hole.cy)))
}

/** Where a frame art's hole sits: the portrait's width over the art's width, and the hole's centre (0..1). */
data class FrameHole(val fraction: Float, val cx: Float, val cy: Float)

val FRAME_HOLES = mapOf(
    "frame_bull" to FrameHole(0.52f, 0.506f, 0.545f),
    "frame_heart" to FrameHole(0.625f, 0.5f, 0.5f),   // part 177
    "frame_fairy" to FrameHole(0.67f, 0.5f, 0.5f),    // part 178: the lantern hangs into the ring over the portrait
    "frame_jade" to FrameHole(0.564f, 0.5f, 0.5f),    // part 180: the dragon ring, its head on top
    "frame_zombie" to FrameHole(0.47f, 0.5f, 0.508f)   // part 201: stone and skull ring, the crowned skull on top
)

/**
 * An animated bubble drawn in slices so the bull head (top middle), the corners and the tail keep their shape while the
 * plain stretches between them grow. [xs] / [ys] are slice edges in the art's pixels; segments 1 and 3 of [xs] and
 * segment 1 of [ys] stretch. [scale] is dp per art pixel.
 */
/**
 * How a painted bubble is sliced and where its text sits. [rows] holds the slice edges for the top, middle and bottom
 * rows (art pixels, segments 1 and 3 stretch), so an ornament on top and a tail below can sit at different places.
 */
class BubbleSpec(val rows: List<IntArray>, val ys: IntArray, val scale: Dp,
                 val padStart: Dp, val padEnd: Dp, val padTop: Dp, val padBottom: Dp) {
    constructor(xs: IntArray, ys: IntArray, scale: Dp, padStart: Dp, padEnd: Dp, padTop: Dp, padBottom: Dp) :
        this(listOf(xs, xs, xs), ys, scale, padStart, padEnd, padTop, padBottom)
}

/** The slicing for each painted bubble's art. */
val BUBBLE_SPECS = mapOf(
    "bubble_bull" to BubbleSpec(intArrayOf(0, 62, 128, 192, 258, 320), intArrayOf(0, 52, 128, 173), 0.42.dp, 19.dp, 21.dp, 19.dp, 16.dp),
    // part 177: the winged heart sits top centre, the blade-point tail under the left side (320 x 194 per frame)
    "bubble_heart" to BubbleSpec(
        listOf(intArrayOf(0, 62, 93, 229, 260, 320), intArrayOf(0, 62, 93, 229, 260, 320), intArrayOf(0, 104, 180, 181, 260, 320)),
        intArrayOf(0, 68, 124, 194), 0.42.dp, 16.dp, 16.dp, 21.dp, 20.dp),
    // part 178: the winged lantern sits top centre, the curling vine tail at the bottom left (320 x 182 per frame)
    "bubble_fairy" to BubbleSpec(
        listOf(intArrayOf(0, 52, 128, 190, 268, 320), intArrayOf(0, 52, 128, 190, 268, 320), intArrayOf(0, 66, 180, 181, 268, 320)),
        intArrayOf(0, 40, 140, 182), 0.42.dp, 13.dp, 14.dp, 17.dp, 17.dp),
    // part 180: the dragon head sits top centre, the cloud-curl tail at the bottom left (320 x 175 per frame)
    "bubble_jade" to BubbleSpec(
        listOf(intArrayOf(0, 58, 128, 188, 262, 320), intArrayOf(0, 58, 128, 188, 262, 320), intArrayOf(0, 66, 180, 181, 258, 320)),
        intArrayOf(0, 58, 112, 175), 0.42.dp, 12.dp, 12.dp, 15.dp, 14.dp),
    // part 201: the glowing skull and vines at the top left, bone corner top right, the chain tail under the left third (320 x 170)
    "bubble_zombie" to BubbleSpec(
        listOf(intArrayOf(0, 125, 150, 175, 205, 320), intArrayOf(0, 125, 150, 175, 205, 320), intArrayOf(0, 60, 102, 130, 205, 320)),
        intArrayOf(0, 44, 126, 170), 0.42.dp, 12.dp, 12.dp, 16.dp, 16.dp)
)

fun bubbleSpec(name: String): BubbleSpec = BUBBLE_SPECS[name] ?: BUBBLE_SPECS.getValue("bubble_bull")

@Composable
fun AnimatedSliceBubble(name: String, spec: BubbleSpec, modifier: Modifier, mirror: Boolean = false) {
    val ys = spec.ys; val scale = spec.scale
    val img = rememberDecorAnim(name) ?: return
    val ms = rememberAnimClock()
    val d = LocalDensity.current
    Canvas(modifier.graphicsLayer { if (mirror) scaleX = -1f }) {
        val (src, sz) = DecorAnimArt.cell(name, img, ms)
        val k = with(d) { scale.toPx() }
        val w = size.width; val h = size.height
        // fixed columns keep their size (shrunk evenly if the bubble is narrower than they are); each row has its own
        val dxs = spec.rows.map { xs ->
            val fixedW = ((xs[1] - xs[0]) + (xs[3] - xs[2]) + (xs[5] - xs[4])) * k
            val kx = if (fixedW > w) w / fixedW * k else k
            val stretchSrc = ((xs[2] - xs[1]) + (xs[4] - xs[3])).coerceAtLeast(1)
            val extra = (w - fixedW.coerceAtMost(w)).coerceAtLeast(0f)
            val dx = FloatArray(6); dx[0] = 0f
            for (c in 0 until 5) {
                val sw = xs[c + 1] - xs[c]
                dx[c + 1] = dx[c] + if (c == 1 || c == 3) extra * sw / stretchSrc else sw * kx
            }
            dx
        }
        val fixedH = ((ys[1] - ys[0]) + (ys[3] - ys[2])) * k
        val ky = if (fixedH > h) h / fixedH * k else k
        val dy = floatArrayOf(0f, (ys[1] - ys[0]) * ky, h - (ys[3] - ys[2]) * ky, h)
        for (r in 0..2) for (c in 0..4) {
            val xs = spec.rows[r]; val dx = dxs[r]
            val dw = (dx[c + 1] - dx[c]).toInt(); val dh = (dy[r + 1] - dy[r]).toInt()
            if (dw <= 0 || dh <= 0) continue
            drawImage(img, IntOffset(src.x + xs[c], src.y + ys[r]), IntSize(xs[c + 1] - xs[c], ys[r + 1] - ys[r]),
                IntOffset(dx[c].toInt(), dy[r].toInt()), IntSize(dw + 1, dh + 1), filterQuality = FilterQuality.Medium)
        }
    }
}


