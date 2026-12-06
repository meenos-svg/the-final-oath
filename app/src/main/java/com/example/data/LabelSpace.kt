package com.example.data

/**
 * Part 158: screen rectangles already taken by castle name plates this frame, so a crowded map
 * draws each plate only where it fits (one allocation, reused every frame).
 */
class LabelSpace(capacity: Int = 512) {
    private val r = FloatArray(capacity * 4)
    var count = 0
        private set

    fun reset() { count = 0 }

    /** Does a plate centred on [cx] with its top at [top] stay clear of every placed plate (with [pad] around it)? */
    fun fits(cx: Float, top: Float, w: Float, h: Float, pad: Float = 2f): Boolean {
        val l = cx - w / 2 - pad; val t = top - pad; val rr = cx + w / 2 + pad; val b = top + h + pad
        var i = 0
        while (i < count * 4) {
            if (l < r[i + 2] && rr > r[i] && t < r[i + 3] && b > r[i + 1]) return false
            i += 4
        }
        return true
    }

    fun add(cx: Float, top: Float, w: Float, h: Float) {
        if (count * 4 >= r.size) return       // full: later plates are still drawn, just not tracked
        val i = count * 4
        r[i] = cx - w / 2; r[i + 1] = top; r[i + 2] = cx + w / 2; r[i + 3] = top + h
        count++
    }
}
