package com.example.ui

import com.example.data.Decor
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.data.DecalSet
import com.example.data.EntityKind
import com.example.data.RealmDecals
import com.example.data.ISO_MAP_CONFIG
import com.example.data.IsoCamera
import com.example.data.IsoMath
import com.example.data.LodTier
import com.example.data.RealmTiles
import com.example.data.RealmScene

/** How one entity looks, precomputed when the data changes (never in the draw loop). */
class EntityVisual(
    val main: Color,
    val accent: Color = main,
    /** Name plate (cities, fortresses, bosses, landmarks); null = none. */
    val label: String? = null,
    /** Small "Lv X" pill (monsters, resources). */
    val pill: String? = null,
    val level: Int = 1,
    /** 0..1 for an HP / walls bar, or -1 for none. */
    val hp: Float = -1f,
    /** Shown in the strategic view; null = hidden there. */
    val pin: PinGlyph? = null,
    /** City tier 1-3, landmark spire height, etc. */
    val n1: Int = 1,
    val flags: Int = 0,
    /** Painted sprite (assets/mapsprites/<name>.webp), its width in world units and ground anchor (part 101). */
    val sprite: String? = null,
    val spriteW: Float = 0f,
    val anchorY: Float = 0.72f,
    /** Level shield + name under it, like "14 Orc" (monsters, resource fields, bosses). */
    val tag: String? = null,
    val tagColor: Color = Color(0xFFF2B33D),
    /** Wings sprite drawn behind the castle (Decorate, part 142); null = none. */
    val wings: String? = null,
    /** Glow ring under a skinned castle (part 142); null = none. */
    val aura: Color? = null,
    /** Part 202: a landing effect playing since [landStartMs] (map clock); null = none. */
    val landing: com.example.data.LandingSpec? = null,
    val landStartMs: Long = 0L
) {
    fun has(f: Int) = flags and f != 0
    companion object {
        const val MINE = 1; const val ALLY = 2; const val SHIELD = 4; const val LOCKED = 8
        const val BESIEGED = 16; const val ARRIVING = 32; const val DEPLETED = 64; const val MAJOR = 128
    }
}

/** A march (or scout) on the map: grid points of its two ends and its timing. */
class MarchVisual(
    val fromGx: Float, val fromGy: Float, val toGx: Float, val toGy: Float,
    val color: Color, val startMs: Long, val endMs: Long,
    /** "MM:SS" timer is drawn in the tactical view for these. */
    val timed: Boolean, val avatar: Boolean = true,
    /** Part 171: the gates passed on the way (x, y pairs in squares), so the line bends through them. */
    via: FloatArray = NO_VIA,
    /** Part 204: the walking army sheet (decoranim) drawn at the head; null = the arrow. */
    val sprite: String? = null,
    /** Part 239: the troop kind of each soldier in the squad, front to back, from what was sent. */
    val troops: List<com.example.data.MarchSquad.Troop>? = null,
    /** Part 243: the march this draws ("" for scouts and demo marches), so a tap on the army finds it. */
    val id: String = ""
) {
    /** The path: from, each gate, to. [cum] = length walked at each point. */
    val px: FloatArray = FloatArray(2 + via.size / 2).also { a -> a[0] = fromGx; for (k in 0 until via.size / 2) a[k + 1] = via[2 * k]; a[a.size - 1] = toGx }
    val py: FloatArray = FloatArray(2 + via.size / 2).also { a -> a[0] = fromGy; for (k in 0 until via.size / 2) a[k + 1] = via[2 * k + 1]; a[a.size - 1] = toGy }
    val cum: FloatArray = FloatArray(px.size).also { c -> for (k in 1 until px.size) c[k] = c[k - 1] + kotlin.math.hypot(px[k] - px[k - 1], py[k] - py[k - 1]) }
    val total: Float get() = cum[cum.size - 1]

    fun progress(nowMs: Long): Float = ((nowMs - startMs).toFloat() / (endMs - startMs).coerceAtLeast(1L)).coerceIn(0f, 1f)

    /** Where the march is at fraction [t] of the trip: out[0..1] = x, y; out[2..3] = the direction it's heading. */
    fun at(t: Float, out: FloatArray) {
        val d = t * total
        var k = 0
        while (k < px.size - 2 && cum[k + 1] < d) k++
        val len = (cum[k + 1] - cum[k]).coerceAtLeast(1e-4f); val f = ((d - cum[k]) / len).coerceIn(0f, 1f)
        out[0] = px[k] + (px[k + 1] - px[k]) * f; out[1] = py[k] + (py[k + 1] - py[k]) * f
        out[2] = px[k + 1] - px[k]; out[3] = py[k + 1] - py[k]
    }

    companion object { val NO_VIA = FloatArray(0) }
}

/** Everything the realm canvas needs for one frame. */
class RealmFrame(
    val grid: RealmTiles,
    /** Whole-realm ground: painted (part 101) or the flat fallback. */
    val ground: ImageBitmap?,
    /** Close-zoom painted ground chunks; null = no textures, use [ground] / vector tiles. */
    val chunks: GroundChunkCache?,
    val decals: DecalSet?,
    val decalArt: Array<ImageBitmap?>,
    val sprites: Map<String, ImageBitmap>,
    val scene: RealmScene,
    val visuals: Array<EntityVisual>,
    val territory: TerritoryPaths?,
    val territoryColors: Array<Color>,
    val marches: List<MarchVisual>,
    val selected: Int,
    /** Teleport placement (part 129): the see-through castle and its green / red footprint squares. */
    val ghost: TeleportGhost? = null,
    /** part 184: building sites, cut-off banners, turrets and the banner placement ghost */
    val marks: List<TurfMark> = emptyList()
)

/** A castle being placed: top-left square [gx], [gy] of an [n] x [n] footprint; [ok] per square, row by row. */
class TeleportGhost(val gx: Int, val gy: Int, val n: Int, val ok: BooleanArray, val sprite: String?, val spriteW: Float, val anchorY: Float)

