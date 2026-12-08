package com.example.ui

import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize

/**
 * Part 210: shadows cast by the sun. The sun sits up and to the left of the map (where High's sun shafts come from),
 * so each castle, monster and army lays a flattened, darkened copy of itself on the ground, falling down and to the
 * right from its feet. Medium and High only; Low keeps the plain round patch.
 */
object CastShadow {
    /** How flat the shadow lies (its height against the art's). */
    const val FLATTEN = 0.42f
    /** How far it leans right for each unit of height. */
    const val LEAN = 0.62f

    /** How dark: a touch deeper on High, where the light is warmer. */
    fun alpha(level: Quality): Float = when (level) { Quality.LOW -> 0f; Quality.MEDIUM -> 0.26f; Quality.HIGH -> 0.34f }

    /**
     * Where a point of the art lands on the ground: [dx], [dy] are its offset from the feet (dy < 0 is above them).
     * Above the feet falls below them, flattened, and leans right. Returned as (x, y) offsets from the feet.
     */
    fun project(dx: Float, dy: Float): Pair<Float, Float> = (dx - LEAN * dy) to (-FLATTEN * dy)

    internal val tint by lazy { ColorFilter.tint(Color(0xFF05080C), BlendMode.SrcIn) }
    internal val matrix by lazy { Matrix().apply {
        // x' = x - LEAN*y, y' = -FLATTEN*y (Compose's matrix: index 4 is the y→x term, 5 the y scale)
        values[Matrix.SkewX] = -LEAN
        values[Matrix.ScaleY] = -FLATTEN
    } }
}

/** Part 210: the cast shadow of one frame of art whose feet stand at ([footX], [footY]). */
fun DrawScope.drawCastShadow(art: ImageBitmap, src: IntOffset, srcSize: IntSize, left: Int, top: Int, w: Int, h: Int,
                             footX: Float, footY: Float, fade: Float = 1f) {
    val a = CastShadow.alpha(Gfx.level) * fade
    if (a <= 0f) return
    withTransform({ translate(footX, footY); transform(CastShadow.matrix); translate(-footX, -footY) }) {
        drawImage(art, src, srcSize, IntOffset(left, top), IntSize(w, h), alpha = a,
            colorFilter = CastShadow.tint, filterQuality = Gfx.sprite)
    }
}
