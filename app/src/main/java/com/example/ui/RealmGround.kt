package com.example.ui

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.data.DecalSet
import com.example.data.ISO_MAP_CONFIG
import com.example.data.IsoMath
import com.example.data.RealmDecals
import com.example.data.RealmTiles
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlin.math.floor

/**
 * The painted realm ground (part 101): tileable textures (assets/mapground) blended per pixel by terrain, with wavy
 * organic edges and sandy shores. Baked off the main thread into 15 x 15-tile chunks for close zoom and one whole-realm
 * bitmap (scenery painted in) for far zoom.
 */
class GroundTextures(val size: Int, val px: Array<IntArray>) {
    companion object {
        const val DIRT = 0; const val SAND = 1; const val WATER = 2; const val LAVA = 3; const val SAVANNA = 4; const val GRASS = 5
        // part 213: the new painted set (forest floor, rocky ground, the Black Soil, flower meadow)
        const val FOREST = 6; const val ROCKY = 7; const val BLACKSOIL = 8; const val MEADOW = 9
        /** Not a texture: grass with drifts of flower meadow through it (part 213). */
        const val MEADOW_MIX = 100
        private val NAMES = listOf("dirt", "sand", "water", "lava", "savanna", "grass", "forest", "rocky", "blacksoil", "meadow")
        val COUNT: Int get() = NAMES.size

        fun load(assets: AssetManager, size: Int = 512): GroundTextures? = runCatching {
            GroundTextures(size, Array(NAMES.size) { i ->
                val src = assets.open("mapground/tex_${NAMES[i]}.webp").use { BitmapFactory.decodeStream(it) }!!
                val b = if (src.width == size) src else Bitmap.createScaledBitmap(src, size, size, true)
                IntArray(size * size).also { b.getPixels(it, 0, size, 0, 0, size, size) }
            })
        }.getOrNull()
    }

    /** A smaller copy for the far-zoom bake (less shimmer). */
    fun scaled(to: Int): GroundTextures = GroundTextures(to, Array(px.size) { i ->
        val b = Bitmap.createBitmap(px[i], size, size, Bitmap.Config.ARGB_8888)
        val s = Bitmap.createScaledBitmap(b, to, to, true)
        IntArray(to * to).also { s.getPixels(it, 0, to, 0, 0, to, to) }
    })
}

object GroundBaker {
    /** World units one texture repeat covers (4 tiles wide). */
    const val TEX_WORLD = 512f
    /** Chunk: 15 x 15 tiles; its bounding box is 1920 x 960 world units. */
    const val CHUNK = 15
    const val CHUNK_W = CHUNK * ISO_MAP_CONFIG.TILE_WIDTH
    const val CHUNK_H = CHUNK * ISO_MAP_CONFIG.TILE_HEIGHT
    /** Chunk bitmap px per world unit (48 px a tile). */
    const val CHUNK_PX = 0.375f
    /** Whole-realm bitmap px per world unit (10/3 px a tile: 3000 x 1500 px for the 900 x 900 realm, part 169). */
    const val FAR_PX = (10f / 3f) / ISO_MAP_CONFIG.TILE_WIDTH
    const val CHUNKS = ISO_MAP_CONFIG.GRID_SIZE / CHUNK

    private fun texOf(t: Int): Int = when (t) {
        ISO_MAP_CONFIG.T_GRASS -> GroundTextures.SAVANNA
        ISO_MAP_CONFIG.T_MEADOW -> GroundTextures.MEADOW_MIX
        ISO_MAP_CONFIG.T_FOREST -> GroundTextures.FOREST
        ISO_MAP_CONFIG.T_DIRT -> GroundTextures.DIRT
        ISO_MAP_CONFIG.T_ROCK -> GroundTextures.ROCKY
        ISO_MAP_CONFIG.T_SNOW -> GroundTextures.SAND
        ISO_MAP_CONFIG.T_WATER -> GroundTextures.WATER
        ISO_MAP_CONFIG.T_LAVA -> GroundTextures.LAVA
        ISO_MAP_CONFIG.T_MARSH -> GroundTextures.BLACKSOIL
        else -> GroundTextures.SAVANNA
    }
    /** Brightness per terrain, x256 (part 213: the new textures carry their own colour; snow stays lighter). */
    private fun tintOf(t: Int): Int = when (t) {
        ISO_MAP_CONFIG.T_SNOW -> 290
        ISO_MAP_CONFIG.T_MARSH -> 215           // the Black Soil: a touch darker still
        else -> 256
    }

