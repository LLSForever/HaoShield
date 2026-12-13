package com.haoshield.data.service.accessibility

import android.accessibilityservice.AccessibilityButtonController
import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import com.haoshield.MainActivity
import com.haoshield.data.local.SettingsPreferencesDataStore
import com.haoshield.data.service.AccessibilityAppBlockingService
import com.haoshield.domain.service.SessionManager
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

@AndroidEntryPoint
class AppBlockingAccessibilityService : AccessibilityService() {

    @Inject lateinit var blockingPolicy: BlockingPolicy

    @Inject lateinit var overlayManager: BlockingOverlayManager

    @Inject lateinit var sessionManager: SessionManager

    @Inject lateinit var settings: SettingsPreferencesDataStore

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onServiceConnected() {
        super.onServiceConnected()
        AccessibilityAppBlockingService.setRunning(true)

        // When a session ends (by any path — scan, emergency, another device event) while the
        // boundary is up over a still-foreground blocked app, nothing else would take it down.
        sessionManager.observeSessionState()
            .onEach { state -> if (state == null) hideBoundary() }
            .launchIn(serviceScope)

        registerAccessibilityButton()
    }

    // Android's floating accessibility button, when the person has given it to Hǎo Shield. Held so
    // it can be unregistered; the controller keeps a strong reference otherwise.
    private var accessibilityButtonCallback: AccessibilityButtonController.AccessibilityButtonCallback? = null

    // The package the boundary is currently covering, so we don't churn show/hide on every event.
    @Volatile private var coveredPackage: String? = null

    // Scheduled re-evaluation when a temporary unblock expires while its app is still foreground.
    private var recheckJob: Job? = null

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val type = event.eventType
        if (type != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            type != AccessibilityEvent.TYPE_WINDOWS_CHANGED
        ) {
            return
        }

        val packageName = resolveForegroundPackage(event) ?: return

        // Only a definitive foreground change may DISMISS the boundary. TYPE_WINDOWS_CHANGED fires
        // constantly during launch animations (briefly resolving to the launcher, etc.); letting it
        // hide caused the boundary to flicker off and on. It may only re-assert (show), which is what
        // makes returning to a blocked app via recents re-cover it.
        val canHide = type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED

