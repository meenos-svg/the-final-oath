package com.example

import com.example.data.EntityKind
import com.example.data.ISO_MAP_CONFIG
import com.example.ui.fitSpriteW
import org.junit.Assert.assertEquals
import org.junit.Test

class SpriteFitTest {
    @Test fun castleFitsItsTwoByTwoBase() {
        val base = 2 * ISO_MAP_CONFIG.TILE_WIDTH
        assertEquals(base, fitSpriteW(EntityKind.CITY, 380f, 2), 0.01f)   // a skinned castle used to spill over
        assertEquals(200f, fitSpriteW(EntityKind.CITY, 200f, 2), 0.01f)   // never enlarged
    }

    @Test fun smallThingsFitOneTile() {
        assertEquals(ISO_MAP_CONFIG.TILE_WIDTH * 1.1f, fitSpriteW(EntityKind.MONSTER, 170f, 1), 0.01f)
    }

    @Test fun bigThingsKeepTheirSize() {
        assertEquals(1150f, fitSpriteW(EntityKind.CITADEL, 1150f, 9), 0.01f)
    }
}
