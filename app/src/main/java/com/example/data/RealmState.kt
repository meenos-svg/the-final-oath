package com.example.data

import com.example.data.ISO_MAP_CONFIG.GRID_SIZE
import com.example.data.ISO_MAP_CONFIG.TILE_COUNT
import com.example.data.ISO_MAP_CONFIG.tileIndex
import kotlin.random.Random

/**
 * The realm map's per-tile state in flat primitive arrays (part 100): 900 x 900 = 810,000 cells (part 169), index = gy * 900 + gx.
 *  - [terrain]: terrain code per tile (assets/realms/<realm>/terrain.bin, 300 x 300 read at a third of the scale); 8 and up blocks.
 *  - [occupancy]: the entity index standing on each tile, or -1. Every tile of an N x N footprint points at its
 *    entity, so a tap on any covered tile finds the castle or boss.
 *  - [territory]: the alliance slot owning each tile, or -1.
 */
class RealmTiles(val terrain: ByteArray = ByteArray(TILE_COUNT)) {
    init { require(terrain.size == TILE_COUNT) { "terrain must have $TILE_COUNT cells" } }

    val occupancy = IntArray(TILE_COUNT) { -1 }
    val territory = IntArray(TILE_COUNT) { -1 }

    fun terrainAt(gx: Int, gy: Int): Int = if (ISO_MAP_CONFIG.inGrid(gx, gy)) terrain[tileIndex(gx, gy)].toInt() else ISO_MAP_CONFIG.T_WATER
    fun isBlocked(gx: Int, gy: Int): Boolean = terrainAt(gx, gy) >= ISO_MAP_CONFIG.T_BLOCKED_FROM

    fun entityAt(gx: Int, gy: Int): Int = if (ISO_MAP_CONFIG.inGrid(gx, gy)) occupancy[tileIndex(gx, gy)] else -1
    fun ownerAt(gx: Int, gy: Int): Int = if (ISO_MAP_CONFIG.inGrid(gx, gy)) territory[tileIndex(gx, gy)] else -1

    /** True when every footprint tile (plus [ring] tiles around it) is on the grid, open ground and unoccupied. */
    fun isFree(gx: Int, gy: Int, size: Int, ring: Int = 0): Boolean {
        for (y in gy until gy + size) for (x in gx until gx + size) {
            if (!ISO_MAP_CONFIG.inGrid(x, y) || isBlocked(x, y)) return false
        }
        for (y in gy - ring until gy + size + ring) for (x in gx - ring until gx + size + ring) {
            if (entityAt(x, y) >= 0) return false
        }
        return true
    }

    /** Marks the footprint if it [isFree]; returns false (and marks nothing) otherwise. */
    fun place(id: Int, gx: Int, gy: Int, size: Int, ring: Int = 0): Boolean {
        if (!isFree(gx, gy, size, ring)) return false
        force(id, gx, gy, size); return true
    }

    /** Marks the footprint even over other entities (later calls win shared tiles). */
    fun force(id: Int, gx: Int, gy: Int, size: Int) {
        for (y in gy until gy + size) for (x in gx until gx + size) if (ISO_MAP_CONFIG.inGrid(x, y)) occupancy[tileIndex(x, y)] = id
    }

    fun clearOccupancy() = occupancy.fill(-1)
    /** Part 169: the box that holds every claimed tile, so territory paths scan it and not all 810,000 tiles. */
    var claimX0 = Int.MAX_VALUE; var claimY0 = Int.MAX_VALUE; var claimX1 = -1; var claimY1 = -1
    fun clearTerritory() {
        territory.fill(-1); claimX0 = Int.MAX_VALUE; claimY0 = Int.MAX_VALUE; claimX1 = -1; claimY1 = -1
    }

    /** Claims a (2r+1)-square around (cx, cy) for [slot]; tiles someone else already owns stay theirs.
     *  [district] > 0 keeps the claim inside that district (part 181: claims stop at the walls). */
    fun claim(slot: Int, cx: Int, cy: Int, r: Int, district: Int = 0) {
        claimX0 = minOf(claimX0, (cx - r).coerceAtLeast(0)); claimY0 = minOf(claimY0, (cy - r).coerceAtLeast(0))
        claimX1 = maxOf(claimX1, (cx + r).coerceAtMost(GRID_SIZE - 1)); claimY1 = maxOf(claimY1, (cy + r).coerceAtMost(GRID_SIZE - 1))
        for (y in (cy - r).coerceAtLeast(0)..(cy + r).coerceAtMost(GRID_SIZE - 1))
            for (x in (cx - r).coerceAtLeast(0)..(cx + r).coerceAtMost(GRID_SIZE - 1)) {
                if (district > 0 && Districts.slot(x.toLong(), y.toLong()) != district) continue
                val i = tileIndex(x, y); if (territory[i] < 0) territory[i] = slot
            }
    }