    private fun hash(x: Int, y: Int): Int {
        var h = x * 374761393 + y * 668265263
        h = (h xor (h ushr 13)) * 1274126177
        return h xor (h ushr 16)
    }
    /** Smooth value noise 0..1. */
    private fun noise(x: Float, y: Float): Float {
        val xi = floor(x).toInt(); val yi = floor(y).toInt()
        val fx = x - xi; val fy = y - yi
        val u = fx * fx * (3 - 2 * fx); val v = fy * fy * (3 - 2 * fy)
        fun h(a: Int, b: Int) = (hash(a, b) and 0xffff) / 65535f
        val a = h(xi, yi) + (h(xi + 1, yi) - h(xi, yi)) * u
        val b = h(xi, yi + 1) + (h(xi + 1, yi + 1) - h(xi, yi + 1)) * u
        return a + (b - a) * v
    }

    /** Part 211: 0 below [lo], 1 above [hi], smooth between. */
    private fun smoothstep(lo: Float, hi: Float, x: Float): Float {
        val t = ((x - lo) / (hi - lo)).coerceIn(0f, 1f); return t * t * (3 - 2 * t)
    }

    /** Part 211: a texture's colour at (u, v) texels, wrapping; bilinear when [smooth], nearest otherwise. */
    fun sample(px: IntArray, ts: Int, u: Float, v: Float, smooth: Boolean): Int {
        if (!smooth) {
            var iu = floor(u).toInt() % ts; if (iu < 0) iu += ts
            var iv = floor(v).toInt() % ts; if (iv < 0) iv += ts
            return px[iv * ts + iu]
        }
        val fu = u - 0.5f; val fv = v - 0.5f
        val u0 = floor(fu).toInt(); val v0 = floor(fv).toInt(); val au = fu - u0; val av = fv - v0
        var x0 = u0 % ts; if (x0 < 0) x0 += ts; val x1 = if (x0 + 1 == ts) 0 else x0 + 1
        var y0 = v0 % ts; if (y0 < 0) y0 += ts; val y1 = if (y0 + 1 == ts) 0 else y0 + 1
        val c00 = px[y0 * ts + x0]; val c10 = px[y0 * ts + x1]; val c01 = px[y1 * ts + x0]; val c11 = px[y1 * ts + x1]
        fun ch(sh: Int): Int {
            val a = ((c00 shr sh) and 0xFF) + (((c10 shr sh) and 0xFF) - ((c00 shr sh) and 0xFF)) * au
            val b = ((c01 shr sh) and 0xFF) + (((c11 shr sh) and 0xFF) - ((c01 shr sh) and 0xFF)) * au
            return (a + (b - a) * av + 0.5f).toInt().coerceIn(0, 255)
        }
        return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }

    /** Part 211: mixes two colours, [m] of the way from [a] to [b]. */
    fun mix(a: Int, b: Int, m: Float): Int {
        if (m <= 0f) return a
        if (m >= 1f) return b
        fun ch(sh: Int): Int { val x = (a shr sh) and 0xFF; return (x + (((b shr sh) and 0xFF) - x) * m + 0.5f).toInt() }
        return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }

    // part 211: the second look at each texture, turned and enlarged, so its pattern never lines up in a grid
    private const val ROT_COS = 0.7986f; private const val ROT_SIN = 0.6018f; private const val ROT_SCALE = 0.61f

