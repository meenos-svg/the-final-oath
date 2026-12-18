package com.example

import com.example.audio.GameAudio
import org.junit.Assert.assertTrue
import org.junit.Test

/** Part 250: every effect the game plays has a sound file, so none is silent. */
class GameSfxTest {
    private fun sfx(name: String) = listOf("mp3", "ogg", "wav").flatMap { ext ->
        listOf(java.io.File("src/main/assets/audio/sfx/$name.$ext"), java.io.File("app/src/main/assets/audio/sfx/$name.$ext"))
    }.firstOrNull { it.exists() }

    @Test fun everyEffectHasASmallSoundFile() {
        for (n in GameAudio.SFX) {
            val f = sfx(n)
            assertTrue("$n has a file in assets/audio/sfx", f != null)
            assertTrue("$n is small", f!!.length() in 5_000L..120_000L)
        }
    }
}
