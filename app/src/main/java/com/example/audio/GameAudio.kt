package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Part 205: music and sound effects.
 *
 * Music: assets/audio/music/<track>.mp3 (castle, realm, war), looped, faded in and out, crossfaded on a change, paused
 * while the app is in the background. Effects: assets/audio/sfx/<name>.mp3 (or .ogg / .wav), played through a SoundPool.
 * A missing file is simply silent, so tracks and effects can be added one at a time. Settings live on the phone.
 */
object GameAudio {
    /** The effects the game plays, by file name. */
    val SFX = listOf("build_done", "victory", "defeat", "march", "teleport", "summon", "collect", "notify",
        "troops_open", "troops_train")   // part 246: battle cries for the training halls
    private val EXTS = listOf("mp3", "ogg", "wav")

    private const val FILE = "crownfall_audio"
    private var app: Context? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    data class Settings(val music: Boolean = true, val musicVol: Float = 0.45f, val sfx: Boolean = true, val sfxVol: Float = 0.8f)
    private val _settings = MutableStateFlow(Settings())
    val settings: StateFlow<Settings> = _settings

    // ---- music
    private var player: MediaPlayer? = null
    private var playing: String? = null
    private var wanted: String? = null
    private var level = 0f           // the current fade level 0..1 (times the music volume)
    private var fade: Job? = null
    private var foreground = true

    // ---- effects
    private var pool: SoundPool? = null
    private val ids = HashMap<String, Int>()
    private val lastPlayed = HashMap<String, Long>()

    fun init(ctx: Context) {
        if (app != null) return
        val c = ctx.applicationContext
        app = c
        val p = c.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        _settings.value = Settings(p.getBoolean("music", true), p.getFloat("music_vol", 0.45f), p.getBoolean("sfx", true), p.getFloat("sfx_vol", 0.8f))
        val sp = SoundPool.Builder().setMaxStreams(4).setAudioAttributes(
            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
        ).build()
        pool = sp
        scope.launch(Dispatchers.IO) {
            SFX.forEach { name -> asset("sfx", name)?.let { path -> runCatching { c.assets.openFd(path).use { fd -> ids[name] = sp.load(fd, 1) } } } }
        }
    }

    private fun asset(dir: String, name: String): String? {
        val c = app ?: return null
        val have = runCatching { c.assets.list("audio/$dir")?.toSet() }.getOrNull() ?: return null
        return EXTS.map { "$name.$it" }.firstOrNull { it in have }?.let { "audio/$dir/$it" }
    }

    fun update(s: Settings) {
        _settings.value = s
        app?.getSharedPreferences(FILE, Context.MODE_PRIVATE)?.edit()
            ?.putBoolean("music", s.music)?.putFloat("music_vol", s.musicVol)?.putBoolean("sfx", s.sfx)?.putFloat("sfx_vol", s.sfxVol)?.apply()
        if (!s.music) fadeTo(0f, stopAfter = true) else { applyVolume(); music(wanted) }
    }

    /** Ask for a track ("castle", "realm", "war"); null stops the music. Calling again with the same track does nothing. */
    fun music(track: String?) {
        wanted = track
        if (!_settings.value.music || !foreground || track == null) { if (track == null || !_settings.value.music) fadeTo(0f, stopAfter = true); return }
        if (track == playing && player != null) { fadeTo(1f); return }
        val path = asset("music", track) ?: return   // no file yet: keep what is playing
        val c = app ?: return
        fade?.cancel()
        fade = scope.launch {
            // fade the old one out, then start the new one from silence
            while (level > 0f && player != null) { level = (level - 0.05f).coerceAtLeast(0f); applyVolume(); delay(40) }
            player?.runCatching { stop(); release() }
            player = null; playing = null
            val mp = runCatching {
                MediaPlayer().apply {
                    c.assets.openFd(path).use { fd -> setDataSource(fd.fileDescriptor, fd.startOffset, fd.length) }
                    setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                    isLooping = true
                    setVolume(0f, 0f)
                    prepare()
                    start()
                }
            }.getOrNull() ?: return@launch
            player = mp; playing = track; level = 0f
            while (level < 1f) { level = (level + 0.025f).coerceAtMost(1f); applyVolume(); delay(40) }
        }
    }

    private fun fadeTo(target: Float, stopAfter: Boolean = false) {
        fade?.cancel()
        fade = scope.launch {
            while (kotlin.math.abs(level - target) > 0.01f && player != null) {
                level += if (target > level) 0.025f else -0.05f
                level = level.coerceIn(0f, 1f); applyVolume(); delay(40)
            }
            level = target; applyVolume()
            if (stopAfter && target == 0f) { player?.runCatching { stop(); release() }; player = null; playing = null }
        }
    }

    private fun applyVolume() {
        val v = level * _settings.value.musicVol
        player?.runCatching { setVolume(v, v) }
    }

    /** The app went to the background (true) or came back (false). */
    fun background(isBackground: Boolean) {
        foreground = !isBackground
        if (isBackground) { fade?.cancel(); player?.runCatching { pause() } }
        else if (_settings.value.music) {
            val mp = player
            if (mp != null && playing == wanted) { runCatching { mp.start() }; fadeTo(1f) } else music(wanted)
        }
    }

    /** Play an effect by name; the same effect at most every 400 ms. */
    fun sfx(name: String) {
        val s = _settings.value
        if (!s.sfx || !foreground) return
        val id = ids[name] ?: return
        val now = System.currentTimeMillis()
        if (now - (lastPlayed[name] ?: 0L) < 400L) return
        lastPlayed[name] = now
        pool?.play(id, s.sfxVol, s.sfxVol, 1, 0, 1f)
    }
}
