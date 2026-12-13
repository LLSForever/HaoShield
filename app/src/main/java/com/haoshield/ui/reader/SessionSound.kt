package com.haoshield.ui.reader

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.haoshield.data.audio.AmbientMusicPlayer
import com.haoshield.domain.service.SessionManager
import com.haoshield.ui.theme.HaoTheme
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

    /** Plays or pauses, and says which it is now. */
    fun toggle(): Boolean {
        if (player.isPlaying()) player.pause() else player.play()
        return player.isPlaying()
    }
}

/** The same quiet note and pause marks the session screen uses. */
@Composable
fun SessionSoundToggle(
    isPlaying: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TextButton(
        onClick = onToggle,
        modifier = modifier.semantics {
            contentDescription = if (isPlaying) "Pause the session's sound" else "Play the session's sound"
        },
    ) {
        Text(
            text = if (isPlaying) "❚❚" else "♪",
            style = if (isPlaying) HaoTheme.type.caption else HaoTheme.type.voice,
            color = if (isPlaying) HaoTheme.colors.ink else HaoTheme.colors.inkFaint,
        )
    }
}
