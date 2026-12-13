package com.haoshield.data.service.accessibility

import android.accessibilityservice.AccessibilityButtonController
import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import com.haoshield.MainActivity
import com.haoshield.data.local.SettingsPreferencesDataStore
import com.haoshield.domain.service.SessionManager
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Android's floating accessibility button, as an optional second accessibility service.
 *
 * It is kept apart from [AppBlockingAccessibilityService] on purpose. From Android 11, a service
 * that asks for the accessibility button is switched on and off together with that button: asking
 * for it from the blocking service made the floating button a condition of blocking, and so of
 * protected time. Here the button lives and dies on its own, and blocking never depends on it.
 *
 * It watches nothing on screen; it only answers taps on the button.
 */
@AndroidEntryPoint
class AccessibilityButtonService : AccessibilityService() {

    @Inject lateinit var sessionManager: SessionManager

    @Inject lateinit var settings: SettingsPreferencesDataStore

    @Inject lateinit var overlayManager: BlockingOverlayManager

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    // Held so it can be unregistered; the controller keeps a strong reference otherwise.
    private var callback: AccessibilityButtonController.AccessibilityButtonCallback? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        val buttonCallback = object : AccessibilityButtonController.AccessibilityButtonCallback() {
            override fun onClicked(controller: AccessibilityButtonController) {
                serviceScope.launch { onButtonClicked() }
            }
        }
        accessibilityButtonController.registerAccessibilityButtonCallback(buttonCallback)
        callback = buttonCallback
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        callback?.let { accessibilityButtonController.unregisterAccessibilityButtonCallback(it) }
        callback = null
        serviceScope.cancel()
        super.onDestroy()
    }

    /**
     * The button only ever opens a door inward. During a session it returns to that session, never
     * ends it — in Shield Mode only the Shield (or the written emergency exit) does that. Outside a
     * session it does what the person chose in Settings.
     */
    private suspend fun onButtonClicked() {
        // As in [BlockingPolicy]: a session persisted across a restart must be restored before we
        // read it, or the button would offer to start a second one over it.
        sessionManager.awaitRestored()
        if (sessionManager.getActiveSession() != null) {
            // Step out from behind the boundary, as its own "return to your session" does.
            overlayManager.hide()
            launch(Intent(this, MainActivity::class.java).putExtra(MainActivity.EXTRA_OPEN_SESSION, true))
            return
        }
        when (settings.getAccessibilityButtonAction()) {
            AccessibilityButtonAction.OPEN_APP ->
                launch(Intent(this, MainActivity::class.java))
            // Home begins it by the same path as a tap on its glyph.
            AccessibilityButtonAction.START_PROTECTED_TIME ->
                launch(
                    Intent(this, MainActivity::class.java)
                        .putExtra(MainActivity.EXTRA_START_PROTECTED_TIME, true),
                )
        }
    }

    private fun launch(intent: Intent) {
        startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
