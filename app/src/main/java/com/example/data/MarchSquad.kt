package com.example.data

/**
 * Part 235: where each soldier of a 16-direction march squad stands, relative to the march's point on screen.
 * Five soldiers: a leader in front and a 2x2 block behind, turned to face the heading. Pure maths so it is tested.
 */
object MarchSquad {
    /** One soldier: screen offset from the squad centre, and a walk-cycle head start so they don't step in lockstep. */
    data class Slot(val dx: Float, val dy: Float, val phaseMs: Long, val leader: Boolean = false)

    /** (forward, side) in squad units, and each soldier's step offset. */
    private val FORMATION = listOf(
        Triple(1.15f, 0f, 0L),
        Triple(0.35f, -0.62f, 160L),
        Triple(0.35f, 0.62f, 330L),
        Triple(-0.5f, -0.62f, 90L),
        Triple(-0.5f, 0.62f, 250L),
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
            Slot(gx, gy * 0.5f, phase, leader = i == 0)
        }.sortedBy { it.dy }
    }
}
