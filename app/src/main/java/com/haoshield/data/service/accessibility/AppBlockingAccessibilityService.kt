package com.haoshield.data.service.accessibility

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.PowerManager
import android.provider.Settings
import android.telecom.TelecomManager
import android.view.accessibility.AccessibilityEvent
import com.haoshield.MainActivity
import com.haoshield.R
import com.haoshield.data.blocking.SoftBlockGate
import com.haoshield.data.local.SettingsPreferencesDataStore
import com.haoshield.data.lock.ScreenPinning
import com.haoshield.data.lock.SnapBackPolicy
import com.haoshield.data.lock.SnapBackState
import com.haoshield.data.lock.StayOnProtectionLocks
import com.haoshield.data.lock.StayOnProtectionRuntime
import com.haoshield.data.service.AccessibilityAppBlockingService
import com.haoshield.data.websites.BrowserAddressReader
import com.haoshield.data.websites.WebsiteGate
import com.haoshield.domain.service.SessionManager
import com.haoshield.domain.websites.RestReason
import com.haoshield.domain.websites.WebsiteVerdict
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
import kotlinx.coroutines.runBlocking

@AndroidEntryPoint
class AppBlockingAccessibilityService : AccessibilityService() {

    @Inject lateinit var blockingPolicy: BlockingPolicy

    @Inject lateinit var overlayManager: BlockingOverlayManager

    @Inject lateinit var sessionManager: SessionManager

    @Inject lateinit var websiteGate: WebsiteGate

    @Inject lateinit var stayOnProtectionSettings: SettingsPreferencesDataStore

    @Inject lateinit var stayOnProtectionRuntime: StayOnProtectionRuntime

    @Inject lateinit var softBlockGate: SoftBlockGate

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    @Volatile private var stayOnProtectionLocks: StayOnProtectionLocks = StayOnProtectionLocks.DEFAULT

    @Volatile private var lastSnapBackAtMillis: Long = Long.MIN_VALUE / 2

    override fun onServiceConnected() {
        super.onServiceConnected()
        AccessibilityAppBlockingService.setRunning(true)

        stayOnProtectionSettings.observeStayOnProtectionLocks()
            .onEach { stayOnProtectionLocks = it }
            .launchIn(serviceScope)

        // When a session ends (by any path — scan, emergency, another device event) while the
        // boundary is up over a still-foreground blocked app, nothing else would take it down.
        sessionManager.observeSessionState()
            .onEach { state ->
                if (state == null) {
                    hideBoundary()
                    stayOnProtectionRuntime.pinPromptOutstanding = false
                    reevaluateForeground()
                }
            }
            .launchIn(serviceScope)

        // Turning the soft block off, with no session running, takes down a boundary it put up.
        // Await restore first so a live session is never mistaken for none.
        softBlockGate.observeEnabled()
            .onEach { enabled ->
                if (enabled) return@onEach
                serviceScope.launch {
                    sessionManager.awaitRestored()
                    if (sessionManager.getActiveSession() == null) hideBoundary()
                }
            }
            .launchIn(serviceScope)
    }

    // The package the boundary is currently covering, so we don't churn show/hide on every event.
    @Volatile private var coveredPackage: String? = null

    // Scheduled re-evaluation when a temporary unblock expires while its app is still foreground.
    private var recheckJob: Job? = null

    // Websites. A browser's page changes without its window changing, so its address bar is read
    // again on content changes, a moment after they settle.
    private var browserContentJob: Job? = null

    // Re-reads the browser when a site's pass ends or its allowance runs down while it is showing.
    private var siteRecheckJob: Job? = null

    // The browser whose listed site is open on today's allowance, and since when; null when none.
    private var countingBrowser: String? = null
    private var countingSince: Long = 0L

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val type = event.eventType
        if (type == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) {
            onContentChanged(event.packageName?.toString())
            return
        }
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
            // Snap-back follows a definitive window change. TYPE_WINDOWS_CHANGED flickers through
            // the launcher during animations, and pulling the app forward on that would fight itself.
            val snappedBack = canHide && maybeSnapBack(packageName, event.className?.toString())
            if (!snappedBack) onForegroundEvent(packageName, canHide)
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
        recheckJob?.cancel()
        browserContentJob?.cancel()
        siteRecheckJob?.cancel()
        stopCountingBlocking()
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

