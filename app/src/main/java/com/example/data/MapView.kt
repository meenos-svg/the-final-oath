package com.example.data

import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Part 159: where the realm map is looking, in map squares. Castles load for the area around it
 * (instead of the 200 strongest in the realm), so every castle near you shows, however full the realm.
 */
object MapView {
    /** Squares loaded around the centre in each direction (a 2R x 2R box). */
    const val RADIUS = 70
    /** Reload once the view has moved this far from where castles were last loaded. */
    const val RELOAD_AFTER = 25
    /** Most castles loaded at once (the 2R box of a full district fits well under it). */
    const val MAX_CASTLES = 600

    val center = MutableStateFlow<Pair<Int, Int>?>(null)

    /** Server-unit bounds (squares × SERVER_MAP_SCALE) of the box around [c]: minX, maxX, minY, maxY. */
    fun bounds(c: Pair<Int, Int>): LongArray = longArrayOf(
        (c.first - RADIUS).coerceAtLeast(0).toLong() * SERVER_MAP_SCALE,
        (c.first + RADIUS + 1).toLong() * SERVER_MAP_SCALE,
        (c.second - RADIUS).coerceAtLeast(0).toLong() * SERVER_MAP_SCALE,
        (c.second + RADIUS + 1).toLong() * SERVER_MAP_SCALE)

    /** Part 169: the centre snapped to a [RELOAD_AFTER] grid, so area loads restart only when the view really moves. */
    fun step(c: Pair<Int, Int>): Pair<Int, Int> =
        (c.first / RELOAD_AFTER * RELOAD_AFTER + RELOAD_AFTER / 2) to (c.second / RELOAD_AFTER * RELOAD_AFTER + RELOAD_AFTER / 2)

    fun far(a: Pair<Int, Int>?, b: Pair<Int, Int>): Boolean =
        a == null || kotlin.math.abs(a.first - b.first) >= RELOAD_AFTER || kotlin.math.abs(a.second - b.second) >= RELOAD_AFTER
}