/** Green / red diamonds under the footprint, then the castle at half strength. World space. */
/**
 * Part 164: "a bigger-looking realm". Every sprite is drawn to fit its own footprint (a castle sits on its 2 x 2 base
 * instead of spilling over the neighbours), so the ground between things shows and the map reads larger.
 */
fun fitSpriteW(kind: EntityKind, spriteW: Float, n: Int): Float {
    val base = n * ISO_MAP_CONFIG.TILE_WIDTH
    val k = when (kind) {
        EntityKind.CITY, EntityKind.FORTRESS, EntityKind.CAMP -> 1.0f
        EntityKind.RESOURCE, EntityKind.MONSTER -> 1.1f
        else -> 1.05f
    }
    return kotlin.math.min(spriteW, base * k)
}

fun DrawScope.drawTeleportGhost(frame: RealmFrame, g: TeleportGhost, px: Float, pulse: Float) {
    val good = Color(0xFF3FD07A); val bad = Color(0xFFE0402A)
    for (dy in 0 until g.n) for (dx in 0 until g.n) {
        val x = (g.gx + dx).toFloat(); val y = (g.gy + dy).toFloat()
        val path = Path().apply {
            moveTo(IsoMath.worldX(x, y), IsoMath.worldY(x, y))
            lineTo(IsoMath.worldX(x + 1, y), IsoMath.worldY(x + 1, y))
            lineTo(IsoMath.worldX(x + 1, y + 1), IsoMath.worldY(x + 1, y + 1))
            lineTo(IsoMath.worldX(x, y + 1), IsoMath.worldY(x, y + 1))
            close()
        }
        val c = if (g.ok.getOrElse(dy * g.n + dx) { false }) good else bad
        drawPath(path, c.copy(alpha = 0.38f + 0.12f * pulse))
        drawPath(path, c, style = Stroke(2.5f * px * 2f))
    }
    val cx = footCx(g.gx, g.gy, g.n); val cy = footCy(g.gx, g.gy, g.n)
    val art = g.sprite?.let { frame.sprites[it] } ?: return
    val (src, srcSize) = DecorAnimArt.cell(g.sprite, art, 0L)
    val dw = fitSpriteW(EntityKind.CITY, g.spriteW, g.n); val dh = dw * srcSize.height / srcSize.width
    drawImage(art, src, srcSize, IntOffset((cx - dw / 2).toInt(), (cy - dh * g.anchorY).toInt()),
        IntSize(dw.toInt(), dh.toInt()), alpha = 0.55f, filterQuality = FilterQuality.Low)
}

/** Vector ground (and grid) from this zoom up; the baked bitmap below it. */
private const val VECTOR_GROUND_ZOOM = 0.5f
/** Painted ground chunks from this zoom up; the whole-realm painting below it. */
private const val CHUNK_ZOOM = 0.32f

/**
 * Draws the realm in the spec's 7 layers. 1–5 in world space under one camera transform:
 * terrain, territory, ground decals and march lines, Y-sorted entities (with marching avatars), [fog: later part].
 * 6–7 in screen space so they stay crisp: strategic pins, then labels / HP bars / timers.
 */
