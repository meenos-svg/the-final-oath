package com.example

import com.example.audio.GameAudio
import org.junit.Assert.assertTrue
import org.junit.Test

/** Part 246: the training halls' battle cries ship and are loaded. */
class BattleCryTest {
    private fun sfx(name: String) = listOf(java.io.File("src/main/assets/audio/sfx/$name.ogg"), java.io.File("app/src/main/assets/audio/sfx/$name.ogg"))
        .firstOrNull { it.exists() }

    @Test fun theBattleCriesShipAndAreLoaded() {
        for (n in listOf("troops_open", "troops_train")) {
            assertTrue("$n is loaded", n in GameAudio.SFX)
            val f = sfx(n)
            assertTrue("$n.ogg is in assets", f != null)
            assertTrue("$n.ogg is small", f!!.length() in 5_000L..120_000L)
        }
    }
}
