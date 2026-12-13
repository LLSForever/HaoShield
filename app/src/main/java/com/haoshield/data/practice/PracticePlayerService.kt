@file:OptIn(UnstableApi::class)

package com.haoshield.data.practice

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.haoshield.MainActivity
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Keeps a practice playing with the screen off, and gives it the usual media controls in the shade
 * and on the lock screen. The sound never leaves the app: this service plays it, and a tap on the
 * controls opens the practice screen here.
 */
@AndroidEntryPoint
class PracticePlayerService : MediaSessionService() {

    @Inject lateinit var practicePlayer: PracticePlayer

    private var session: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val openPractice = PendingIntent.getActivity(
            this,
            REQUEST_OPEN,
            Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                putExtra(MainActivity.EXTRA_OPEN_PRACTICE, true)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val built = MediaSession.Builder(this, practicePlayer.player)
            .setId(SESSION_ID)
            .setSessionActivity(openPractice)
            .build()
        session = built
        addSession(built)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onDestroy() {
        session?.let {
            removeSession(it)
            it.release()
        }
        session = null
        super.onDestroy()
    }

    companion object {
        private const val SESSION_ID = "practice"
        private const val REQUEST_OPEN = 20

        fun start(context: Context) {
            context.startService(Intent(context, PracticePlayerService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, PracticePlayerService::class.java))
        }
    }
}