        serviceScope.launch {
            onForegroundEvent(packageName, canHide)
        }
    }

    /**
     * The real foreground app. [AccessibilityEvent.getPackageName] is reliable for
     * TYPE_WINDOW_STATE_CHANGED but is often null for TYPE_WINDOWS_CHANGED (which is what fires when
     * you return to an already-running app via the recents switcher), so we fall back to the active
     * window's package there.
     */
    private fun resolveForegroundPackage(event: AccessibilityEvent): String? {
        val fromEvent = event.packageName?.toString()
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            !fromEvent.isNullOrBlank()
        ) {
            return fromEvent
        }
        return runCatching { rootInActiveWindow?.packageName?.toString() }.getOrNull()
            ?: fromEvent
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        accessibilityButtonCallback?.let {
            accessibilityButtonController.unregisterAccessibilityButtonCallback(it)
        }
        accessibilityButtonCallback = null
        recheckJob?.cancel()
        hideBoundary()
        AccessibilityAppBlockingService.setRunning(false)
        serviceScope.cancel()
        super.onDestroy()
    }

    /**
     * Entry point for a real foreground change: cancels any pending allowance re-check first, then
     * evaluates. The scheduled re-check calls [evaluate] directly (never this) so it can't cancel
     * the very coroutine it is running on.
     */
    private suspend fun onForegroundEvent(packageName: String, canHide: Boolean) {
        recheckJob?.cancel()
        evaluate(packageName, canHide, isRelock = false)
    }

    private suspend fun evaluate(packageName: String, canHide: Boolean, isRelock: Boolean) {
        when {
            // Our own windows (protected overlay, unblock screen) manage the boundary explicitly.
            packageName == applicationContext.packageName -> return
            // The soft keyboard is a separate package attached to whatever is underneath. A blocked
            // app that auto-focuses its input (a chat app, say) raises it, and the IME's own window
            // events would otherwise read as a foreground change and tear the boundary down — which
            // then re-asserts on the next app event, flickering the block screen. It is never the
            // foreground app; leave the boundary exactly as it is.
            packageName == currentInputMethodPackage() -> return
            // Recents / notification shade / transient system windows: keep the boundary up so a
            // blocked app isn't exposed underneath. Tearing it down here is how the app-switch
            // escape happened — the overlay vanished and never re-appeared on return.
            packageName in TRANSIENT_SYSTEM_PACKAGES -> return
            blockingPolicy.shouldBlock(packageName) -> showBoundary(packageName, isRelock)
            // While the boundary is up, the resting app has already been dismissed Home (see
            // [showBoundary]), so the launcher coming forward is our own doing — and on gesture-nav
            // devices the launcher also hosts the recents switcher. Tearing the boundary down here
            // is exactly the app-switch escape. It comes down only by the user's choice, session
            // end, or a genuinely allowed app taking the screen.
            overlayManager.isShowing && isHomeApp(packageName) -> return
            else -> {
                // A temporarily-unblocked app: schedule the boundary's return at expiry, so it
                // re-covers even if the user never leaves the app. Otherwise only dismiss on a
                // definitive foreground change, never on transient window churn.
                scheduleAllowanceRecheck(packageName)
                if (canHide) hideBoundary()
            }
        }
    }

    /**
     * The package of the active soft keyboard, e.g. "com.google.android.inputmethod.latin", read
     * from the current default IME. Read live rather than cached so switching keyboard mid-session
     * is honoured; the value is a cheap settings lookup and window events are already throttled.
     */
    private fun currentInputMethodPackage(): String? = runCatching {
        Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
            ?.substringBefore('/')
            ?.takeIf { it.isNotBlank() }
    }.getOrNull()

    private fun scheduleAllowanceRecheck(packageName: String) {
        recheckJob = serviceScope.launch {
            val remaining = blockingPolicy.temporaryAllowanceRemainingMillis(packageName) ?: return@launch
            delay(remaining + RECHECK_SLACK_MILLIS)
            val current = runCatching { rootInActiveWindow?.packageName?.toString() }.getOrNull()
                ?: packageName
            // Re-assert only (canHide = false), and via evaluate() so we don't cancel ourselves.
            // This is a re-lock — the allowance expired — so the boundary reads as a renewal.
            evaluate(current, canHide = false, isRelock = true)
        }
    }

    private fun showBoundary(packageName: String, isRelock: Boolean) {
        if (!overlayManager.canDrawOverlay()) {
            // Without overlay permission we can't show the calm screen; at least step the user away.
            performGlobalAction(GLOBAL_ACTION_HOME)
            return
        }

        coveredPackage = packageName
        // The callbacks read coveredPackage live rather than capturing [packageName], so that if the
        // same overlay is reused across a blocked→blocked switch, Unblock still targets the app the
        // user is actually looking at — not the one the overlay was first created for.
        overlayManager.show(
            onUnblock = {
                val target = coveredPackage
                hideBoundary()
                target?.let { launchUnblock(it) }
            },
            onStepAway = {
                hideBoundary()
                performGlobalAction(GLOBAL_ACTION_HOME)
            },
            onOpenSession = {
                hideBoundary()
                launchSession()
            },
            isRelock = isRelock,
        )

        // Dismiss the resting app rather than leaving it live underneath. The overlay is not part
        // of the app's task, so a merely-covered app keeps its real surface — which the recents
        // switcher shows, fully readable. Sent Home, there is nothing behind the boundary to
        // expose, and the boundary itself stays up (see the launcher guard in [evaluate]).
        performGlobalAction(GLOBAL_ACTION_HOME)
    }

    /**
     * Any installed launcher, resolved live so OEM launchers and a changed default are honoured.
     * Only consulted while the boundary is showing, so the query cost is off the hot path.
     */
    private fun isHomeApp(packageName: String): Boolean {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        return packageManager.queryIntentActivities(home, PackageManager.MATCH_DEFAULT_ONLY)
            .any { it.activityInfo.packageName == packageName }
    }

    private fun hideBoundary() {
        coveredPackage = null
        overlayManager.hide()
    }

    private fun launchUnblock(packageName: String) {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra(MainActivity.EXTRA_UNBLOCK_PACKAGE, packageName)
        }
        startActivity(intent)
    }

    private fun registerAccessibilityButton() {
        val callback = object : AccessibilityButtonController.AccessibilityButtonCallback() {
            override fun onClicked(controller: AccessibilityButtonController) {
                serviceScope.launch { onAccessibilityButtonClicked() }
            }
        }
        accessibilityButtonController.registerAccessibilityButtonCallback(callback)
        accessibilityButtonCallback = callback
    }

    /**
     * The button only ever opens a door inward. During a session it returns to that session, never
     * ends it — in Shield Mode only the Shield (or the written emergency exit) does that. Outside a
     * session it does what the person chose in Settings.
     */
    private suspend fun onAccessibilityButtonClicked() {
        // As in [BlockingPolicy]: a session persisted across a restart must be restored before we
        // read it, or the button would offer to start a second one over it.
        sessionManager.awaitRestored()
        if (sessionManager.getActiveSession() != null) {
            hideBoundary()
            launchSession()
            return
        }
        when (settings.getAccessibilityButtonAction()) {
            AccessibilityButtonAction.OPEN_APP -> launchApp()
            AccessibilityButtonAction.START_PROTECTED_TIME -> launchStartProtectedTime()
        }
    }

    private fun launchApp() {
        startActivity(
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    /** Opens Home and begins protected time there, by the same path as tapping its glyph. */
    private fun launchStartProtectedTime() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra(MainActivity.EXTRA_START_PROTECTED_TIME, true)
        }
        startActivity(intent)
    }

    /** Open the running session directly, rather than leaving the person on Home to find it. */
    private fun launchSession() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra(MainActivity.EXTRA_OPEN_SESSION, true)
        }
        startActivity(intent)
    }

    companion object {
        // Windows that appear during transitions (recents, notification shade, status bar). Landing
        // on one must NOT dismiss the boundary, or the blocked app underneath becomes reachable.
        private val TRANSIENT_SYSTEM_PACKAGES = setOf(
            "com.android.systemui",
            "android",
        )

        // A little past the exact expiry, so the allowance has definitely lapsed when we re-check.
        private const val RECHECK_SLACK_MILLIS = 500L

        fun isServiceEnabled(context: Context): Boolean {
            val enabledServices = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            ) ?: return false

            val component = ComponentName(context, AppBlockingAccessibilityService::class.java)
            return enabledServices.split(':').any { it.equals(component.flattenToString(), ignoreCase = true) }
        }
    }
}