fun DrawScope.drawRealmIso(painter: IsoPainter, frame: RealmFrame, camera: IsoCamera, density: Float, nowMs: Long,
                           measurer: TextMeasurer) {
    val w = size.width; val h = size.height
    val s = camera.scale(density)
    val ox = w / 2f - camera.centerX * s; val oy = h / 2f - camera.centerY * s
    val tier = LodTier.of(camera.zoom)
    val win = camera.visibleGrid(w, h, density, painter.window)
    val x0 = win[0]; val x1 = win[1]; val y0 = win[2]; val y1 = win[3]
    val grid = frame.grid; val scene = frame.scene; val vis = frame.visuals
    val p = painter.path
    val pulse = (nowMs % 1600L) / 1600f
    val bob = kotlin.math.sin(nowMs / 300.0).toFloat() * 4f
    val px = 1f / s                                     // one screen pixel in world units

    drawRect(Color(0xFF14283C))                         // the sea beyond the realm

    withTransform({ translate(ox, oy); scale(s, s, Offset.Zero) }) {
        // 1. terrain: the painted far map underneath, sharp chunks on top when close enough
        val g = frame.ground
        val painted = frame.chunks != null
        if (g != null && (painted || camera.zoom < VECTOR_GROUND_ZOOM)) {
            val n = ISO_MAP_CONFIG.GRID_SIZE
            drawImage(g, IntOffset.Zero, IntSize(g.width, g.height),
                dstOffset = IntOffset((-n * ISO_MAP_CONFIG.HALF_W).toInt(), 0),
                dstSize = IntSize((n * ISO_MAP_CONFIG.TILE_WIDTH).toInt(), (n * ISO_MAP_CONFIG.TILE_HEIGHT).toInt()),
                filterQuality = FilterQuality.Medium)
        }
        if (painted && camera.zoom >= CHUNK_ZOOM) {
            val cache = frame.chunks!!
            val c0x = (x0 / GroundBaker.CHUNK).coerceAtLeast(0); val c1x = (x1 / GroundBaker.CHUNK).coerceAtMost(GroundBaker.CHUNKS - 1)
            val c0y = (y0 / GroundBaker.CHUNK).coerceAtLeast(0); val c1y = (y1 / GroundBaker.CHUNK).coerceAtMost(GroundBaker.CHUNKS - 1)
            val vl = -ox / s; val vt = -oy / s; val vr = (w - ox) / s; val vb = (h - oy) / s
            for (cy in c0y..c1y) for (cx in c0x..c1x) {
                val bx = GroundBaker.chunkX(cx, cy); val by = GroundBaker.chunkY(cx, cy)
                if (bx > vr || by > vb || bx + GroundBaker.CHUNK_W < vl || by + GroundBaker.CHUNK_H < vt) continue
                if (s >= GroundDetail.PREFETCH_FROM_SCALE && s < GroundDetail.FINE_FROM_SCALE) cache.prefetchFine(cx, cy)   // part 216
                val img = (if (s >= GroundDetail.FINE_FROM_SCALE) cache.getFine(cx, cy) else cache.get(cx, cy)) ?: continue   // part 211
                drawImage(img, IntOffset.Zero, IntSize(img.width, img.height), IntOffset(bx.toInt(), by.toInt()),
                    IntSize(GroundBaker.CHUNK_W.toInt(), GroundBaker.CHUNK_H.toInt()), filterQuality = Gfx.ground)
            }
            // part 216: bake the sharp ring just off screen too, so panning finds it ready
            if (s >= GroundDetail.FINE_FROM_SCALE && (c1x - c0x + 3) * (c1y - c0y + 3) <= GroundDetail.fineCapacity(Gfx.level)) {
                for (cx in c0x - 1..c1x + 1) { cache.prefetchFine(cx, c0y - 1); cache.prefetchFine(cx, c1y + 1) }
                for (cy in c0y..c1y) { cache.prefetchFine(c0x - 1, cy); cache.prefetchFine(c1x + 1, cy) }
            }
        } else if (!painted && camera.zoom >= VECTOR_GROUND_ZOOM) {
            drawIsoGround(painter, grid, x0, x1, y0, y1, gridLines = tier == LodTier.TACTICAL, lineWorld = px)
            if (tier == LodTier.TACTICAL) drawIsoTerrainRelief(painter, grid, x0, x1, y0, y1)
        }

        // 1b. living water (part 212): glints and surf on the water squares in view
        if (tier != LodTier.STRATEGIC) drawLivingWater(grid, x0, x1, y0, y1, -ox / s, -oy / s, (w - ox) / s, (h - oy) / s, nowMs, tier == LodTier.TACTICAL)

        // 2. territory: fills + perimeter-only borders
        frame.territory?.let {
            val a = if (tier == LodTier.STRATEGIC) ISO_MAP_CONFIG.TERRITORY_FILL_ALPHA_STRATEGIC else ISO_MAP_CONFIG.TERRITORY_FILL_ALPHA
            drawTerritory(it, frame.territoryColors, a, (ISO_MAP_CONFIG.TERRITORY_EDGE_DP * density * px * 1.6f).coerceAtLeast(3f))
        }
        drawTurfMarks(frame.marks, (ISO_MAP_CONFIG.TERRITORY_EDGE_DP * density * px * 1.6f).coerceAtLeast(3f))   // part 184

        // 3. ground decals: selection ring, march lines
        if (frame.selected in 0 until scene.count) {
            val i = frame.selected; val n = scene.size[i]
            drawIsoRing(footCx(scene.gx[i], scene.gy[i], n), footCy(scene.gx[i], scene.gy[i], n), n * ISO_MAP_CONFIG.HALF_W * 1.3f,
                Color(0xFFF2C14E).copy(alpha = 0.6f + 0.4f * pulse), 2.5f * density * px)
        }
        val dash = PathEffect.dashPathEffect(floatArrayOf(14f * density * px, 10f * density * px), -(nowMs % 1000L) / 1000f * 24f * density * px)
        var marchCount = 0
        val mp = painter.marchPoint
        frame.marches.forEachIndexed { mi, m ->
            val t = m.progress(nowMs)
            m.at(t, mp)
            val cx = IsoMath.worldX(mp[0], mp[1]); val cy = IsoMath.worldY(mp[0], mp[1])
            // part 171: segment by segment through the gates; walked part faint, the rest dashed
            val walked = t * m.total
            for (k in 0 until m.px.size - 1) {
                val ax = IsoMath.worldX(m.px[k], m.py[k]); val ay = IsoMath.worldY(m.px[k], m.py[k])
                val bx = IsoMath.worldX(m.px[k + 1], m.py[k + 1]); val by = IsoMath.worldY(m.px[k + 1], m.py[k + 1])
                when {
                    m.cum[k + 1] <= walked -> drawLine(m.color.copy(alpha = 0.35f), Offset(ax, ay), Offset(bx, by), 4f * density * px)
                    m.cum[k] >= walked -> drawLine(m.color.copy(alpha = 0.9f), Offset(ax, ay), Offset(bx, by), 3f * density * px, pathEffect = dash)
                    else -> {
                        drawLine(m.color.copy(alpha = 0.35f), Offset(ax, ay), Offset(cx, cy), 4f * density * px)
                        drawLine(m.color.copy(alpha = 0.9f), Offset(cx, cy), Offset(bx, by), 3f * density * px, pathEffect = dash)
                    }
                }
            }
            if (m.avatar && tier != LodTier.STRATEGIC && marchCount < IsoPainter.MAX_MARCHES) {
                // insertion-sort by depth into the painter's scratch arrays
                val d = IsoMath.gridXOf(cx, cy) + IsoMath.gridYOf(cx, cy) + 0.5f
                var k = marchCount++
                while (k > 0 && painter.marchDepth[k - 1] > d) { painter.marchDepth[k] = painter.marchDepth[k - 1]; painter.marchIdx[k] = painter.marchIdx[k - 1]; k-- }
                painter.marchDepth[k] = d; painter.marchIdx[k] = mi
            }
        }

        // 4. Y-sorted entities (pre-sorted by depth), with marching avatars merged in by depth
        var nextMarch = 0
        fun drawMarchesUpTo(depth: Float) {
            while (nextMarch < marchCount && painter.marchDepth[nextMarch] <= depth) {
                val m = frame.marches[painter.marchIdx[nextMarch++]]
                val mp = painter.marchPoint
                m.at(m.progress(nowMs), mp)
                val wx = IsoMath.worldX(mp[0], mp[1]); val wy = IsoMath.worldY(mp[0], mp[1])
                val sdx = IsoMath.worldX(mp[2], mp[3]); val sdy = IsoMath.worldY(mp[2], mp[3])
                // part 227: the army faces the way it's heading (3/4 clips toward / away from the viewer where the skin has them)
                val face = m.sprite?.let { Decor.marchFacing(it, sdx, sdy) { n -> frame.sprites.containsKey(n) } }
                val army = face?.let { frame.sprites[it.first] }
                if (army != null && face.first.endsWith("_dirs")) {
                    // part 239: each soldier walks as the troop kind it stands for, when the army has that art
                    val base = face.first.removeSuffix("_dirs")
                    val troopArt = if (Decor.TROOP_SHEETS.containsKey(base)) m.troops?.map { t ->
                        val n = Decor.troopSheet(base, t) + "_dirs"
                        frame.sprites[n]?.let { n to it }
                    } else null
                    val beastArt = Decor.BEAST_SHEETS[base]?.let { b -> frame.sprites[b + "_dirs"]?.let { b + "_dirs" to it } }   // part 241
                    drawMarchSquad(army, face.first, wx, wy, sdx, sdy, m.color, nowMs + m.startMs % 997,
                        frame.sprites[Decor.marchLeaderSheet(face.first)], troopArt, beastArt)   // part 235
                }
                else if (army != null) drawMarchArmy(army, face.first, wx, wy, if (face.second) -1f else 1f, m.color, nowMs + m.startMs % 997)
                else drawIsoMarchAvatar(p, wx, wy, sdx, sdy, m.color)
            }
        }
        val dec = frame.decals
        // part 169: walk only the depth rows and x-range on screen (rows are sorted by gx); skip scenery under anything
        // standing on the map (decals are placed once per realm, so they don't know where castles are)
        var nextRow = if (dec == null) 0 else (x0 + y0 - 8).coerceIn(0, dec.rows)
        val lastRow = if (dec == null) -1 else (x1 + y1 + 12).coerceIn(0, dec.rows - 1)
        fun drawDecalsUpTo(depth: Float) {
            if (dec == null || !Gfx.decals) return   // part 206: no scenery on Low
            val order = dec.drawOrder
            val upTo = if (depth >= Float.MAX_VALUE / 2) lastRow else minOf(lastRow, kotlin.math.floor(depth - 0.5f).toInt())
            while (nextRow <= upTo) {
                val d = nextRow++
                var k = dec.firstAtOrRight(d, x0 - 2f); val end = dec.rowStart[d + 1]
                while (k < end) {
                    val i = order[k++]
                    val dx = dec.gx[i]; val dy = dec.gy[i]
                    if (dx > x1 + 6) break
                    if (dy < y0 - 2 || dy > y1 + 6) continue
                    val tx = dx.toInt(); val ty = dy.toInt()
                    if (grid.entityAt(tx, ty) >= 0 || grid.entityAt(tx + 1, ty) >= 0 || grid.entityAt(tx, ty + 1) >= 0 ||
                        grid.entityAt(tx - 1, ty) >= 0 || grid.entityAt(tx, ty - 1) >= 0) continue
                    val art = frame.decalArt.getOrNull(dec.sprite[i]) ?: continue
                    val dw = dec.width[i]; val dh = dw * art.height / art.width
                    val ay = RealmDecals.anchorY(dec.sprite[i])
                    val wx = IsoMath.worldX(dx, dy); val wy = IsoMath.worldY(dx, dy)
                    drawImage(art, IntOffset.Zero, IntSize(art.width, art.height), IntOffset((wx - dw / 2).toInt(), (wy - dh * ay).toInt()),
                        IntSize(dw.toInt(), dh.toInt()), filterQuality = Gfx.sprite)
                }
            }
        }
        if (tier != LodTier.STRATEGIC) {
            val order = scene.drawOrder
            for (oi in order.indices) {
                val i = order[oi]
                val gx = scene.gx[i]; val gy = scene.gy[i]; val n = scene.size[i]
                drawDecalsUpTo(scene.depth[i].toFloat())
                drawMarchesUpTo(scene.depth[i].toFloat())
                if (gx + n < x0 || gx > x1 || gy + n < y0 || gy > y1) continue
                val v = vis[i]
                val art = v.sprite?.let { frame.sprites[it] }
                if (art != null) { drawEntitySprite(painter, art, scene.kinds[i], gx, gy, n, v, pulse, v.wings?.let { frame.sprites[it] }, nowMs); continue }
                when (scene.kinds[i]) {
                    EntityKind.RESOURCE -> drawIsoMine(p, gx, gy, v.main, v.has(EntityVisual.DEPLETED))
                    EntityKind.MONSTER -> drawIsoMonster(p, gx, gy, v.main, bob)
                    EntityKind.CITY -> drawIsoCity(p, gx, gy, v.main, v.accent, v.n1, v.has(EntityVisual.SHIELD), v.has(EntityVisual.MINE))
                    EntityKind.FORTRESS -> drawIsoFortress(p, gx, gy, v.main, if (v.hp < 0f) 1f else v.hp, v.has(EntityVisual.BESIEGED), pulse)
                    EntityKind.CAMP -> drawIsoCamp(p, gx, gy, v.main, v.has(EntityVisual.ARRIVING))
                    EntityKind.BOSS, EntityKind.DRAGON -> drawIsoBoss(painter, gx, gy, v.main, v.accent, pulse, aggro = true)
                    EntityKind.LANDMARK, EntityKind.BASTION, EntityKind.CITADEL ->
                        drawIsoLandmark(p, gx, gy, v.main, v.accent, v.n1.toFloat(), if (v.has(EntityVisual.ALLY) || v.has(EntityVisual.MINE)) v.accent else null)
                }
            }
            drawDecalsUpTo(Float.MAX_VALUE)
        }
        drawMarchesUpTo(Float.MAX_VALUE)
        frame.ghost?.let { drawTeleportGhost(frame, it, px, pulse) }
    }
    // 5. weather and light (part 208): cloud shadows, sun shafts, embers, vignette, by graphics level
    drawMapAtmosphere(ox, oy, density, nowMs)

    // 6. strategic pins (fixed dp, screen space)
    if (tier == LodTier.STRATEGIC && ISO_MAP_CONFIG.GRID_SIZE >= 900) {
        // part 171: the district names over the zoomed-out realm
        for (slot in 1..5) {
            val (lx, ly) = com.example.data.DistrictGeometry.LABELS[slot]
            val sx = IsoMath.worldX(lx.toFloat(), ly.toFloat()) * s + ox; val sy = IsoMath.worldY(lx.toFloat(), ly.toFloat()) * s + oy
            if (sx < -200f || sy < -40f || sx > w + 200f || sy > h + 40f) continue
            drawMapLabel(measurer, com.example.data.Districts.NAMES[slot].uppercase(), Offset(sx, sy), Color(0xFFF2C14E))
        }
    }
    if (tier == LodTier.STRATEGIC) {
        for (i in scene.drawOrder) {
            val v = vis[i]; val glyph = v.pin ?: continue
            // part 218: zoomed out, only your castle and your alliance's are marked; others show up only up close
            if (!StrategicPins.shows(glyph, v.flags)) continue
            val n = scene.size[i]
            val sx = footCx(scene.gx[i], scene.gy[i], n) * s + ox; val sy = footCy(scene.gx[i], scene.gy[i], n) * s + oy
            if (sx < -60f || sy < -60f || sx > w + 60f || sy > h + 90f) continue
            val dp = when { glyph == PinGlyph.THRONE -> ISO_MAP_CONFIG.PIN_THRONE_DP; v.has(EntityVisual.MINE) -> ISO_MAP_CONFIG.PIN_BIG_DP; glyph == PinGlyph.CITY -> ISO_MAP_CONFIG.PIN_SMALL_DP; else -> ISO_MAP_CONFIG.PIN_DP }
            drawStrategicPin(p, Offset(sx, sy), dp * density, v.main, glyph, highlight = i == frame.selected || v.has(EntityVisual.MINE))
        }
        frame.marches.forEach { m ->
            val mp = painter.marchPoint
            m.at(m.progress(nowMs), mp)
            val sx = IsoMath.worldX(mp[0], mp[1]) * s + ox; val sy = IsoMath.worldY(mp[0], mp[1]) * s + oy
            drawMarchTriangle(p, Offset(sx, sy), IsoMath.worldX(mp[2], mp[3]), IsoMath.worldY(mp[2], mp[3]),
                7f * density, m.color)
        }
    }

    // 7. labels, HP bars and timers (screen space, crisp)
    // part 158: castle plates never pile up. Pass 0 places your own, your allies' and the selected castle;
    // pass 1 the rest, each only where it fits (else just its level badge, else nothing).
    // Zoomed out a little (FIELD), other castles show only the level badge.
    val space = painter.labelSpace
    space.reset()
    for (pass in 0..1) for (i in scene.drawOrder) {
        val v = vis[i]; val kind = scene.kinds[i]
        val cityPrio = kind == EntityKind.CITY && (v.has(EntityVisual.MINE) || v.has(EntityVisual.ALLY) || i == frame.selected)
        if (kind == EntityKind.CITY && v.label != null) { if ((pass == 0) != cityPrio) continue } else if (pass == 1) continue
        val show = when (tier) {
            LodTier.TACTICAL -> true
            LodTier.FIELD -> kind != EntityKind.RESOURCE
            LodTier.STRATEGIC -> v.has(EntityVisual.MAJOR) || v.has(EntityVisual.MINE)
        }
        if (!show) continue
        val n = scene.size[i]; val gx = scene.gx[i]; val gy = scene.gy[i]
        // under the footprint's front (south) vertex
        val sx = IsoMath.worldX((gx + n).toFloat(), (gy + n).toFloat()) * s + ox
        val sy = IsoMath.worldY((gx + n).toFloat(), (gy + n).toFloat()) * s + oy
        if (sx < -120f || sy < -60f || sx > w + 120f || sy > h + 40f) continue
        val below = if (tier == LodTier.STRATEGIC) 4f * density else -6f * density
        when {
            kind == EntityKind.CITY && v.label != null -> {
                val mine = v.has(EntityVisual.MINE); val ay = sy + below
                val compact = tier != LodTier.TACTICAL && !cityPrio
                val plate = measureCastlePlate(measurer, v.label, v.level.toLong(), mine, compact)
                if (cityPrio || space.fits(sx, ay, plate.width, plate.height)) {
                    space.add(sx, ay, plate.width, plate.height)
                    drawCastlePlate(plate, v.main, Offset(sx, ay), mine)
                } else if (!compact) {
                    val small = measureCastlePlate(measurer, v.label, v.level.toLong(), false, true)
                    if (space.fits(sx, ay, small.width, small.height)) {
                        space.add(sx, ay, small.width, small.height)
                        drawCastlePlate(small, v.main, Offset(sx, ay), false)
                    }
                }
            }
            v.label != null -> {
                drawMapLabel(measurer, v.label, Offset(sx, sy + below), if (v.has(EntityVisual.MINE)) Color(0xFFF2C14E) else Color(0xFFF3E9D2))
                if (tier == LodTier.TACTICAL && v.hp >= 0f) {
                    val bw = n * ISO_MAP_CONFIG.HALF_W * s * 1.1f
                    val top = IsoMath.worldY(gx.toFloat(), gy.toFloat()) * s + oy
                    drawSegmentedBar(Offset(sx, top - 14f * density), bw.coerceAtLeast(60f * density), v.hp, kind == EntityKind.FORTRESS)
                }
            }
            v.tag != null && tier != LodTier.STRATEGIC -> {
                drawLevelTag(p, measurer, v.level, v.tag, Offset(sx, sy + below), if (v.has(EntityVisual.LOCKED)) Color(0xFF9A948A) else v.tagColor)
                if (tier == LodTier.TACTICAL && v.hp >= 0f) {
                    val bw = n * ISO_MAP_CONFIG.HALF_W * s * 1.1f
                    val top = IsoMath.worldY(gx.toFloat(), gy.toFloat()) * s + oy
                    drawSegmentedBar(Offset(sx, top - 14f * density), bw.coerceAtLeast(60f * density), v.hp, false)
                }
            }
            v.pill != null && tier != LodTier.STRATEGIC ->
                drawMapLabel(measurer, v.pill, Offset(sx, sy + below), if (v.has(EntityVisual.LOCKED)) Color(0xFF8C8578) else Color(0xFFF3E9D2))
        }
    }
    if (tier == LodTier.TACTICAL) frame.marches.forEach { m ->
        if (!m.timed) return@forEach
        val left = ((m.endMs - nowMs) / 1000L).coerceAtLeast(0L)
        val mp = painter.marchPoint
        m.at(m.progress(nowMs), mp)
        val sx = IsoMath.worldX(mp[0], mp[1]) * s + ox; val sy = IsoMath.worldY(mp[0], mp[1]) * s + oy
        drawMapLabel(measurer, mmss(left), Offset(sx, sy - 52f * density), m.color)
    }
}

