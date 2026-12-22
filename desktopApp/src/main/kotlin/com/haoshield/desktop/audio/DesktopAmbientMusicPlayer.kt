package com.haoshield.desktop.audio

import com.haoshield.domain.audio.SessionMusic
import com.haoshield.domain.repository.SettingsRepository
import java.io.BufferedInputStream
import java.io.File
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.Clip
import javax.sound.sampled.DataLine
import javax.sound.sampled.FloatControl
import kotlin.math.log10
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * The desktop session's sound. The practice path plays Pudu, kept on the machine after the first
 * fetch; every other path plays the bundled track. If Pudu is not yet kept and cannot be fetched,
 * the bundled track plays instead.
 */
class DesktopAmbientMusicPlayer(
    private val settingsRepository: SettingsRepository,
    private val cache: DesktopSessionMusicCache,
    private val scope: CoroutineScope,
) {
    private val lock = Mutex()
    private var clip: Clip? = null
    private var startedForSession: Long? = null

    private val _playing = MutableStateFlow(false)
    val playing: StateFlow<Boolean> = _playing.asStateFlow()

    fun isPlaying(): Boolean = clip?.isRunning == true

    fun play() {
        scope.launch { playNow() }
    }

    fun playAtSessionStart(sessionId: Long) {
        if (startedForSession == sessionId) return
        startedForSession = sessionId
        play()
    }

    fun pause() {
        clip?.takeIf { it.isRunning }?.stop()
        _playing.value = isPlaying()
    }

    fun stop() {
        clip?.run {
            runCatching {
                stop()
                close()
            }
        }
        clip = null
        _playing.value = false
        startedForSession = null
    }

    private suspend fun playNow() = lock.withLock {
        val current = clip
        if (current != null) {
            if (!current.isRunning) runCatching { current.loop(Clip.LOOP_CONTINUOUSLY) }
            _playing.value = isPlaying()
            return
        }
        startTrack()
        _playing.value = isPlaying()
    }

    private suspend fun startTrack() {
        stopKeepingSession()
        val way = settingsRepository.observeWayIn().first()
        if (SessionMusic.usesPudu(way)) {
            scope.launch(Dispatchers.IO) { cache.keepPudu() }
            if (cache.isPuduKept() && startFile(cache.puduFile())) return
            if (withContext(Dispatchers.IO) { cache.keepPudu() } && startFile(cache.puduFile())) return
        }
        startBundled()
    }

    private fun stopKeepingSession() {
        clip?.run {
            runCatching {
                stop()
                close()
            }
        }
        clip = null
        _playing.value = false
    }

    private fun startFile(file: File): Boolean = runCatching {
        file.inputStream().use { input ->
            openClip(BufferedInputStream(input))
        }
    }.getOrDefault(false)

    private fun startBundled(): Boolean = runCatching {
        val stream = javaClass.getResourceAsStream("/deep_rest.ogg") ?: return false
        stream.use { openClip(BufferedInputStream(it)) }
    }.getOrDefault(false)

    private fun openClip(input: BufferedInputStream): Boolean {
        val audio = AudioSystem.getAudioInputStream(input)
        val info = DataLine.Info(Clip::class.java, audio.format)
        val next = AudioSystem.getLine(info) as Clip
        next.open(audio)
        setQuiet(next)
        next.loop(Clip.LOOP_CONTINUOUSLY)
        clip = next
        return next.isRunning
    }

    private fun setQuiet(clip: Clip) {
        val control = clip.getControl(FloatControl.Type.MASTER_GAIN) as? FloatControl ?: return
        val gain = (20.0 * log10(VOLUME.toDouble())).toFloat()
            .coerceIn(control.minimum, control.maximum)
        control.value = gain
    }

    private companion object {
        const val VOLUME = 0.22f
    }
}