    /** The perimeter of [slot]'s land: for each owned tile, which of its 4 edges border someone else (bit flags). */
    fun edgeMask(gx: Int, gy: Int): Int {
        val o = ownerAt(gx, gy); if (o < 0) return 0
        var m = 0
        if (ownerAt(gx, gy - 1) != o) m = m or EDGE_TOP_RIGHT
        if (ownerAt(gx + 1, gy) != o) m = m or EDGE_BOTTOM_RIGHT
        if (ownerAt(gx, gy + 1) != o) m = m or EDGE_BOTTOM_LEFT
        if (ownerAt(gx - 1, gy) != o) m = m or EDGE_TOP_LEFT
        return m
    }

    companion object {
        const val EDGE_TOP_RIGHT = 1
        const val EDGE_BOTTOM_RIGHT = 2
        const val EDGE_BOTTOM_LEFT = 4
        const val EDGE_TOP_LEFT = 8

        /** Loads terrain.bin bytes, falling back to open grass with a sea edge when missing or the wrong size. */
        /** The Black Soil marsh painted over the realm's ground (open land only; water and rock stay). */
        fun withBlackSoil(t: RealmTiles): RealmTiles {
            for (y in BlackSoil.FIRST_SQUARE..BlackSoil.LAST_SQUARE) for (x in BlackSoil.FIRST_SQUARE..BlackSoil.LAST_SQUARE) {
                val i = tileIndex(x, y); if (t.terrain[i] < ISO_MAP_CONFIG.T_BLOCKED_FROM) t.terrain[i] = ISO_MAP_CONFIG.T_MARSH.toByte()
            }
            return t
        }

        /**
         * Part 171: the district walls (3-square mountain ridges, lava in the south) and the passes through them, the
         * same squares the server reserves (cf_on_wall, cf_gate_defs). Water stays water.
         */
        fun withDistrictWalls(t: RealmTiles): RealmTiles {
            if (GRID_SIZE < 900) return t
            for (y in 0 until GRID_SIZE) for (x in 0 until GRID_SIZE) {
                if (!Districts.onWall(x.toLong(), y.toLong())) continue
                val i = tileIndex(x, y); if (t.terrain[i].toInt() == ISO_MAP_CONFIG.T_WATER) continue
                t.terrain[i] = (if (y >= 450 && x !in 300..599) ISO_MAP_CONFIG.T_LAVA else ISO_MAP_CONFIG.T_ROCK).toByte()
            }
            for (g in DistrictGeometry.GATES) for (y in g.y - 2..g.y + 1) for (x in g.x - 2..g.x + 1) {
                if (!ISO_MAP_CONFIG.inGrid(x, y)) continue
                val i = tileIndex(x, y); if (t.terrain[i].toInt() != ISO_MAP_CONFIG.T_WATER) t.terrain[i] = ISO_MAP_CONFIG.T_DIRT.toByte()
            }
            return t
        }

        fun fromTerrain(bytes: ByteArray?): RealmTiles {
            if (bytes != null && bytes.size == TILE_COUNT) return RealmTiles(bytes)
            // part 169: the realm grew from 300 x 300 to 900 x 900 squares; the baked 300 x 300 terrain is read at a
            // third of the scale, exactly like the server reads its land masks (square s of old = squares 3s..3s+2)
            if (bytes != null && bytes.size * 9 == TILE_COUNT) {
                val old = GRID_SIZE / 3; val t = ByteArray(TILE_COUNT)
                for (y in 0 until GRID_SIZE) {
                    val row = (y / 3) * old
                    for (x in 0 until GRID_SIZE) t[y * GRID_SIZE + x] = bytes[row + x / 3]
                }
                return RealmTiles(t)
            }
            val t = ByteArray(TILE_COUNT)
            for (y in 0 until GRID_SIZE) for (x in 0 until GRID_SIZE) {
                val edge = x < 18 || y < 18 || x >= GRID_SIZE - 18 || y >= GRID_SIZE - 18
                t[tileIndex(x, y)] = (if (edge) ISO_MAP_CONFIG.T_WATER else ISO_MAP_CONFIG.T_GRASS).toByte()
            }
            return RealmTiles(t)
        }
    }
}