/** MM:SS for march timers. */
fun mmss(seconds: Long): String {
    val m = seconds / 60; val s = seconds % 60
    return (if (m < 10) "0$m" else "$m") + ":" + (if (s < 10) "0$s" else "$s")
}

/** A wide HP bar split into 10 segments (bosses), or a walls bar (fortresses). */
fun DrawScope.drawSegmentedBar(center: Offset, width: Float, fraction: Float, walls: Boolean) {
    val h = (width * 0.07f).coerceIn(5f, 12f)
    val left = center.x - width / 2f; val top = center.y - h / 2f
    drawRect(Color(0xCC000000), Offset(left - 2f, top - 2f), androidx.compose.ui.geometry.Size(width + 4f, h + 4f))
    drawRect(Color(0xFF3A0D0D), Offset(left, top), androidx.compose.ui.geometry.Size(width, h))
    val f = fraction.coerceIn(0f, 1f)
    if (f > 0f) drawRect(if (walls) Color(0xFFB8B2A6) else Color(0xFFE53935), Offset(left, top), androidx.compose.ui.geometry.Size(width * f, h))
    if (!walls) for (k in 1 until 10) {
        val x = left + width * k / 10f
        drawLine(Color(0xAA000000), Offset(x, top), Offset(x, top + h), 1.5f)
    }
    drawRect(Color(0xFFF2C14E).copy(alpha = 0.7f), Offset(left, top), androidx.compose.ui.geometry.Size(width, h), style = Stroke(1f))
}

