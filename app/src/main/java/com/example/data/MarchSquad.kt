package com.example.data

/**
 * Part 235: where each soldier of a 16-direction march squad stands, relative to the march's point on screen.
 * Part 240: a leader in front and a block of four ranks of five behind, turned to face the heading. Pure maths so it is tested.
 */
object MarchSquad {
    /** One soldier: screen offset from the squad centre, and a walk-cycle head start so they don't step in lockstep. */
    data class Slot(val dx: Float, val dy: Float, val phaseMs: Long, val leader: Boolean = false, val index: Int = 0, val beast: Boolean = false)

    /** Part 239: the troop kinds a march can carry, in the order they stand from front to back. */
    enum class Troop { CAVALRY, INFANTRY, SIEGE, ARCHERS }

    /**
     * Part 239: which troop each of the squad's [slots] soldiers is, shared out by how many of each were sent, so a
     * march that's mostly infantry with some archers shows mostly infantry and fewer archers. Every kind that was
     * sent gets at least one soldier (while there are soldiers to go round); the list runs front to back:
     * horsemen and foot soldiers lead, siege and archers follow. Nothing sent: all infantry.
     */
    fun troopSlots(infantry: Long, cavalry: Long, archers: Long, siege: Long, slots: Int = FORMATION.first.size): List<Troop> {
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
     * (forward, side) in squad units, and each soldier's step offset. Part 240: formal rows. The leader walks alone
     * out in front, then four ranks of five marching in step. Part 243: open order, each soldier with room around
     * him, so the troop kinds in a march can be told apart at a glance. Listed front to back, so troop kinds
     * fill the front ranks first. Steps are only a few milliseconds apart, so it reads as drilled, not robotic.
     */
    private const val RANKS = 4
    private const val FILES = 5
    /** Part 243: gaps in squad units (one unit = [SPACING] pixels). Were 0.5 between ranks and 0.55 between files. */
    const val RANK_GAP = 1.0f
    /** Part 249 (the reference march): soldiers stand close side by side in each line across the path ... */
    const val FILE_GAP = 0.7f
    /** ... and each troop kind keeps its own lines, with a wider gap before the next kind. */
    const val KIND_GAP = 1.8f
    private const val FIRST_RANK_AT = 0.9f
    private const val LEADER_AT = 2.4f
    /** Part 249: the beast walks well clear of the last line (it is drawn bigger now). */
    private const val BEAST_BEHIND = 2.3f

    /**
     * Part 249: (forward, side, step offset) for the leader and the 20 soldiers, then the beast. [kinds] names what
     * each slot is (slot 0 is the leader; slots run front to back and each kind's are together): every kind starts
     * a new line, lines hold up to five, and a gap sets each kind apart. null: all one kind, four lines of five.
     */
    fun formation(kinds: List<String?>? = null): Pair<List<Triple<Float, Float, Long>>, Triple<Float, Float, Long>> {
        val n = RANKS * FILES
        val spots = ArrayList<Triple<Float, Float, Long>>(n + 1)
        spots.add(Triple(LEADER_AT, 0f, 0L))
        // the soldiers' kinds in order, cut into runs of one kind, each run into lines of up to five
        val kind = (1..n).map { kinds?.getOrNull(it) }
        var at = FIRST_RANK_AT
        var i = 0
        var first = true
        while (i < n) {
            var end = i
            while (end < n && kind[end] == kind[i]) end++
            if (!first) at -= KIND_GAP - RANK_GAP
            first = false
            var k = i
            while (k < end) {
                val inLine = minOf(FILES, end - k)
                for (f in 0 until inLine) {
                    val slot = 1 + k + f
                    spots.add(Triple(at, (f - (inLine - 1) / 2f) * FILE_GAP, (slot * 7L) % 50L))
                }
                k += inLine
                at -= RANK_GAP
            }
            i = end
        }
        return spots to Triple(at + RANK_GAP - BEAST_BEHIND, 0f, 0L)
    }

    private val FORMATION = formation()

    /** Ground distance between soldiers, in screen pixels at map zoom 1. */
    const val SPACING = 26f

    /** Feet position inside a Sprite Forge cell (anchor y / cell height). */
    const val ANCHOR_Y = 78f / 96f

    /**
     * Slots for a squad heading (hx, hy) on screen (y down), sorted far to near so nearer soldiers draw on top.
     * The iso map squashes ground depth by half on screen, so the heading is un-squashed, the formation turned on
     * the ground, then squashed back.
     */
    fun layout(hx: Float, hy: Float, spacing: Float = SPACING, beast: Boolean = false, kinds: List<String?>? = null): List<Slot> {
        var fx = hx; var fy = hy * 2f
        val len = kotlin.math.sqrt(fx * fx + fy * fy)
        if (len < 1e-4f) { fx = 1f; fy = 0f } else { fx /= len; fy /= len }
        val sx = -fy; val sy = fx
        val (rows, beastAt) = if (kinds == null) FORMATION else formation(kinds)
        val spots = if (beast) rows + beastAt else rows
        return spots.mapIndexed { i, (f, s, phase) ->
            val gx = (fx * f + sx * s) * spacing
            val gy = (fy * f + sy * s) * spacing
            Slot(gx, gy * 0.5f, phase, leader = i == 0, index = i, beast = i == rows.size)
        }.sortedBy { it.dy }
    }
}
