package com.haoshield.data.update

import android.content.BroadcastReceiver
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import androidx.core.content.IntentCompat
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/** What Android's package installer said about an update the app handed it. */
sealed interface InstallResult {
    /** Installed. The app is usually closed and reopened by then, so this is rarely seen. */
    data object Installed : InstallResult

    /** You closed Android's install screen. */
    data object Cancelled : InstallResult

    /** Refused because the new build is signed with another key. */
    data object SignedDifferently : InstallResult

    data class Failed(val reason: String) : InstallResult
}

/** Carries installer results from the receiver to [AppUpdater]. */
object InstallResults {
    private val results = MutableSharedFlow<InstallResult>(extraBufferCapacity = 4)
    val flow: SharedFlow<InstallResult> = results.asSharedFlow()
    fun report(result: InstallResult) {
        results.tryEmit(result)
    }
}

/**
 * Where Android's package installer answers. Not exported: only the installer, through the
 * PendingIntent the app gave it, can reach it. When Android wants your confirmation it hands
 * over its own install screen, which is opened as it is.
 */
class UpdateInstallReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION) return
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirm = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)
                if (confirm == null) {
                    InstallResults.report(InstallResult.Failed("Android didn't open its install screen."))
                    return
                }
                confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                try {
                    context.startActivity(confirm)
                } catch (_: ActivityNotFoundException) {
                    InstallResults.report(InstallResult.Failed("Android didn't open its install screen."))
                } catch (_: SecurityException) {
                    InstallResults.report(InstallResult.Failed("Android didn't open its install screen."))
                }
            }
            PackageInstaller.STATUS_SUCCESS -> InstallResults.report(InstallResult.Installed)
            PackageInstaller.STATUS_FAILURE_ABORTED -> InstallResults.report(InstallResult.Cancelled)
            PackageInstaller.STATUS_FAILURE_CONFLICT,
            PackageInstaller.STATUS_FAILURE_INCOMPATIBLE,
            -> if (message?.contains("signature", ignoreCase = true) == true ||
                message?.contains("UPDATE_INCOMPATIBLE", ignoreCase = true) == true
            ) {
                InstallResults.report(InstallResult.SignedDifferently)
            } else {
                InstallResults.report(InstallResult.Failed(failureText(status, message)))
            }
            else -> InstallResults.report(InstallResult.Failed(failureText(status, message)))
        }
    }

    private fun failureText(status: Int, message: String?): String = when (status) {
        PackageInstaller.STATUS_FAILURE_STORAGE -> "Not enough space on the phone for the update."
        PackageInstaller.STATUS_FAILURE_BLOCKED -> "The phone blocked the install."
        PackageInstaller.STATUS_FAILURE_INVALID -> "The downloaded build isn't a valid app."
        else -> "Android didn't install it" + (message?.let { ": $it" } ?: ".")
    }

    companion object {
        const val ACTION = "com.haoshield.action.UPDATE_INSTALL_RESULT"
    }
}