    /**
     * If the person asked to stay on the protection screen, a leave during a live session brings
     * Hǎo Shield straight back. The session is read after restore, so a process restart cannot
     * snap — or fail to snap — on a stale null.
     */
    private suspend fun maybeSnapBack(packageName: String, className: String?): Boolean {
        sessionManager.awaitRestored()
        val sessionActive = sessionManager.getActiveSession() != null
        if (!sessionActive) {
            stayOnProtectionRuntime.pinPromptOutstanding = false
            return false
        }
        if (packageName == applicationContext.packageName) {
            // Back in the app: the pinning confirmation was either accepted or dismissed.
            if (stayOnProtectionRuntime.pinPromptOutstanding && ScreenPinning.isLockTaskNone(this)) {
                stayOnProtectionRuntime.pinPromptOutstanding = false
            }
            return false
        }
        val shouldSnap = SnapBackPolicy.shouldSnapBack(
            SnapBackState(
                sessionActive = true,
                snapBackEnabled = stayOnProtectionLocks.snapBackIfLeave,
                foregroundPackage = packageName,
                foregroundClassName = className,
                ownPackage = applicationContext.packageName,
                screenInteractive = isInteractive(),
                keyguardLocked = isKeyguardLocked(),
                pinPromptOutstanding = stayOnProtectionRuntime.pinPromptOutstanding,
                defaultDialerPackage = defaultDialerPackage(),
                inputMethodPackage = currentInputMethodPackage(),
                nowMillis = System.currentTimeMillis(),
                lastSnapBackAtMillis = lastSnapBackAtMillis,
            ),
        )
        if (!shouldSnap) return false
        lastSnapBackAtMillis = System.currentTimeMillis()
        hideBoundary()
        launchSessionForSnapBack()
        return true
    }

    private fun isKeyguardLocked(): Boolean =
        (getSystemService(KEYGUARD_SERVICE) as? KeyguardManager)?.isKeyguardLocked ?: false

    private fun defaultDialerPackage(): String? = runCatching {
        (getSystemService(TELECOM_SERVICE) as? TelecomManager)?.defaultDialerPackage
    }.getOrNull()

    private suspend fun evaluate(packageName: String, canHide: Boolean, isRelock: Boolean) {
        // Leaving a browser for any real app stops the allowance's clock. The keyboard and the
        // notification shade are not a change of app, so a site's time runs on under them.
        if (packageName != currentInputMethodPackage() &&
            packageName !in TRANSIENT_SYSTEM_PACKAGES &&
            !BrowserAddressReader.isBrowser(packageName)
        ) {
            siteRecheckJob?.cancel()
            settleCounting(newBrowser = null)
        }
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
            blockingPolicy.shouldBlock(
                packageName = packageName,
                defaultDialerPackage = defaultDialerPackage(),
                inputMethodPackage = currentInputMethodPackage(),
                keyguardLocked = isKeyguardLocked(),
                screenInteractive = isInteractive(),
            ) -> showAppBoundary(packageName, isRelock)
            // While the boundary is up, the resting app has already been dismissed Home (see
            // [showBoundary]), so the launcher coming forward is our own doing — and on gesture-nav
            // devices the launcher also hosts the recents switcher. Tearing the boundary down here
            // is exactly the app-switch escape. It comes down only by the user's choice, session
            // end, or a genuinely allowed app taking the screen.
            overlayManager.isShowing && isHomeApp(packageName) -> return
            // A browser that isn't itself blocked: the site it shows decides.
            BrowserAddressReader.isBrowser(packageName) ->
                evaluateBrowser(packageName, canHide, isRelock)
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

    private suspend fun showAppBoundary(packageName: String, isRelock: Boolean) {
        val sessionActive = sessionManager.getActiveSession() != null
        val soft = !sessionActive && blockingPolicy.isSoftBlockCovering(packageName)
        showBoundary(
            packageName = packageName,
            isRelock = isRelock,
            messageRes = if (soft && !isRelock) R.string.overlay_soft_message else null,
            showOpenSession = sessionActive,
            pauseBeforeUnblock = soft,
        )
    }

    private fun showBoundary(
        packageName: String,
        isRelock: Boolean,
        messageRes: Int? = null,
        showOpenSession: Boolean = true,
        pauseBeforeUnblock: Boolean = false,
    ) {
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
            messageRes = messageRes,
            showOpenSession = showOpenSession,
            pauseBeforeUnblock = pauseBeforeUnblock,
        )

        // Dismiss the resting app rather than leaving it live underneath. The overlay is not part
        // of the app's task, so a merely-covered app keeps its real surface — which the recents
        // switcher shows, fully readable. Sent Home, there is nothing behind the boundary to
        // expose, and the boundary itself stays up (see the launcher guard in [evaluate]).
        performGlobalAction(GLOBAL_ACTION_HOME)
    }

    /** A browser's page changed. Read its address bar once the changes settle. */
    private fun onContentChanged(packageName: String?) {
        if (packageName == null || !BrowserAddressReader.isBrowser(packageName)) return
        browserContentJob?.cancel()
        browserContentJob = serviceScope.launch {
            delay(CONTENT_SETTLE_MILLIS)
            // Only the browser on screen counts, not one updating behind another window.
            val active = runCatching { rootInActiveWindow?.packageName?.toString() }.getOrNull()
            if (active != packageName) return@launch
            evaluateBrowser(packageName, canHide = false, isRelock = false)
        }
    }