    /**
     * Fill [out] (w x h, row by row) with the ground for the world rectangle starting at (x0, y0), [unitsPerPx] world
     * units a pixel. The 4 nearest tile centres are blended (weights sharpened, centres wobbled by noise), so edges
     * between terrains are soft and wavy, never diamond steps. Land touching water turns to sand.
     * Part 211: each texture is mixed in wide patches with a turned, enlarged copy of itself and the land gets broad
     * light and dark patches, so no repeat shows; [smooth] samples bilinearly (the sharp close-up chunks).
     */
    fun bake(tiles: RealmTiles, tex: GroundTextures, x0: Float, y0: Float, unitsPerPx: Float, w: Int, h: Int, out: IntArray,
             smooth: Boolean = false) {
        val n = ISO_MAP_CONFIG.GRID_SIZE; val ts = tex.size; val texK = ts / TEX_WORLD
        val ct = IntArray(4); val wt = FloatArray(4)
        val memoTex = IntArray(4); val memoCol = IntArray(4)
        // part 216: the slow-changing noise (edge wobble, texture mix, light patches, flower drifts) is worked out on a
        // coarse grid at most 32 world units apart and blended in between: the same look at a fraction of the cost
        val step = (32f / unitsPerPx).toInt().coerceIn(1, 8)
        val cw = w / step + 2; val ch = h / step + 2
        val fWu = FloatArray(cw * ch); val fWv = FloatArray(cw * ch); val fM = FloatArray(cw * ch)
        val fLum = FloatArray(cw * ch); val fFl = FloatArray(cw * ch)
        for (cy in 0 until ch) for (cx in 0 until cw) {
            val wx = x0 + (cx * step + 0.5f) * unitsPerPx; val wy = y0 + (cy * step + 0.5f) * unitsPerPx
            val gx = IsoMath.gridXOf(wx, wy); val gy = IsoMath.gridYOf(wx, wy)
            val q = cy * cw + cx
            fWu[q] = noise(gx * 0.9f, gy * 0.9f); fWv[q] = noise(gx * 0.9f + 31.7f, gy * 0.9f + 17.3f)
            fM[q] = noise(wx / 640f, wy / 320f); fLum[q] = noise(wx / 1100f + 71f, wy / 550f + 13f)
            fFl[q] = noise(wx / 900f + 5.3f, wy / 450f + 9.1f)
        }
        for (py in 0 until h) {
            val wy = y0 + (py + 0.5f) * unitsPerPx
            val cy0 = py / step; val ay = (py - cy0 * step).toFloat() / step
            for (px in 0 until w) {
                val wx = x0 + (px + 0.5f) * unitsPerPx
                val cx0 = px / step; val ax = (px - cx0 * step).toFloat() / step
                val q00 = cy0 * cw + cx0; val q10 = q00 + 1; val q01 = q00 + cw; val q11 = q01 + 1
                val w00 = (1 - ax) * (1 - ay); val w10 = ax * (1 - ay); val w01 = (1 - ax) * ay; val w11 = ax * ay
                val gxF = IsoMath.gridXOf(wx, wy); val gyF = IsoMath.gridYOf(wx, wy)
                // texture coordinates: the ground plane seen at the map's angle (squashed 2:1)
                val tu = wx * texK; val tv = wy * 2f * texK
                val tu2 = (tu * ROT_COS - tv * ROT_SIN) * ROT_SCALE + 137f; val tv2 = (tu * ROT_SIN + tv * ROT_COS) * ROT_SCALE + 59f
                val m = smoothstep(0.38f, 0.62f, fM[q00] * w00 + fM[q10] * w10 + fM[q01] * w01 + fM[q11] * w11)
                val lum = 0.9f + 0.2f * (fLum[q00] * w00 + fLum[q10] * w10 + fLum[q01] * w01 + fLum[q11] * w11)
                val flowersNoise = fFl[q00] * w00 + fFl[q10] * w10 + fFl[q01] * w01 + fFl[q11] * w11
                if (gxF < 0f || gyF < 0f || gxF >= n || gyF >= n) {
                    val wp = tex.px[GroundTextures.WATER]
                    out[py * w + px] = shade(mix(sample(wp, ts, tu, tv, smooth), sample(wp, ts, tu2, tv2, smooth), m), 170)
                    continue
                }
                val u = gxF - 0.5f + (fWu[q00] * w00 + fWu[q10] * w10 + fWu[q01] * w01 + fWu[q11] * w11 - 0.5f) * 0.7f
                val v = gyF - 0.5f + (fWv[q00] * w00 + fWv[q10] * w10 + fWv[q01] * w01 + fWv[q11] * w11 - 0.5f) * 0.7f
                val i0 = floor(u).toInt(); val j0 = floor(v).toInt(); val fu = u - i0; val fv = v - j0
                var water = false; var land = false
                for (k in 0 until 4) {
                    val t = tiles.terrainAt(i0 + (k and 1), j0 + (k shr 1)); ct[k] = t
                    if (t == ISO_MAP_CONFIG.T_WATER) water = true else land = true
                    val a = if (k and 1 == 0) 1 - fu else fu; val b = if (k shr 1 == 0) 1 - fv else fv
                    val ww = a * b; wt[k] = ww * ww * ww
                }
                var r = 0f; var g = 0f; var b = 0f; var sum = 0f
                var memoN = 0
                for (k in 0 until 4) {
                    val t = ct[k]
                    val texId = if (water && land && t != ISO_MAP_CONFIG.T_WATER && t != ISO_MAP_CONFIG.T_LAVA && t != ISO_MAP_CONFIG.T_ROCK)
                        GroundTextures.SAND else texOf(t)
                    // the same texture at the same spot is the same colour: work it out once a pixel
                    var c = 0; var found = false
                    for (q in 0 until memoN) if (memoTex[q] == texId) { c = memoCol[q]; found = true; break }
                    if (!found) {
                        c = if (texId == GroundTextures.MEADOW_MIX) {
                            // part 213: grass with wide drifts of wildflowers
                            val gp = tex.px[GroundTextures.GRASS]; val fp = tex.px[GroundTextures.MEADOW]
                            val grass = mix(sample(gp, ts, tu, tv, smooth), sample(gp, ts, tu2, tv2, smooth), m)
                            val flowers = mix(sample(fp, ts, tu, tv, smooth), sample(fp, ts, tu2, tv2, smooth), m)
                            mix(grass, flowers, smoothstep(0.48f, 0.68f, flowersNoise))
                        } else {
                            val tp = tex.px[texId]
                            mix(sample(tp, ts, tu, tv, smooth), sample(tp, ts, tu2, tv2, smooth), m)
                        }
                        memoTex[memoN] = texId; memoCol[memoN] = c; memoN++
                    }
                    val tint = tintOf(t) / 256f * lum; val ww = wt[k]
                    r += ((c shr 16) and 0xFF) * tint * ww; g += ((c shr 8) and 0xFF) * tint * ww; b += (c and 0xFF) * tint * ww; sum += ww
                }
                if (sum <= 0f) sum = 1f
                out[py * w + px] = (0xFF shl 24) or (clamp(r / sum) shl 16) or (clamp(g / sum) shl 8) or clamp(b / sum)
            }
        }
    }
    private fun clamp(v: Float): Int = v.toInt().coerceIn(0, 255)
    private fun shade(c: Int, k: Int): Int = (0xFF shl 24) or
        ((((c shr 16) and 0xFF) * k shr 8) shl 16) or ((((c shr 8) and 0xFF) * k shr 8) shl 8) or (((c and 0xFF) * k) shr 8)

