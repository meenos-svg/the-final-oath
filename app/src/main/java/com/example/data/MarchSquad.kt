package com.example.data

/**
 * Part 235: where each soldier of a 16-direction march squad stands, relative to the march's point on screen.
 * Five soldiers: a leader in front and a 2x2 block behind, turned to face the heading. Pure maths so it is tested.
 */
object MarchSquad {
    /** One soldier: screen offset from the squad centre, and a walk-cycle head start so they don't step in lockstep. */
    data class Slot(val dx: Float, val dy: Float, val phaseMs: Long, val leader: Boolean = false, val index: Int = 0)

    /** Part 239: the troop kinds a march can carry, in the order they stand from front to back. */
    enum class Troop { CAVALRY, INFANTRY, SIEGE, ARCHERS }

    /**
     * Part 239: which troop each of the squad's [slots] soldiers is, shared out by how many of each were sent, so a
     * march that's mostly infantry with some archers shows mostly infantry and fewer archers. Every kind that was
     * sent gets at least one soldier (while there are soldiers to go round); the list runs front to back:
     * horsemen and foot soldiers lead, siege and archers follow. Nothing sent: all infantry.
     */
    fun troopSlots(infantry: Long, cavalry: Long, archers: Long, siege: Long, slots: Int = FORMATION.size): List<Troop> {
        val counts = linkedMapOf(Troop.CAVALRY to cavalry, Troop.INFANTRY to infantry, Troop.SIEGE to siege, Troop.ARCHERS to archers)
            .filterValues { it > 0 }
        if (counts.isEmpty() || slots <= 0) return List(slots.coerceAtLeast(0)) { Troop.INFANTRY }
        val total = counts.values.sum().toDouble()
        // largest-remainder shares, then make sure everyone sent is seen (taking from the biggest group)
        val share = counts.mapValues { (_, n) -> n * slots / total }
        val got = share.mapValues { (_, v) -> kotlin.math.floor(v).toInt() }.toMutableMap()
        var left = slots - got.values.sum()
        for (t in share.keys.sortedByDescending { share.getValue(it) - got.getValue(it) }) { if (left <= 0) break; got[t] = got.getValue(t) + 1; left-- }
        for (t in counts.keys.sortedBy { counts.getValue(it) }) {
            if (got.getValue(t) == 0) {
                val biggest = got.maxByOrNull { it.value }!!.key
                if (got.getValue(biggest) > 1) { got[biggest] = got.getValue(biggest) - 1; got[t] = 1 }
            }
        }
        return Troop.values().flatMap { t -> List(got[t] ?: 0) { t } }
    }

    /**
     * (forward, side) in squad units, and each soldier's step offset. Part 240: formal rows, two ranks of three
     * marching in step (the front rank's middle soldier leads); front to back, so troop kinds fill the front rank
     * first. Only a few milliseconds apart, so the step reads as drilled, not robotic.
     */
    private val FORMATION = listOf(
        Triple(0.55f, 0f, 0L),
        Triple(0.55f, -0.8f, 30L),
        Triple(0.55f, 0.8f, 15L),
        Triple(-0.55f, 0f, 40L),
        Triple(-0.55f, -0.8f, 10L),
        Triple(-0.55f, 0.8f, 25L),
    )

    /** Ground distance between soldiers, in screen pixels at map zoom 1. */
    const val SPACING = 26f

    /** Feet position inside a Sprite Forge cell (anchor y / cell height). */
    const val ANCHOR_Y = 78f / 96f

    /**
     * Slots for a squad heading (hx, hy) on screen (y down), sorted far to near so nearer soldiers draw on top.
     * The iso map squashes ground depth by half on screen, so the heading is un-squashed, the formation turned on
     * the ground, then squashed back.
     */
    fun layout(hx: Float, hy: Float, spacing: Float = SPACING): List<Slot> {
        var fx = hx; var fy = hy * 2f
        val len = kotlin.math.sqrt(fx * fx + fy * fy)
        if (len < 1e-4f) { fx = 1f; fy = 0f } else { fx /= len; fy /= len }
        val sx = -fy; val sy = fx
        return FORMATION.mapIndexed { i, (f, s, phase) ->
            val gx = (fx * f + sx * s) * spacing
            val gy = (fy * f + sy * s) * spacing
            Slot(gx, gy * 0.5f, phase, leader = i == 0, index = i)
        }.sortedBy { it.dy }
    }
}