/** Screen anchor of entity [i]'s strategic pin point (the footprint centre). */
fun pinPoint(scene: RealmScene, i: Int, camera: IsoCamera, w: Float, h: Float, density: Float): Offset {
    val n = scene.size[i]
    return Offset(camera.screenX(footCx(scene.gx[i], scene.gy[i], n), w, density), camera.screenY(footCy(scene.gx[i], scene.gy[i], n), h, density))
}

/** Which entity a tap at (tx, ty) hits: the tile's footprint at close zoom, the nearest pin within reach when strategic. */
fun pickEntity(frame: RealmFrame, camera: IsoCamera, w: Float, h: Float, density: Float, tx: Float, ty: Float): Int {
    if (LodTier.of(camera.zoom) == LodTier.STRATEGIC) {
        var best = -1; var bestD = Float.MAX_VALUE
        val reach = 30f * density
        for (i in 0 until frame.scene.count) {
            if (frame.visuals[i].pin == null) continue
            val pt = pinPoint(frame.scene, i, camera, w, h, density)
            val dx = pt.x - tx; val dy = pt.y - ISO_MAP_CONFIG.PIN_DP * density * 0.85f - ty
            val d = dx * dx + dy * dy
            if (d < bestD) { bestD = d; best = i }
        }
        return if (bestD <= reach * reach) best else -1
    }
    val wp = camera.screenToWorld(tx, ty, w, h, density)
    val (gx, gy) = IsoMath.worldToGrid(wp.x, wp.y)
    return frame.scene.pick(frame.grid, gx, gy)
}

