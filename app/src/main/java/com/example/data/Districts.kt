package com.example.data

/**
 * Part 170: the realm's districts, the same geometry as the server's cf_district_slot / cf_on_wall.
 *   1 Northwatch (north-west)  2 Frostcrag (north-east)  3 Duskmarsh (south-west)  4 Sunspire (south-east)
 *   5 The Crownlands: squares 300-599 x 300-599 in the middle.
 * The 4 outer districts are L-shapes split by x = 450 and y = 450 around the Crownlands; 3-square walls on every border.
 */
object Districts {
    val NAMES = arrayOf("", "Northwatch", "Frostcrag", "Duskmarsh", "Sunspire", "The Crownlands")

    fun slot(x: Long, y: Long): Int = when {
        x in 300..599 && y in 300..599 -> 5
        y < 450 -> if (x < 450) 1 else 2
        else -> if (x < 450) 3 else 4
    }

    fun nameAt(x: Long, y: Long): String = NAMES[slot(x, y)]

    fun onWall(x: Long, y: Long): Boolean =
        (x in 449..451 && (y < 302 || y > 597)) || (y in 449..451 && (x < 302 || x > 597)) ||
            ((x in 299..301 || x in 598..600) && y in 299..600) || ((y in 299..301 || y in 598..600) && x in 299..600)
}

/** Part 171: the district layout of one realm, from realm_layout (gates and capitals with their state). */
data class DistrictGate(val code: String, val name: String, val a: Int, val b: Int, val level: Int, val x: Int, val y: Int,
                        val state: String, val holderTag: String?,
                        /** part 171: its landmark id (attacks, garrisons) and open siege (DECLARED / ACTIVE) */
                        val id: String = "", val siege: String? = null,
                        /** part 184: the alliance whose supply line this gate bridges now (19 x 19 over the wall), and whether it can bridge */
                        val bridgeId: String? = null, val bridgeTag: String? = null, val bridging: Boolean = false) {
    val open: Boolean get() = state == "OPEN"
}
data class DistrictCapital(val id: String, val name: String, val kind: String, val slot: Int, val x: Int, val y: Int, val holderTag: String?,
                           val siege: String? = null)
data class DistrictInfo(val slot: Int, val name: String, val cap: Int, val lords: Int, val bots: Int, val rulerTag: String?)
data class RealmLayout(val phase: String, val launched: Boolean, val districts: List<DistrictInfo>,
                       val gates: List<DistrictGate>, val capitals: List<DistrictCapital>) {
    companion object {
        /** The fixed layout every realm has (all gates open) until the server's answer arrives. */
        val DEFAULT = RealmLayout("PREVIEW", false, emptyList(), DistrictGeometry.GATES.map {
            DistrictGate(it.code, it.name, it.a, it.b, it.level, it.x, it.y, "OPEN", null)
        }, emptyList())
    }
}

object DistrictGeometry {
    class GateDef(val code: String, val a: Int, val b: Int, val level: Int, val x: Int, val y: Int, val name: String)
    /** Same as the server's cf_gate_defs (centre squares). */
    val GATES = listOf(
        GateDef("g12", 1, 2, 1, 450, 150, "Northwatch-Frostcrag Gate"), GateDef("g24", 2, 4, 1, 750, 450, "Frostcrag-Sunspire Gate"),
        GateDef("g34", 3, 4, 1, 450, 750, "Duskmarsh-Sunspire Gate"), GateDef("g13", 1, 3, 1, 150, 450, "Northwatch-Duskmarsh Gate"),
        GateDef("i1", 1, 5, 2, 375, 300, "Northwatch Imperial Gate"), GateDef("i2", 2, 5, 2, 600, 375, "Frostcrag Imperial Gate"),
        GateDef("i4", 4, 5, 2, 525, 600, "Sunspire Imperial Gate"), GateDef("i3", 3, 5, 2, 300, 525, "Duskmarsh Imperial Gate"))
    /** Where each district's name is written on the zoomed-out map (squares). */
    val LABELS = arrayOf(0 to 0, 200 to 200, 700 to 200, 200 to 700, 700 to 700, 450 to 360)

    /**
     * The gates a march passes from (fx, fy) to (tx, ty), in squares: the shortest way through [passable] gates, the
     * same search as the server's cf_route_units. Empty = same district (straight line) or no way through.
     */
    /** Length in squares of the way from (fx, fy) to (tx, ty): straight in a district, through [passable] gates between. */
    fun routeLength(fx: Float, fy: Float, tx: Float, ty: Float, passable: List<DistrictGate>): Float {
        val r = route(fx, fy, tx, ty, passable)
        var d = 0f; var x = fx; var y = fy
        for (g in r) { val gx = g.x + 0.5f; val gy = g.y + 0.5f; d += kotlin.math.hypot(gx - x, gy - y); x = gx; y = gy }
        return d + kotlin.math.hypot(tx - x, ty - y)
    }

    fun route(fx: Float, fy: Float, tx: Float, ty: Float, passable: List<DistrictGate>): List<DistrictGate> {
        val from = Districts.slot(fx.toLong(), fy.toLong()); val to = Districts.slot(tx.toLong(), ty.toLong())
        if (from == to) return emptyList()
        var best = Float.MAX_VALUE; var bestPath: List<DistrictGate> = emptyList()
        fun dist(ax: Float, ay: Float, bx: Float, by: Float) = kotlin.math.hypot(ax - bx, ay - by)
        fun walk(slot: Int, px: Float, py: Float, d: Float, path: List<DistrictGate>) {
            if (d >= best) return
            if (slot == to) { val total = d + dist(px, py, tx, ty); if (total < best) { best = total; bestPath = path }; return }
            if (path.size >= 4) return
            for (g in passable) {
                if (g in path || (g.a != slot && g.b != slot)) continue
                val gx = g.x + 0.5f; val gy = g.y + 0.5f
                walk(if (g.a == slot) g.b else g.a, gx, gy, d + dist(px, py, gx, gy), path + g)
            }
        }
        walk(from, fx, fy, 0f, emptyList())
        return bestPath
    }
}