    /**
     * The site in [browser]'s address bar against the website setting. A browser whose bar can't be
     * read just now (hidden while scrolling, being typed in) changes nothing on screen.
     */
    private suspend fun evaluateBrowser(browser: String, canHide: Boolean, isRelock: Boolean) {
        val host = BrowserAddressReader.read(rootInActiveWindow, browser)
        if (host == null) {
            // Not a site boundary's business; an app's boundary follows the usual rule.
            if (canHide && WebsiteGate.siteIn(coveredPackage.orEmpty()) == null) hideBoundary()
            return
        }
        val (site, verdict) = websiteGate.decide(host)
        siteRecheckJob?.cancel()
        when (verdict) {
            is WebsiteVerdict.Rest -> {
                settleCounting(newBrowser = null)
                if (site != null) showSiteBoundary(site, browser, verdict.reason, isRelock)
            }
            is WebsiteVerdict.Counting -> {
                settleCounting(newBrowser = browser)
                scheduleSiteRecheck(browser, verdict.remainingMillis.coerceAtMost(COUNT_TICK_MILLIS))
                if (canHide) hideBoundary()
            }
            WebsiteVerdict.Open -> {
                settleCounting(newBrowser = null)
                // A site through on a written pass: the boundary returns when the pass ends.
                site?.let { websiteGate.passRemainingMillis(it) }?.let { remaining ->
                    scheduleSiteRecheck(browser, remaining + RECHECK_SLACK_MILLIS, isRelock = true)
                }
                if (canHide) hideBoundary()
            }
        }
    }

    private fun showSiteBoundary(site: String, browser: String, reason: RestReason, isRelock: Boolean) {
        websiteGate.lastBrowser = browser
        val message = when {
            isRelock -> R.string.overlay_site_relock_message
            reason == RestReason.PROTECTED_TIME -> R.string.overlay_site_protected_message
            reason == RestReason.SET_HOURS -> R.string.overlay_site_hours_message
            reason == RestReason.SOFT_BLOCK -> R.string.overlay_site_soft_message
            else -> R.string.overlay_site_allowance_message
        }
        showBoundary(
            packageName = WebsiteGate.keyFor(site),
            isRelock = isRelock,
            messageRes = message,
            showOpenSession = reason == RestReason.PROTECTED_TIME,
            pauseBeforeUnblock = reason == RestReason.SOFT_BLOCK,
        )
    }

    private fun reevaluateForeground() {
        val packageName = runCatching { rootInActiveWindow?.packageName?.toString() }.getOrNull()
            ?: return
        serviceScope.launch { evaluate(packageName, canHide = true, isRelock = false) }
    }

    private fun scheduleSiteRecheck(browser: String, afterMillis: Long, isRelock: Boolean = false) {
        siteRecheckJob = serviceScope.launch {
            delay(afterMillis.coerceAtLeast(0L))
            val active = runCatching { rootInActiveWindow?.packageName?.toString() }.getOrNull()
            if (active != browser || !isInteractive()) {
                // The screen went off or the browser went behind something: stop the clock here,
                // and the next event starts it again.
                settleCounting(newBrowser = null)
                return@launch
            }
            evaluateBrowser(browser, canHide = false, isRelock = isRelock)
        }
    }

    /**
     * Adds the time since counting began to today's allowance, then counts on for [newBrowser], or
     * stops when it is null.
     */
    private suspend fun settleCounting(newBrowser: String?) {
        val now = System.currentTimeMillis()
        // Still on the same browser: let the time gather rather than write on every scroll.
        if (newBrowser != null && newBrowser == countingBrowser && now - countingSince < COUNT_TICK_MILLIS) {
            return
        }
        if (countingBrowser != null) {
            websiteGate.recordUse(now - countingSince)
        }
        countingBrowser = newBrowser
        countingSince = now
    }

    /** As [settleCounting] to nothing, for when the service is going and can't wait to write. */
    private fun stopCountingBlocking() {
        val elapsed = System.currentTimeMillis() - countingSince
        if (countingBrowser != null && elapsed > 0) {
            runBlocking { websiteGate.recordUse(elapsed) }
        }
        countingBrowser = null
    }

    private fun isInteractive(): Boolean =
        (getSystemService(POWER_SERVICE) as? PowerManager)?.isInteractive ?: true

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

    /** Open the running session directly, rather than leaving the person on Home to find it. */
    private fun launchSession() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra(MainActivity.EXTRA_OPEN_SESSION, true)
        }
        startActivity(intent)
    }

    /**
     * Bring the existing task forward without restarting the session. SINGLE_TOP and
     * REORDER_TO_FRONT resume MainActivity; OPEN_SESSION lands on the protection screen.
     */
    private fun launchSessionForSnapBack() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT,
            )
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

        // Address bars update in bursts as a page loads; read once they settle.
        private const val CONTENT_SETTLE_MILLIS = 300L

        // While a site is open on the allowance, its time is written down this often.
        private const val COUNT_TICK_MILLIS = 30_000L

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