/**
 * A painted entity standing on its footprint: a soft ground shadow, the art with its ground point at the footprint's
 * centre, and the touches that say whose it is (your ring, an ally ring, a shield, a pennant, a siege glow).
 */
fun DrawScope.drawEntitySprite(painter: IsoPainter, art: ImageBitmap, kind: EntityKind, gx: Int, gy: Int, n: Int, v: EntityVisual, pulse: Float,
                               wings: ImageBitmap? = null, nowMs: Long = 0L) {
    val cx = footCx(gx, gy, n); val cy = footCy(gx, gy, n)
    val r = n * ISO_MAP_CONFIG.HALF_W
    if (v.has(EntityVisual.MINE)) drawIsoRing(cx, cy, r * 1.25f, Color(0x55F2C14E))
    else if (kind == EntityKind.CITY && v.has(EntityVisual.ALLY)) drawIsoRing(cx, cy, r * 1.2f, Color(0x4D3D6FD9))
    if (kind == EntityKind.BOSS || kind == EntityKind.DRAGON) {
        drawIsoRing(cx, cy, r * (1.05f + 0.08f * pulse), v.main.copy(alpha = 0.16f))
        drawIsoRing(cx, cy, r * (1.05f + 0.08f * pulse), v.accent.copy(alpha = 0.8f - 0.4f * pulse), 5f, painter.runeDash)
    }
    if (v.has(EntityVisual.BESIEGED)) drawIsoRing(cx, cy, r * (1.2f + pulse * 0.3f), Color(0xFFE0402A).copy(alpha = 0.6f * (1f - pulse)), 4f)
    val dw = fitSpriteW(kind, v.spriteW, n)
    // part 164: castles and camps stand on a visible stone base, like a plot of their own
    if (kind == EntityKind.CITY || kind == EntityKind.FORTRESS || kind == EntityKind.CAMP) {
        drawFootDiamond(painter.path, gx, gy, n, 0.98f, Color(0x4A2A2219))
        drawFootDiamond(painter.path, gx, gy, n, 0.98f, Color(0x80C9B48A), strokeWorld = 3f)
    }
    drawIsoRing(cx, cy + 4f, dw * 0.36f, Color(0x2E000000))
    v.aura?.let { a ->   // part 142: a castle skin's glow ring, like the references
        drawIsoRing(cx, cy, r * (1.35f + 0.06f * pulse), a.copy(alpha = 0.18f))
        drawIsoRing(cx, cy, r * (1.35f + 0.06f * pulse), a.copy(alpha = 0.85f - 0.35f * pulse), 4f)
    }
    val (src, srcSize) = DecorAnimArt.cell(v.sprite, art, nowMs)   // part 144: animated skins show one frame of their sheet
    val dh = dw * srcSize.height / srcSize.width
    val left = cx - dw / 2; val top = cy - dh * v.anchorY
    var alpha = when { v.has(EntityVisual.LOCKED) -> 0.6f; v.has(EntityVisual.ARRIVING) -> 0.55f; else -> 1f }
    // part 202: a castle that has just landed: its effect plays, and the castle appears at the impact
    val land = v.landing
    val landT = if (land != null) (nowMs - v.landStartMs).toFloat() / land.durationMs else 2f
    if (land != null && landT in 0f..1f) {
        val appear = ((landT - land.impactAt) / 0.08f).coerceIn(0f, 1f)
        alpha *= appear
        drawLanding(land, landT, cx, cy, dw, land.anim?.let { landSheets[it] }, v.landStartMs, nowMs)
        if (appear <= 0f) return
    }
    drawCastShadow(art, src, srcSize, left.toInt(), top.toInt(), dw.toInt(), dh.toInt(), cx, cy, alpha)   // part 210
    if (wings != null) {
        if (com.example.data.Decor.ANIMS.containsKey(v.wings ?: "")) drawAnimatedWings(wings, DecorAnimArt.cell(v.wings, wings, nowMs), cx, top, dw, dh, alpha)
        else drawFlappingWings(wings, cx, top, dw, dh, pulse, alpha)   // part 142 / 144
    }
    drawImage(art, src, srcSize, IntOffset(left.toInt(), top.toInt()), IntSize(dw.toInt(), dh.toInt()),
        alpha = alpha, filterQuality = Gfx.sprite)
    when (kind) {
        EntityKind.CITY, EntityKind.FORTRESS, EntityKind.CAMP ->
            drawPennant(Offset(cx + dw * 0.08f, top + dh * 0.16f), dw * 0.16f, if (kind == EntityKind.CITY && !v.has(EntityVisual.MINE)) v.main else v.main)
        EntityKind.LANDMARK, EntityKind.CITADEL -> if (v.has(EntityVisual.ALLY)) drawPennant(Offset(cx + dw * 0.3f, top + dh * 0.3f), dw * 0.14f, v.accent)
        else -> {}
    }
    if (v.has(EntityVisual.SHIELD)) {
        val sr = dw * 0.55f
        drawOval(Color(0x3363B8FF), Offset(cx - sr, cy - sr * 1.15f), Size(sr * 2f, sr * 1.45f))
        drawOval(Color(0xAA9AD4FF), Offset(cx - sr, cy - sr * 1.15f), Size(sr * 2f, sr * 1.45f), style = Stroke(4f))
    }
}

