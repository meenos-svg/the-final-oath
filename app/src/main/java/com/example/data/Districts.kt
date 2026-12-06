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
