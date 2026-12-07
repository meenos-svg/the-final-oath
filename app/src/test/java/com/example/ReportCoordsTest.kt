package com.example

import com.example.data.MapJump
import com.example.data.ReportCoords
import org.junit.Assert.assertEquals
import org.junit.Test

class ReportCoordsTest {
    @Test fun scoutUnitsBecomeSquares() {
        assertEquals(841L, ReportCoords.fromUnits(11781))   // 14 units a square
        assertEquals(0L, ReportCoords.fromUnits(-5))
        assertEquals(899L, ReportCoords.fromUnits(99_999))
    }

    @Test fun battleTilesBecomeSquares() {
        assertEquals(833L, ReportCoords.fromTiles(5001))    // 6 tiles a square
        assertEquals(77L, ReportCoords.fromTiles(465))
    }

    @Test fun goAsksForTheMapAndTheSpot() {
        val before = MapJump.openMap.value
        MapJump.go(12, 34)
        assertEquals(12L to 34L, MapJump.request.value)
        assertEquals(before + 1, MapJump.openMap.value)
        MapJump.request.value = null
    }
}