/**
 * Animated wings (part 144): the frame's left half hangs off the castle's left side and its right half off the right;
 * the art flaps on its own, so nothing is rotated.
 */
fun DrawScope.drawAnimatedWings(wings: ImageBitmap, cell: Pair<IntOffset, IntSize>, cx: Float, top: Float, dw: Float, dh: Float, alpha: Float) {
    val (src, sz) = cell
    val ww = dw * 1.9f; val wh = ww * sz.height / sz.width; val half = ww / 2f
    val srcHalf = sz.width / 2
    val gap = dw * 0.22f
    val wingTop = top + dh * 0.40f - wh * 0.62f
    drawImage(wings, src, IntSize(srcHalf, sz.height), IntOffset((cx - gap - half).toInt(), wingTop.toInt()), IntSize(half.toInt(), wh.toInt()),
        alpha = alpha, filterQuality = Gfx.sprite)
    drawImage(wings, IntOffset(src.x + srcHalf, src.y), IntSize(sz.width - srcHalf, sz.height), IntOffset((cx + gap).toInt(), wingTop.toInt()),
        IntSize(half.toInt(), wh.toInt()), alpha = alpha, filterQuality = Gfx.sprite)
}

/**
 * Wings behind a castle (Decorate): the art is split down the middle and each wing hangs off the castle's side at
 * shoulder height, flapping from its inner edge (±9°, one beat per pulse) with a slight lift and a glow on the up-beat.
 */
fun DrawScope.drawFlappingWings(wings: ImageBitmap, cx: Float, top: Float, dw: Float, dh: Float, pulse: Float, alpha: Float) {
    val flap = kotlin.math.sin(pulse * 2f * Math.PI.toFloat())
    val ww = dw * 2.3f; val wh = ww * wings.height / wings.width; val half = ww / 2f
    val srcHalf = wings.width / 2
    val gap = dw * 0.30f                  // each wing's inner edge sits at the castle's side
    val shoulderY = top + dh * 0.36f - 5f * flap
    val pivotFrac = 0.62f                 // the pivot is 62% down the wing's inner edge
    val wingTop = shoulderY - wh * pivotFrac
    val a = alpha * (0.9f + 0.1f * (0.5f + 0.5f * flap))
    for (side in intArrayOf(-1, 1)) {
        val innerX = cx + side * gap
        val left = if (side < 0) innerX - half else innerX
        withTransform({ rotate(degrees = if (side < 0) 9f * flap else -9f * flap, pivot = Offset(innerX, shoulderY)) }) {
            drawImage(wings, IntOffset(if (side < 0) 0 else srcHalf, 0), IntSize(srcHalf, wings.height),
                IntOffset(left.toInt(), wingTop.toInt()), IntSize(half.toInt(), wh.toInt()), alpha = a, filterQuality = Gfx.sprite)
        }
    }
}