/** What stands on the map, with its footprint. */
enum class EntityKind(val footprint: ISO_MAP_CONFIG.Footprint) {
    RESOURCE(ISO_MAP_CONFIG.Footprint.RESOURCE),
    MONSTER(ISO_MAP_CONFIG.Footprint.MONSTER),
    CITY(ISO_MAP_CONFIG.Footprint.CITY),
    FORTRESS(ISO_MAP_CONFIG.Footprint.FORTRESS),
    CAMP(ISO_MAP_CONFIG.Footprint.FORTRESS),
    BOSS(ISO_MAP_CONFIG.Footprint.BOSS),
    DRAGON(ISO_MAP_CONFIG.Footprint.BOSS),
    LANDMARK(ISO_MAP_CONFIG.Footprint.LANDMARK),
    BASTION(ISO_MAP_CONFIG.Footprint.LANDMARK),
    CITADEL(ISO_MAP_CONFIG.Footprint.THRONE);

    val size: Int get() = footprint.size
    /** 1x1 things vanish in the strategic view. */
    val small: Boolean get() = size == 1
    /** Tie-break for shared tiles: bigger, more important things win taps. */
    val pickPriority: Int get() = ordinal
}

/**
 * The static entities of one realm view: anchors, footprints and a draw order pre-sorted by depth (front corner),
 * so the render loop never sorts or allocates. [ref] maps an entity back to the caller's own list.
 */
class RealmScene(val kinds: Array<EntityKind>, val gx: IntArray, val gy: IntArray, val ref: IntArray) {
    val count: Int get() = kinds.size
    val size = IntArray(kinds.size) { kinds[it].size }
    val depth = IntArray(kinds.size) { IsoMath.depthKey(gx[it], gy[it], size[it]) }

    /** Entity indices back-to-front (south corner ascending; ties: smaller first). */
    val drawOrder: IntArray = (0 until kinds.size).sortedWith(compareBy({ depth[it] }, { size[it] }, { gx[it] })).toIntArray()

    /** Writes every footprint into [grid]'s occupancy; important entities win shared tiles. */
    fun register(grid: RealmTiles) {
        grid.clearOccupancy()
        (0 until count).sortedBy { kinds[it].pickPriority }.forEach { i -> grid.force(i, gx[i], gy[i], size[i]) }
    }

    /** Index of the entity at (gx, gy) — or on one of the tiles just south of it, since tall bodies rise north. */
    fun pick(grid: RealmTiles, tx: Int, ty: Int): Int {
        for ((dx, dy) in PICK_PROBE) {
            val e = grid.entityAt(tx + dx, ty + dy); if (e >= 0) return e
        }
        return -1
    }

    companion object {
        /** The tapped tile first, then the tiles a tall body standing in front could cover. */
        private val PICK_PROBE = arrayOf(0 to 0, 1 to 1, 1 to 0, 0 to 1, 2 to 2, 2 to 1, 1 to 2)

        /** Build from (kind, square x, square y) triples; odd footprints are centred on the square, even ones start there. */
        fun of(items: List<Triple<EntityKind, Int, Int>>): RealmScene = RealmScene(
            kinds = Array(items.size) { items[it].first },
            gx = IntArray(items.size) { IsoMath.anchorFor(items[it].second, items[it].first.size) },
            gy = IntArray(items.size) { IsoMath.anchorFor(items[it].third, items[it].first.size) },
            ref = IntArray(items.size) { it }
        )
    }
}

/**
 * A realistic 300 x 300 demo realm for debug builds and the offline preview: three alliances with fortresses and
 * cities, a mountain pass, 3x3 bosses and sanctuaries, 1x1 mines and monsters, and a few marches.
 * Everything is placed with the same footprint rules as the server (part 100): open ground, no overlaps,
 * cities keep a 1-tile clearance ring.
 */