    /** World x / y of chunk (cx, cy)'s bounding box. */
    fun chunkX(cx: Int, cy: Int): Float = (cx - cy - 1) * CHUNK * ISO_MAP_CONFIG.HALF_W
    fun chunkY(cx: Int, cy: Int): Float = (cx + cy) * CHUNK * ISO_MAP_CONFIG.HALF_H

    fun bakeChunk(tiles: RealmTiles, tex: GroundTextures, cx: Int, cy: Int): ImageBitmap {
        val w = (CHUNK_W * CHUNK_PX).toInt(); val h = (CHUNK_H * CHUNK_PX).toInt()
        val px = IntArray(w * h)
        bake(tiles, tex, chunkX(cx, cy), chunkY(cx, cy), 1f / CHUNK_PX, w, h, px)
        return Bitmap.createBitmap(px, w, h, Bitmap.Config.RGB_565).asImageBitmap()
    }

    /**
     * Part 211: a sharp close-up chunk at [pxPerUnit] (Medium 0.6, High 1.0, the textures' own detail), sampled
     * smoothly; full colour when [fullColour] (High), so no banding.
     */
    fun bakeFineChunk(tiles: RealmTiles, tex: GroundTextures, cx: Int, cy: Int, pxPerUnit: Float, fullColour: Boolean): ImageBitmap {
        val w = (CHUNK_W * pxPerUnit).toInt(); val h = (CHUNK_H * pxPerUnit).toInt()
        val px = IntArray(w * h)
        bake(tiles, tex, chunkX(cx, cy), chunkY(cx, cy), 1f / pxPerUnit, w, h, px, smooth = true)
        return Bitmap.createBitmap(px, w, h, if (fullColour) Bitmap.Config.ARGB_8888 else Bitmap.Config.RGB_565).asImageBitmap()
    }