/** "[shield 14] Orc": a steel level shield and the name in gold with a dark outline (screen px). */
fun DrawScope.drawLevelTag(p: Path, measurer: TextMeasurer, level: Int, name: String, anchor: Offset, nameColor: Color) {
    val d = density
    val lv = measurer.measure(androidx.compose.ui.text.AnnotatedString(level.toString()),
        androidx.compose.ui.text.TextStyle(color = Color(0xFFEDEFF2), fontSize = 10.sp,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold))
    val nm = measurer.measure(androidx.compose.ui.text.AnnotatedString(name),
        androidx.compose.ui.text.TextStyle(color = nameColor, fontSize = 11.sp,
            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
            shadow = androidx.compose.ui.graphics.Shadow(Color.Black, Offset(0f, 1f * d), 3f * d)))
    val sh = 22f * d; val sw = 20f * d
    val total = sw + 3f * d + nm.size.width
    val left = anchor.x - total / 2; val top = anchor.y
    // shield: flat top, pointed bottom, steel blue with a light rim
    p.reset()
    p.moveTo(left, top); p.lineTo(left + sw, top); p.lineTo(left + sw, top + sh * 0.62f); p.lineTo(left + sw / 2, top + sh); p.lineTo(left, top + sh * 0.62f); p.close()
    drawPath(p, Color(0xFF2E3B52))
    drawPath(p, Color(0xFF9FB0C8), style = Stroke(1.5f * d))
    drawText(lv, topLeft = Offset(left + (sw - lv.size.width) / 2, top + (sh * 0.8f - lv.size.height) / 2))
    drawText(nm, topLeft = Offset(left + sw + 3f * d, top + (sh * 0.8f - nm.size.height) / 2))
}

/** Part 202: one-shot landing sheets loaded for the map (decoranim), by name. */
var landSheets: Map<String, ImageBitmap> = emptyMap()

/**
 * Part 202: a teleport landing. An animated effect plays its sheet once, its impact on the castle's foot; the default
 * Arcane Landing is drawn here: a falling beam of blue light, a flash at the impact, then rings spreading over the ground.
 */
fun DrawScope.drawLanding(spec: com.example.data.LandingSpec, t: Float, cx: Float, cy: Float, dw: Float, sheet: ImageBitmap?,
                          startMs: Long, nowMs: Long) {
    if (spec.anim != null) {
        if (sheet == null) return
        val anim = com.example.data.Decor.ANIMS[spec.anim] ?: return
        val i = ((nowMs - startMs).coerceAtLeast(0L) * anim.fps / 1000f).toInt().coerceAtMost(anim.frames - 1)
        val cw = sheet.width / anim.cols; val ch = sheet.height / anim.rows
        val w = dw * spec.scale; val h = w * ch / cw
        drawImage(sheet, IntOffset((i % anim.cols) * cw, (i / anim.cols) * ch), IntSize(cw, ch),
            IntOffset((cx - w / 2).toInt(), (cy - h * spec.impactY).toInt()), IntSize(w.toInt(), h.toInt()), filterQuality = Gfx.sprite)
        return
    }
    val r = dw * 0.5f
    val hit = spec.impactAt
    if (t < hit) {   // the beam falls
        val k = t / hit
        val beamTop = cy - dw * 2.2f
        val beamEnd = beamTop + (cy - beamTop) * k
        drawLine(Color(0x664FC3FF), Offset(cx, beamTop), Offset(cx, beamEnd), strokeWidth = dw * 0.22f)
        drawLine(Color(0xEEDDF4FF), Offset(cx, beamTop), Offset(cx, beamEnd), strokeWidth = dw * 0.07f)
        drawCircle(Color(0xCCBFE8FF), radius = dw * 0.09f, center = Offset(cx, beamEnd))
    } else {
        val k = (t - hit) / (1f - hit)        // 0 at the impact .. 1 at the end
        val fade = 1f - k
        drawCircle(Color.White.copy(alpha = (0.85f * (1f - k * 3f)).coerceIn(0f, 1f)), radius = r * (0.5f + 1.2f * k), center = Offset(cx, cy - r * 0.3f))
        for (j in 0..2) {
            val kk = (k * 1.3f - j * 0.18f).coerceIn(0f, 1f)
            if (kk <= 0f) continue
            val rr = r * (0.4f + 2.2f * kk)
            drawOval(Color(0xFF6FD0FF).copy(alpha = 0.9f * (1f - kk) * fade.coerceAtLeast(0.2f)),
                Offset(cx - rr, cy - rr * 0.5f), Size(rr * 2, rr), style = Stroke(dw * 0.035f * (1f - kk * 0.6f)))
        }
        drawLine(Color(0x884FC3FF).copy(alpha = 0.5f * fade), Offset(cx, cy - dw * 1.6f * fade), Offset(cx, cy), strokeWidth = dw * 0.12f * fade)
    }
}

/**
 * Part 204: a march skin's army walking at the head of its march: the owner's colour as a ring at its feet, the sheet's
 * current frame, mirrored when [dirX] < 0 (part 227: the caller picks the sheet and mirroring, Decor.marchFacing).
 */
fun DrawScope.drawMarchArmy(sheet: ImageBitmap, name: String?, wx: Float, wy: Float, dirX: Float, color: Color, clockMs: Long) {
    val (src, sz) = DecorAnimArt.cell(name, sheet, clockMs)
    val w = 190f; val h = w * sz.height / sz.width
    drawIsoRing(wx, wy + 4f, 44f, Color(0x66000000))
    drawIsoRing(wx, wy + 4f, 46f, color.copy(alpha = 0.85f), 4f)
    val left = (wx - w / 2).toInt(); val top = (wy - h * (if (name?.endsWith("_front") == true || name?.endsWith("_back") == true) 0.97f else 0.88f)).toInt()
    drawCastShadow(sheet, src, sz, left, top, w.toInt(), h.toInt(), wx, wy)   // part 210
    if (dirX < 0f) {
        withTransform({ scale(-1f, 1f, pivot = Offset(wx, wy)) }) {
            drawImage(sheet, src, sz, IntOffset(left, top), IntSize(w.toInt(), h.toInt()), filterQuality = Gfx.sprite)
        }
    } else drawImage(sheet, src, sz, IntOffset(left, top), IntSize(w.toInt(), h.toInt()), filterQuality = Gfx.sprite)
}

/** Part 218: what the zoomed-out realm marks. Castles: only yours and your alliance's. Everything else as before. */
object StrategicPins {
    fun shows(glyph: PinGlyph, flags: Int): Boolean =
        glyph != PinGlyph.CITY || (flags and (EntityVisual.MINE or EntityVisual.ALLY)) != 0
}