object RealmDemoSeeder {
    data class Placed(val kind: EntityKind, val x: Int, val y: Int, val owner: Int = -1, val level: Int = 1, val name: String = "")
    data class DemoMarch(val fromX: Int, val fromY: Int, val toX: Int, val toY: Int, val owner: Int, val progress: Float)
    class Demo(val grid: RealmTiles, val entities: List<Placed>, val marches: List<DemoMarch>, val allianceTags: List<String>)

    private val NAMES = listOf("Aldric", "Brienne", "Caspian", "Dagny", "Eamon", "Freya", "Gareth", "Hilde", "Ivo", "Jorun",
        "Kael", "Liora", "Magnus", "Nessa", "Osric", "Petra", "Quill", "Rowan", "Sigrid", "Tobin")

    fun seed(grid: RealmTiles = RealmTiles.fromTerrain(null), seed: Int = 100): Demo {
        val rnd = Random(seed)
        val out = ArrayList<Placed>()
        grid.clearOccupancy(); grid.clearTerritory()
        // a mountain range with one pass through it, if the realm is still blank there
        for (y in 40..260) for (x in 196..200) {
            if (y in 140..146) continue
            val i = tileIndex(x, y); if (grid.terrain[i] < ISO_MAP_CONFIG.T_BLOCKED_FROM) grid.terrain[i] = ISO_MAP_CONFIG.T_ROCK.toByte()
        }
        fun tryPlace(kind: EntityKind, x: Int, y: Int, owner: Int = -1, level: Int = 1, name: String = ""): Boolean {
            val s = kind.size; val ax = IsoMath.anchorFor(x, s); val ay = IsoMath.anchorFor(y, s)
            val ring = if (kind == EntityKind.CITY || kind == EntityKind.FORTRESS) ISO_MAP_CONFIG.CITY_CLEARANCE else 0
            if (!grid.place(out.size, ax, ay, s, ring)) return false
            out += Placed(kind, x, y, owner, level, name); return true
        }
        fun near(kind: EntityKind, cx: Int, cy: Int, spread: Int, owner: Int = -1, level: Int = 1, name: String = "") {
            repeat(60) {
                if (tryPlace(kind, cx + rnd.nextInt(-spread, spread + 1), cy + rnd.nextInt(-spread, spread + 1), owner, level, name)) return
            }
        }
        val tags = listOf("LION", "WOLF", "RAVN")
        val homes = listOf(80 to 90, 220 to 100, 120 to 220)
        // the pass's sanctuary and the realm's heart first: they're the landmarks everything else gives way to
        near(EntityKind.CITADEL, 151, 151, 1, name = "Sovereign Citadel")
        near(EntityKind.LANDMARK, 198, 143, 1, name = "Pass of Kings")
        homes.forEachIndexed { a, (hx, hy) ->
            near(EntityKind.FORTRESS, hx, hy, 3, owner = a, level = 3, name = "[${tags[a]}] Fortress")
            grid.claim(a, hx, hy, ISO_MAP_CONFIG.FORTRESS_TERRITORY_RADIUS)
            repeat(7) { near(EntityKind.CITY, hx, hy, 14, owner = a, level = 5 + rnd.nextInt(16), name = "[${tags[a]}] " + NAMES[rnd.nextInt(NAMES.size)]) }
        }
        repeat(6) { near(EntityKind.CITY, rnd.nextInt(30, 270), rnd.nextInt(30, 270), 10, level = 1 + rnd.nextInt(8), name = NAMES[rnd.nextInt(NAMES.size)]) }
        listOf(150 to 110, 100 to 160, 200 to 190).forEachIndexed { i, (x, y) -> near(EntityKind.BOSS, x, y, 6, level = 20 + i * 10, name = "Boss") }
        near(EntityKind.DRAGON, 160, 60, 8, level = 40, name = "Red Dragon")
        listOf(60 to 200, 240 to 230, 250 to 50, 40 to 40).forEach { (x, y) -> near(EntityKind.BASTION, x, y, 6, level = 10, name = "Bastion") }
        repeat(500) { tryPlace(EntityKind.RESOURCE, rnd.nextInt(8, 292), rnd.nextInt(8, 292), level = 1 + rnd.nextInt(6)) }
        repeat(700) { tryPlace(EntityKind.MONSTER, rnd.nextInt(8, 292), rnd.nextInt(8, 292), level = 1 + rnd.nextInt(30)) }
        val marches = ArrayList<DemoMarch>()
        val cities = out.filter { it.kind == EntityKind.CITY && it.owner >= 0 }
        val targets = out.filter { it.kind == EntityKind.MONSTER || it.kind == EntityKind.BOSS || it.kind == EntityKind.RESOURCE }
        repeat(8) {
            val c = cities[rnd.nextInt(cities.size)]
            val t = targets.minByOrNull { (it.x - c.x - rnd.nextInt(-30, 30)).let { d -> d * d } + (it.y - c.y).let { d -> d * d } } ?: return@repeat
            marches += DemoMarch(c.x, c.y, t.x, t.y, c.owner, rnd.nextFloat())
        }
        return Demo(grid, out, marches, tags)
    }
}