    /** The whole realm, 10/3 px a tile, with its mountains and woods painted in (far zoom). */
    fun bakeFar(tiles: RealmTiles, tex: GroundTextures, decals: DecalSet?, decalArt: Map<Int, Bitmap>): ImageBitmap {
        val n = ISO_MAP_CONFIG.GRID_SIZE
        val w = (n * ISO_MAP_CONFIG.TILE_WIDTH * FAR_PX).toInt(); val h = (n * ISO_MAP_CONFIG.TILE_HEIGHT * FAR_PX).toInt()
        val px = IntArray(w * h)
        bake(tiles, tex, -n * ISO_MAP_CONFIG.HALF_W, 0f, 1f / FAR_PX, w, h, px)
        // a mutable bitmap: the scenery is painted onto it below (createBitmap(int[]) gives an immutable one)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        bmp.setPixels(px, 0, w, 0, 0, w, h)
        if (decals != null) {
            val c = android.graphics.Canvas(bmp); val paint = android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)
            val dst = android.graphics.RectF()
            for (i in decals.drawOrder) {
                val art = decalArt[decals.sprite[i]] ?: continue
                if (RealmDecals.isDetail(decals.sprite[i])) continue   // little plants don't show this far out
                if (decals.sprite[i] >= 4 && i % 3 != 0) continue    // part 169: a third of the trees is plenty at 3 px a tile
                val dw = decals.width[i] * FAR_PX; val dh = dw * art.height / art.width
                val x = (IsoMath.worldX(decals.gx[i], decals.gy[i]) + n * ISO_MAP_CONFIG.HALF_W) * FAR_PX
                val y = IsoMath.worldY(decals.gx[i], decals.gy[i]) * FAR_PX
                val ay = RealmDecals.anchorY(decals.sprite[i])
                dst.set(x - dw / 2, y - dh * ay, x + dw / 2, y + dh * (1 - ay))
                c.drawBitmap(art, null, dst, paint)
            }
        }
        return bmp.copy(Bitmap.Config.RGB_565, false).asImageBitmap().also { lastFar = it }
    }

    /** Part 212: the last whole-realm picture baked, which the World map shows. */
    @Volatile var lastFar: ImageBitmap? = null
}

/**
 * Close-zoom ground chunks, baked on demand (two at a time) and kept in a small LRU. [version] ticks when a chunk
 * arrives so the map redraws. Part 211: a second, sharper tier for the closest zooms on Medium and High, sized by
 * the graphics level (dropped and re-baked when the level changes); the regular chunk shows until it's ready.
 */
