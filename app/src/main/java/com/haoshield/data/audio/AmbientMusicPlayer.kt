package com.haoshield.data.audio

import android.content.Context
import android.media.MediaPlayer
import com.haoshield.R
import com.haoshield.domain.audio.SessionMusic
import com.haoshield.domain.di.ApplicationScope
import com.haoshield.domain.model.WayIn
import com.haoshield.domain.repository.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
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

@Singleton
class AmbientMusicPlayer @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settingsRepository: SettingsRepository,
    private val cache: SessionMusicCache,
    @ApplicationScope private val applicationScope: CoroutineScope,
) {
    private var mediaPlayer: MediaPlayer? = null
    private val lock = Mutex()

    private val _playing = MutableStateFlow(false)
    val playing: StateFlow<Boolean> = _playing.asStateFlow()

    /**
     * The session that has already had its automatic start. The protected screen is rebuilt each
     * time a blocked app sends you back to it, and without this it would start the sound again
     * after you'd paused it.
     */
    private var startedForSession: Long? = null

    fun isPlaying(): Boolean = mediaPlayer?.isPlaying == true

    fun play() {
        applicationScope.launch(serial) { playNow() }
    }

    /**
     * Starts the sound once at the beginning of a session. After that only your own play or pause
     * changes it, however often the protected screen comes back. Returns whether it started.
     */
    fun playAtSessionStart(sessionId: Long): Boolean {
        if (startedForSession == sessionId) return false
        startedForSession = sessionId
        play()
        return true
    }

    /** Something else owns this session's sound, like a practice: don't start it automatically. */
    fun skipSessionStart(sessionId: Long) {
        startedForSession = sessionId
    }

    fun pause() {
        applicationScope.launch(serial) {
            mediaPlayer?.takeIf { it.isPlaying }?.pause()
            _playing.value = isPlaying()
        }
    }

    fun stop() {
        mediaPlayer?.run {
            runCatching {
                stop()
                release()
            }
        }
        mediaPlayer = null
        _playing.value = false
    }

    private val serial = Dispatchers.Default.limitedParallelism(1)

    private suspend fun playNow() = lock.withLock {
        val player = mediaPlayer
        if (player != null) {
            if (!player.isPlaying) {
                runCatching { player.start() }
            }
            _playing.value = isPlaying()
            return
        }
        startTrack()
        _playing.value = isPlaying()
    }

    private suspend fun startTrack() {
        stop()
        val way = WayIn.resolve(
            settingsRepository.observeWayIn().first(),
            settingsRepository.observeHasSeenIntro().first(),
        )
        if (SessionMusic.usesPudu(way)) {
            applicationScope.launch(Dispatchers.IO) { cache.keepPudu() }
            if (cache.isPuduKept() && startFromFile(cache.puduFile().absolutePath)) return
            if (startFromUrl(SessionMusic.PUDU_URL)) return
        }
        startBundled()
    }

    private fun startFromFile(path: String): Boolean = startPrepared {
        setDataSource(path)
        prepare()
    }

    private suspend fun startFromUrl(url: String): Boolean = withContext(Dispatchers.IO) {
        startPrepared {
            setDataSource(url)
            prepare()
        }
    }

    private fun startBundled(): Boolean {
        val player = MediaPlayer.create(context, AMBIENT_TRACK) ?: return false
        return attach(player)
    }

    private fun startPrepared(configure: MediaPlayer.() -> Unit): Boolean {
        val player = MediaPlayer()
        return try {
            player.configure()
            attach(player)
        } catch (_: Exception) {
            runCatching { player.release() }
            false
        }
    }

    private fun attach(player: MediaPlayer): Boolean {
        player.setVolume(VOLUME, VOLUME)
        player.isLooping = true
        player.setOnErrorListener { mp, _, _ ->
            mp.release()
            if (mediaPlayer === mp) {
                mediaPlayer = null
                _playing.value = false
            }
            true
        }
        player.start()
        mediaPlayer = player
        return player.isPlaying
    }

    private companion object {
        /** Quiet enough to sit under a room, not fill it. */
        const val VOLUME = 0.22f

        val AMBIENT_TRACK = R.raw.deep_rest
    }
}