/**
 * Painted scenery on the realm map (part 101): mountains on rock, tree clumps in forests, lone trees, bushes, flowers,
 * rocks and reeds on open ground. Placed deterministically from the terrain (same realm → same scenery), never on or
 * next to anything standing on the map. Each decal is a ground point (grid units), a sprite and a width.
 */
class DecalSet(val gx: FloatArray, val gy: FloatArray, val sprite: IntArray, val width: FloatArray) {
    val count: Int get() = sprite.size
    /** Back-to-front: by whole depth row (floor(gx + gy)), then left to right inside a row. */
    val drawOrder: IntArray = (0 until sprite.size).sortedWith(
        compareBy<Int>({ kotlin.math.floor(gx[it] + gy[it]).toInt() }, { gx[it] })).toIntArray()
    fun depth(i: Int): Float = gx[i] + gy[i]
    /**
     * Part 169: [rowStart] (d) = the first [drawOrder] position of depth row d (rows 0 .. 2 x GRID_SIZE), so a frame
     * walks only the rows and the x-range on screen, not every decal of the 900 x 900 realm.
     */
    val rows: Int = 2 * ISO_MAP_CONFIG.GRID_SIZE + 2
    val rowStart: IntArray = IntArray(rows + 1).also { rs ->
        var k = 0
        for (d in 0..rows) {
            while (k < drawOrder.size && kotlin.math.floor(depth(drawOrder[k])).toInt() < d) k++
            rs[d] = k
        }
    }
    /** First position in row [d] whose gx is at least [x] (binary search; rows are sorted by gx). */
    fun firstAtOrRight(d: Int, x: Float): Int {
        var lo = rowStart[d]; var hi = rowStart[d + 1]
        while (lo < hi) { val m = (lo + hi) ushr 1; if (gx[drawOrder[m]] < x) lo = m + 1 else hi = m }
        return lo
    }
}

object RealmDecals {
    /** Sprite ids: assets/mapdecals/<name>.webp. */
    val SPRITES = listOf("mtn1", "mtn2", "mtn3", "mtn4",
        "tree1", "tree2", "tree3", "tree4", "tree5", "tree6", "tree7", "tree8",
        "det1", "det2", "det3", "det4", "det5", "det6", "det7", "det8", "det9", "det10", "det11", "det12",
        // part 214: the painted scenery set
        "dead1", "dead2", "boulders", "ridge1", "ridge2", "ridge3", "ruin", "farm")
    const val MTN = 0; const val PINE = 4; const val OAK = 6; const val BAOBAB = 8; const val PALM = 10; const val BUSH = 11
    private const val ROCKS_A = 12; private const val ROCKS_B = 13; private const val ROCKS_C = 17; private const val MOSSY = 22
    private const val REEDS = 20; private const val TUFT = 16; private const val LOG = 19
    private val PLANTS = intArrayOf(14, 15, 16, 18, 21, 23)       // bushes, white / purple / red flowers, grass tuft
    // part 214: painted scenery
    const val DEAD = 24; const val BOULDERS = 26; const val RIDGE = 27; const val RUIN = 30; const val FARM = 31
    /** Where each painted picture meets the ground, as a fraction of its height from the top (part 214: measured from the art). */
    private val ANCHOR = floatArrayOf(
        0.64f, 0.70f, 0.63f, 0.70f,                               // mountains (the middle of their diamond base)
        0.96f, 0.96f, 0.95f, 0.95f, 0.96f, 0.95f, 0.90f, 0.90f,   // pines, oaks, the second pine and oak, palm, bush
        0.78f, 0.78f, 0.78f, 0.78f, 0.78f, 0.78f, 0.78f, 0.78f, 0.78f, 0.78f, 0.78f, 0.78f,
        0.93f, 0.93f, 0.76f, 0.62f, 0.62f, 0.62f, 0.79f, 0.72f)   // dead trees, boulders, ridges, ruin, farmhouse
    /** Ground anchor (fraction of height from the top where the sprite meets the ground). */
    /** Part 212: share of forest squares with a tree, inside the woods and at their edge. */
    const val FOREST_FILL = 0.82f
    const val FOREST_EDGE_FILL = 0.5f
    fun anchorY(sprite: Int): Float = ANCHOR.getOrElse(sprite) { 0.78f }
    /** Little ground details that don't show at far zoom. */
    fun isDetail(sprite: Int): Boolean = sprite in 12 until DEAD

