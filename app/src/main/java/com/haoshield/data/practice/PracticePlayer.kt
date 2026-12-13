@file:OptIn(UnstableApi::class)

package com.haoshield.data.practice

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.haoshield.domain.practice.PracticeAudio
import com.haoshield.domain.practice.PracticeRoutine
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The one player a practice plays through, inside the app. Built once on the main thread and kept
 * for the life of the process; [PracticePlayerService] wraps it in a media session so it carries
 * on with the screen off and shows its controls on the lock screen.
 *
 * A routine becomes a playlist, one item per step, so the lock screen names the step under way
 * and next and previous move between steps.
 */
@Singleton
class PracticePlayer @Inject constructor(
    @ApplicationContext private val context: Context,
    private val audioCache: PracticeAudioCache,
) {
    val player: ExoPlayer by lazy {
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(audioCache.dataSources))
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                /* handleAudioFocus = */ true,
            )
            // Headphones unplugged mid-exercise: pause rather than play the music to the room.
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
    }

    fun load(routine: PracticeRoutine) {
        player.setMediaItems(routine.steps.map { step -> itemFor(routine, step) })
        player.prepare()
    }

    private fun itemFor(routine: PracticeRoutine, step: com.haoshield.domain.practice.PracticeStep): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(step.label)
            .setArtist(routine.name)
            .setIsPlayable(true)
            .build()
        val builder = MediaItem.Builder()
            .setMediaId(step.id)
            .setMediaMetadata(metadata)
        when (val audio = step.audio) {
            is PracticeAudio.Link -> builder.setUri(audio.url)
            is PracticeAudio.DeviceFile -> builder.setUri(Uri.parse(audio.uri))
            PracticeAudio.Silence -> builder
                .setUri(SilenceSource.uriFor(step.minutes * 60_000L))
                .setMimeType(MimeTypes.AUDIO_WAV)
        }
        return builder.build()
    }
}
