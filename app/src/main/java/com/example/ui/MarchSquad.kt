package com.example.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.data.Decor
import com.example.data.MarchSquad

/**
 * Part 235: a march walking as a squad (Part 240: a leader and four ranks of five), each soldier drawn from a 16-direction Sprite Forge sheet, so the
 * army turns smoothly to any heading instead of flipping between 3 views. The owner's colour is the ring at its feet.
 */
fun DrawScope.drawMarchSquad(sheet: ImageBitmap, name: String, wx: Float, wy: Float, hx: Float, hy: Float, color: Color, clockMs: Long,
                             leaderSheet: ImageBitmap? = null,
                             /** Part 239: per formation slot (front to back), the sheet that soldier walks as; null = [sheet]. */
                             troopArt: List<Pair<String, ImageBitmap>?>? = null,
                             /** Part 241: the beast that walks behind the rows (sheet name and art), if the army has one. */
                             beastArt: Pair<String, ImageBitmap>? = null) {
    val dirs = Decor.ANIMS[name]?.dirs ?: 16
    val dir = Decor.marchDirIndex(hx, hy, dirs)
    drawIsoRing(wx, wy + 4f, 66f, Color(0x66000000))
    drawIsoRing(wx, wy + 4f, 68f, color.copy(alpha = 0.85f), 4f)
    val leaderName = Decor.marchLeaderSheet(name)
    for (slot in MarchSquad.layout(hx, hy, beast = beastArt != null, kinds = troopArt?.map { it?.first })) {   // part 249: each kind in its own lines
        // the leader (front) can be a different unit: a banner bearer or officer, when the skin has that sheet
        val own = if (slot.beast) beastArt else troopArt?.getOrNull(slot.index)
        val useLeader = own == null && slot.leader && leaderSheet != null && Decor.ANIMS.containsKey(leaderName)
        val img = own?.second ?: if (useLeader) leaderSheet!! else sheet
        val (src, sz) = DecorAnimArt.cell(own?.first ?: if (useLeader) leaderName else name, img, if (slot.leader || slot.beast) clockMs + slot.phaseMs else 0L, dir)   // part 240: the hero walks; the rows are a still snapshot; part 247: the beast walks too
        // part 240: rank-and-file soldiers small (they just show the march going out and back), so the block reads as one unit
        val w = when { slot.leader -> 118f; slot.beast -> 150f; else -> 62f }   // part 249: the beast towers over the lines, as in the reference
        val h = w * sz.height / sz.width
        val x = wx + slot.dx; val y = wy + slot.dy
        val left = (x - w / 2).toInt(); val top = (y - h * MarchSquad.ANCHOR_Y).toInt()
        drawCastShadow(img, src, sz, left, top, w.toInt(), h.toInt(), x, y)
        drawImage(img, src, sz, IntOffset(left, top), IntSize(w.toInt(), h.toInt()), filterQuality = Gfx.sprite)
    }
}