    private fun hash(x: Int, y: Int, salt: Int): Int {
        var h = x * 374761393 + y * 668265263 + salt * 1274126177
        h = (h xor (h ushr 13)) * 1274126177
        return (h xor (h ushr 16)) and 0x7fffffff
    }
    private fun rnd(x: Int, y: Int, salt: Int): Float = (hash(x, y, salt) % 10_000) / 10_000f

    fun place(tiles: RealmTiles): DecalSet {
        val n = ISO_MAP_CONFIG.GRID_SIZE
        val gx = ArrayList<Float>(); val gy = ArrayList<Float>(); val sp = ArrayList<Int>(); val w = ArrayList<Float>()
        fun add(x: Float, y: Float, s: Int, width: Float) { gx += x; gy += y; sp += s; w += width }
        fun t(x: Int, y: Int) = tiles.terrainAt(x, y)
        fun crowded(x: Int, y: Int, r: Int): Boolean {
            for (dy in -r..r) for (dx in -r..r) if (tiles.entityAt(x + dx, y + dy) >= 0) return true
            return false
        }
        val taken = BooleanArray(ISO_MAP_CONFIG.TILE_COUNT)
        // mountains: a 3x3 block that's mostly rock gets one painted mountain
        for (by in 0 until n / 3) for (bx in 0 until n / 3) {
            var c = 0; var sx = 0f; var sy = 0f
            for (y in by * 3 until by * 3 + 3) for (x in bx * 3 until bx * 3 + 3) if (t(x, y) == ISO_MAP_CONFIG.T_ROCK) { c++; sx += x + 0.5f; sy += y + 0.5f }
            if (c >= 5) {
                // part 214: a quarter of the highland blocks are long rocky ridges instead of peaks
                val ridge = rnd(bx, by, 5) < 0.25f
                add(sx / c + (rnd(bx, by, 1) - 0.5f) * 0.6f, sy / c + (rnd(bx, by, 2) - 0.5f) * 0.6f,
                    if (ridge) RIDGE + hash(bx, by, 3) % 3 else MTN + hash(bx, by, 3) % 4,
                    (if (ridge) 380f else 500f) * (0.85f + 0.3f * rnd(bx, by, 4)))
                for (y in by * 3 until by * 3 + 3) for (x in bx * 3 until bx * 3 + 3) taken[ISO_MAP_CONFIG.tileIndex(x, y)] = true
            }
        }
        // forests (part 212: real woods): nearly every forest square gets a tree, jittered and overlapping so the canopy
        // closes; thinner and smaller at the edges, bushes underneath, one species per stretch of woods with a few strays
        for (y in 0 until n) for (x in 0 until n) {
            if (t(x, y) != ISO_MAP_CONFIG.T_FOREST) continue
            if (crowded(x, y, 2)) continue   // a tree's jitter and canopy reach a square further than its spot
            val edge = t(x + 1, y) != ISO_MAP_CONFIG.T_FOREST || t(x - 1, y) != ISO_MAP_CONFIG.T_FOREST ||
                t(x, y + 1) != ISO_MAP_CONFIG.T_FOREST || t(x, y - 1) != ISO_MAP_CONFIG.T_FOREST
            val r = rnd(x, y, 21)
            if (r > (if (edge) FOREST_EDGE_FILL else FOREST_FILL)) {
                if (r > 0.96f) add(x + 0.5f, y + 0.5f, BUSH, 120f)          // a gap: undergrowth
                continue
            }
            val region = hash(x / 18, y / 18, 5) % 10
            var base = when { region < 6 -> PINE; region < 9 -> OAK; else -> BAOBAB }
            if (rnd(x, y, 22) < 0.12f) base = if (base == PINE) OAK else PINE     // strays
            val size = (if (edge) 175f else 215f) * (0.8f + 0.4f * rnd(x, y, 23))
            add(x + 0.5f + (rnd(x, y, 24) - 0.5f) * 0.7f, y + 0.5f + (rnd(x, y, 25) - 0.5f) * 0.7f, base + hash(x, y, 26) % 2, size)
        }
        // open ground: a few lone trees, plants and rocks; reeds and palms by the water; stones by the mountains
        for (y in 1 until n - 1) for (x in 1 until n - 1) {
            val tt = t(x, y); val i = ISO_MAP_CONFIG.tileIndex(x, y)
            if (taken[i]) continue
            val r = rnd(x, y, 11)
            if (tt == ISO_MAP_CONFIG.T_ROCK) {
                // part 214: rocky ridges and boulder piles among the stones
                if (r < 0.035f && !crowded(x, y, 2)) add(x + 0.5f, y + 0.5f, RIDGE + hash(x, y, 18) % 3, 300f * (0.85f + 0.3f * rnd(x, y, 19)))
                else if (r < 0.09f) add(x + 0.5f, y + 0.5f, BOULDERS, 150f)
                else if (r < 0.35f) add(x + 0.5f, y + 0.5f, if (r < 0.17f) ROCKS_A else if (r < 0.26f) ROCKS_B else ROCKS_C, 120f)
                continue
            }
            if (tt == ISO_MAP_CONFIG.T_MARSH) {   // the Black Soil: bare, with the odd boulder or dead log
                if (r < 0.03f && !crowded(x, y, 1)) add(x + 0.5f, y + 0.5f, when {
                    r < 0.012f -> DEAD + hash(x, y, 27) % 2   // part 214: dead trees in the Black Soil
                    r < 0.022f -> ROCKS_C
                    else -> LOG
                }, if (r < 0.012f) 175f else 105f)
                continue
            }
            if (tt >= ISO_MAP_CONFIG.T_BLOCKED_FROM || tt == ISO_MAP_CONFIG.T_DIRT || tt == ISO_MAP_CONFIG.T_FOREST) continue
            if (crowded(x, y, 1)) continue
            // part 214: now and then a farmstead in the meadows or an old ruined tower on the plains
            val site = rnd(x, y, 28)
            if (site < 0.0016f && !crowded(x, y, 3) && t(x + 1, y) == tt && t(x, y + 1) == tt && t(x - 1, y) == tt && t(x, y - 1) == tt) {
                if (tt == ISO_MAP_CONFIG.T_MEADOW && site < 0.001f) { add(x + 0.5f, y + 0.5f, FARM, 250f); continue }
                if (tt != ISO_MAP_CONFIG.T_MEADOW && site < 0.0007f) { add(x + 0.5f, y + 0.5f, RUIN, 230f); continue }
            }
            val byWater = t(x + 1, y) == ISO_MAP_CONFIG.T_WATER || t(x - 1, y) == ISO_MAP_CONFIG.T_WATER ||
                t(x, y + 1) == ISO_MAP_CONFIG.T_WATER || t(x, y - 1) == ISO_MAP_CONFIG.T_WATER
            val jx = x + 0.25f + rnd(x, y, 12) * 0.5f; val jy = y + 0.25f + rnd(x, y, 13) * 0.5f
            when {
                byWater && r < 0.22f -> add(jx, jy, if (r < 0.15f) REEDS else TUFT, 80f)
                byWater && r < 0.25f -> add(jx, jy, PALM, 150f)
                r < 0.010f -> add(jx, jy, OAK + hash(x, y, 14) % 2, 190f)
                r < 0.016f -> add(jx, jy, BAOBAB + hash(x, y, 15) % 2, 190f)
                r < 0.020f -> add(jx, jy, PINE + hash(x, y, 16) % 2, 180f)
                r < 0.024f -> add(jx, jy, BUSH, 130f)
                r < 0.027f -> add(jx, jy, MOSSY, 110f)
                r < 0.029f -> add(jx, jy, BOULDERS, 135f)
                r < 0.030f -> add(jx, jy, LOG, 110f)
                r < 0.050f -> add(jx, jy, PLANTS[hash(x, y, 17) % PLANTS.size], 80f)
            }
        }
        return DecalSet(gx.toFloatArray(), gy.toFloatArray(), sp.toIntArray(), w.toFloatArray())
    }
}