class GroundChunkCache(private val tiles: RealmTiles, private val tex: GroundTextures, private val scope: CoroutineScope,
                       private val capacity: Int = 48) {
    val version = mutableIntStateOf(0)
    private val ready = object : LinkedHashMap<Int, ImageBitmap>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, ImageBitmap>?) = size > capacity
    }
    private val pending = HashSet<Int>()
    private val gate = Semaphore(2)
    // part 216: the sharp chunks bake on most of the phone's cores, so close-up ground sharpens quickly
    private val fineGate = Semaphore(GroundDetail.fineWorkers(Runtime.getRuntime().availableProcessors()))

    private var fineCap = 16
    private val fine = object : LinkedHashMap<Int, ImageBitmap>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, ImageBitmap>?) = size > fineCap
    }
    private val finePending = HashSet<Int>()
    @Volatile private var fineLevel: Quality? = null

    /** The chunk if baked; otherwise starts baking it and returns null (draw the far map under it meanwhile). */
    fun get(cx: Int, cy: Int): ImageBitmap? {
        val key = cy * GroundBaker.CHUNKS + cx
        synchronized(ready) { ready[key]?.let { return it } }
        synchronized(pending) { if (!pending.add(key)) return null }
        scope.launch(Dispatchers.Default) {
            // a chunk that fails to bake is simply left out: the far map shows under it
            val bmp = runCatching { gate.withPermit { GroundBaker.bakeChunk(tiles, tex, cx, cy) } }.getOrNull()
            if (bmp != null) synchronized(ready) { ready[key] = bmp }
            if (bmp != null) synchronized(pending) { pending.remove(key) }   // a failed one stays "pending": no retry every frame
            version.intValue++
        }
        return null
    }

    /** Part 216: starts the sharp chunk baking ahead of need (zooming in, or just off screen); draws nothing. */
    fun prefetchFine(cx: Int, cy: Int) {
        if (cx < 0 || cy < 0 || cx >= GroundBaker.CHUNKS || cy >= GroundBaker.CHUNKS) return
        if (GroundDetail.finePx(Gfx.level) > 0f) getFine(cx, cy)
    }

    /** Part 211: the sharp chunk if this level has one and it's baked (starting it if not); else the regular one. */
    fun getFine(cx: Int, cy: Int): ImageBitmap? {
        val level = Gfx.level
        val ppu = GroundDetail.finePx(level)
        if (ppu <= 0f) return get(cx, cy)
        if (fineLevel != level) {
            synchronized(fine) { fine.clear(); fineCap = GroundDetail.fineCapacity(level) }
            synchronized(finePending) { finePending.clear() }
            fineLevel = level
        }
        val key = cy * GroundBaker.CHUNKS + cx
        synchronized(fine) { fine[key]?.let { return it } }
        val startBake = synchronized(finePending) { finePending.add(key) }
        if (startBake) scope.launch(Dispatchers.Default) {
            val bmp = runCatching {
                fineGate.withPermit {
                    if (fineLevel != level) null   // the level changed while it waited
                    else GroundBaker.bakeFineChunk(tiles, tex, cx, cy, ppu, GroundDetail.fullColour(level))
                }
            }.getOrNull()
            if (bmp != null && fineLevel == level) {
                synchronized(fine) { fine[key] = bmp }
                synchronized(finePending) { finePending.remove(key) }
                version.intValue++
            }
        }
        return get(cx, cy)
    }
}

/** Part 211: how sharp the close-up ground is at each graphics level. */
object GroundDetail {
    /** Screen pixels per world unit at which the sharp chunks take over from the regular ones. */
    const val FINE_FROM_SCALE = 0.5f

    /** Pixels per world unit of the sharp chunks; 0 = none (Low keeps the regular ones). */
    fun finePx(level: Quality): Float = when (level) { Quality.LOW -> 0f; Quality.MEDIUM -> 0.6f; Quality.HIGH -> 0.85f }

    /** Part 216: start baking sharp chunks a little before they're drawn (zooming in). */
    const val PREFETCH_FROM_SCALE = 0.36f

    /** Part 216: how many sharp chunks bake at once: all but two cores, 2 to 6. */
    fun fineWorkers(cores: Int): Int = (cores - 2).coerceIn(2, 6)

    /** Full colour (no banding) on High. */
    fun fullColour(level: Quality): Boolean = level == Quality.HIGH

    /** How many sharp chunks to keep: a screenful, the ring around it and a bit of panning; about 120 MB at most on High. */
    fun fineCapacity(level: Quality): Int = if (level == Quality.HIGH) 22 else 28

    /** Bytes one sharp chunk takes. */
    fun chunkBytes(level: Quality): Long {
        val p = finePx(level)
        val px = (GroundBaker.CHUNK_W * p).toLong() * (GroundBaker.CHUNK_H * p).toLong()
        return px * if (fullColour(level)) 4 else 2
    }
}
