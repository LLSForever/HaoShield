package com.haoshield.ui.reader

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.haoshield.data.audio.AmbientMusicPlayer
import com.haoshield.domain.service.SessionManager
import com.haoshield.ui.protectedscreen.SessionMusicToggle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/**
 * The protected time's sound, reachable from the reader. Reading during protected time keeps the
 * session running, so its ambient sound carries on unless you pause it here, and the same control
 * the session screen has stays within reach while you read.
 */
class SessionSound @Inject constructor(
    sessionManager: SessionManager,
    private val player: AmbientMusicPlayer,
) {
    /** True while a protected session is running. */
    val sessionActive: Flow<Boolean> =
        sessionManager.observeSessionState().map { it != null }.distinctUntilChanged()

    fun isPlaying(): Boolean = player.isPlaying()

    /** Plays or pauses, and says which it is becoming. */
    fun toggle(): Boolean {
        val play = !player.isPlaying()
        if (play) player.play() else player.pause()
        return play
    }
}

/** The same quiet note and pause marks the session screen uses. */
@Composable
fun SessionSoundToggle(
    isPlaying: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SessionMusicToggle(isPlaying = isPlaying, onToggle = onToggle, modifier = modifier)
}
