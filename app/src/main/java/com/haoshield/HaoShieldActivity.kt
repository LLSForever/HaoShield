package com.haoshield

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation.NavController
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import com.haoshield.data.devnotes.DevNotesRepository
import com.haoshield.data.local.SettingsPreferencesDataStore
import com.haoshield.data.lock.ScreenPinning
import com.haoshield.data.lock.StayOnProtectionRuntime
import com.haoshield.data.practice.PracticeSessionController
import com.haoshield.data.qr.ShieldQr
import com.haoshield.domain.service.SessionManager
import com.haoshield.domain.model.ScanMode
import com.haoshield.domain.model.ShieldScanResult
import com.haoshield.domain.model.ShieldToken
import com.haoshield.domain.model.ShieldTokenKind
import com.haoshield.domain.model.ThemePreference
import com.haoshield.domain.model.WayIn
import com.haoshield.domain.repository.SettingsRepository
import com.haoshield.domain.service.NfcManager
import com.haoshield.domain.service.ShieldScanHandler
import com.haoshield.ui.devnotes.DevNotesCaptureHost
import com.haoshield.ui.home.ProtectedTimeStartRequests
import com.haoshield.ui.launcher.LocalHomeScreen
import com.haoshield.ui.navigation.HaoShieldNavHost
import com.haoshield.ui.navigation.Route
import com.haoshield.ui.theme.HaoTheme
import javax.inject.Inject

/**
 * The whole app in one window: the navigation, the Shield's scans and the requests that reach it
 * from outside. Two activities share it. [MainActivity] is the app as anyone opens it, and
 * [HomeLauncherActivity] is the same app standing in as the phone's home screen, for those who
 * choose that in Settings. Each is its own task, so pressing Home never disturbs the other.
 */
abstract class HaoShieldActivity : ComponentActivity() {

    /** True only for the home screen, which answers the Home button and never closes on Back. */
    protected open val isHomeScreen: Boolean = false

    @Inject lateinit var nfcManager: NfcManager

    @Inject lateinit var shieldScanHandler: ShieldScanHandler

    @Inject lateinit var settingsRepository: SettingsRepository

    @Inject lateinit var protectedTimeStartRequests: ProtectedTimeStartRequests

    @Inject lateinit var practiceSessionController: PracticeSessionController

    @Inject lateinit var sessionManager: SessionManager

    @Inject lateinit var stayOnProtectionSettings: SettingsPreferencesDataStore

    @Inject lateinit var stayOnProtectionRuntime: StayOnProtectionRuntime

    @Inject lateinit var devNotesRepository: DevNotesRepository

    @Inject lateinit var gongPresence: com.haoshield.data.gong.GongPresence

    private val pinAttemptTracker
        get() = stayOnProtectionRuntime.pinAttemptTracker

    // Set when the blocking overlay asks us to open the unblock screen for a specific app.
    private val pendingUnblockPackage = mutableStateOf<String?>(null)

    // Set when the blocking overlay asks to return to the running session.
    private val pendingOpenSession = mutableStateOf(false)

    // Set when the accessibility button, set to begin protected time, opened us.
    private val pendingStartProtectedTime = mutableStateOf(false)

    // Set when the practice's notification or lock screen controls open the app.
    private val pendingOpenPractice = mutableStateOf(false)

    // Set when a printed Shield was scanned by an outside camera app and opened us via the link.
    private val pendingShieldPayload = mutableStateOf<String?>(null)

    // Set when the Home button is pressed while this is the home screen: back to Home, as any
    // home screen does, from whatever page was left open.
    private val pendingReturnHome = mutableStateOf(false)

    // Set when the Dev notes launcher shortcut opened us. Ignored unless the feature is enabled.
    private val pendingDevNote = mutableStateOf(false)

    // Set when a gong notice or the alarm mark asks to open the Gong page.
    private val pendingOpenGong = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingUnblockPackage.value = intent?.getStringExtra(MainActivity.EXTRA_UNBLOCK_PACKAGE)
        pendingOpenSession.value = intent?.getBooleanExtra(MainActivity.EXTRA_OPEN_SESSION, false) == true
        pendingStartProtectedTime.value =
            intent?.getBooleanExtra(MainActivity.EXTRA_START_PROTECTED_TIME, false) == true
        pendingOpenPractice.value = intent?.getBooleanExtra(MainActivity.EXTRA_OPEN_PRACTICE, false) == true
        pendingShieldPayload.value = shieldPayloadFrom(intent)
        pendingDevNote.value = intent?.getBooleanExtra(MainActivity.EXTRA_DEV_NOTE, false) == true
        pendingOpenGong.value = intent?.getBooleanExtra(MainActivity.EXTRA_OPEN_GONG, false) == true
        // Consume them so a later configuration-change recreate doesn't re-navigate or re-scan.
        intent?.removeExtra(MainActivity.EXTRA_UNBLOCK_PACKAGE)
        intent?.removeExtra(MainActivity.EXTRA_OPEN_SESSION)
        intent?.removeExtra(MainActivity.EXTRA_START_PROTECTED_TIME)
        intent?.removeExtra(MainActivity.EXTRA_OPEN_PRACTICE)
        intent?.removeExtra(MainActivity.EXTRA_DEV_NOTE)
        intent?.removeExtra(MainActivity.EXTRA_OPEN_GONG)
        intent?.data = null
        observeScreenPinning()
        setContent {
            val themePreference by settingsRepository.observeThemePreference()
                .collectAsStateWithLifecycle(initialValue = ThemePreference.SYSTEM)
            val systemDark = isSystemInDarkTheme()
            val dark = when (themePreference) {
                ThemePreference.SYSTEM -> systemDark
                ThemePreference.LIGHT -> false
                ThemePreference.DARK -> true
            }

            // Keep the system bar icons legible against whichever ground is showing.
            LaunchedEffect(dark) {
                val style = if (dark) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }

            CompositionLocalProvider(LocalHomeScreen provides isHomeScreen) {
            HaoTheme(dark = dark) {
                // Resolve the door before choosing a start destination. Until it loads we render
                // nothing but the paper ground — indistinguishable from the launch frame.
                val door by produceState<Door?>(initialValue = null) {
                    value = Door(
                        seen = settingsRepository.observeHasSeenIntro().first(),
                        way = settingsRepository.observeWayIn().first(),
                    )
                }

                door?.let { (seen, way) ->
                val navController = rememberNavController()
                val snackbarHostState = remember { SnackbarHostState() }

                Box(modifier = Modifier.fillMaxSize()) {
                    HaoShieldNavHost(
                        navController = navController,
                        startDestination = startFor(seen, way),
                    )
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding(),
                    )
                    DevNotesCaptureHost()
                }

                DisposableEffect(navController) {
                    val listener = NavController.OnDestinationChangedListener { _, destination, _ ->
                        devNotesRepository.setCurrentScreen(destination.route)
                    }
                    navController.addOnDestinationChangedListener(listener)
                    onDispose { navController.removeOnDestinationChangedListener(listener) }
                }

                // Declared before the scan below, so the collector is subscribed by the time a
                // deep-linked scan emits — the result flow has no replay.
                // A shield tap/scan can happen on any screen, so react to results here rather
                // than in a single screen. Navigation on start/end; a quiet snackbar otherwise.
                LaunchedEffect(Unit) {
                    shieldScanHandler.observeScanResults().collect { result ->
                        when (result) {
                            is ShieldScanResult.SessionStarted -> {
                                navController.navigate(Route.Protected.createRoute()) {
                                    popUpTo(Route.Home.path) { inclusive = false }
                                    launchSingleTop = true
                                }
                            }
                            is ShieldScanResult.SessionEnded -> {
                                // Ending offers a brief reflection, which then returns Home.
                                navController.navigate(Route.Reflection.path) {
                                    popUpTo(Route.Home.path) { inclusive = false }
                                    launchSingleTop = true
                                }
                            }
                            is ShieldScanResult.InvalidShield ->
                                snackbarHostState.showSnackbar("That isn't your registered Hǎo Shield.")
                            ShieldScanResult.NoShieldRegistered ->
                                snackbarHostState.showSnackbar("No Hǎo Shield is registered yet.")
                            ShieldScanResult.SoftwareSessionActive ->
                                snackbarHostState.showSnackbar("A Software session is already running.")
                            is ShieldScanResult.Failed ->
                                snackbarHostState.showSnackbar(result.reason)
                            is ShieldScanResult.RegistrationComplete -> Unit
                        }
                    }
                }

                val unblockPackage = pendingUnblockPackage.value
                LaunchedEffect(unblockPackage) {
                    if (unblockPackage != null) {
                        navController.navigate(Route.Unblock.createRoute(unblockPackage))
                        pendingUnblockPackage.value = null
                    }
                }

                // A printed Shield scanned outside the app. Handled exactly like a tag tap, so the
                // collector above does the navigating.
                val shieldPayload = pendingShieldPayload.value
                LaunchedEffect(shieldPayload) {
                    if (shieldPayload != null) {
                        shieldScanHandler.handleScan(
                            token = ShieldToken(ShieldTokenKind.QR, shieldPayload),
                            mode = ScanMode.SESSION,
                        )
                        pendingShieldPayload.value = null
                    }
                }

                // "Return to your session" on the boundary — go straight to the running session
                // rather than dropping the person on Home to find their way back.
                val openSession = pendingOpenSession.value
                LaunchedEffect(openSession) {
                    if (openSession) {
                        navController.navigate(Route.Protected.createRoute()) {
                            popUpTo(Route.Home.path) { inclusive = false }
                            launchSingleTop = true
                        }
                        pendingOpenSession.value = false
                    }
                }

                // The accessibility button, set to begin protected time. Home starts it by the same
                // path as a tap on its glyph, so Shield Mode still waits for the Shield. Before the
                // introduction has been seen, the button simply opens the app to it.
                val startProtectedTime = pendingStartProtectedTime.value
                LaunchedEffect(startProtectedTime) {
                    if (startProtectedTime) {
                        if (seen) {
                            protectedTimeStartRequests.request()
                            navController.navigate(Route.Home.path) {
                                popUpTo(Route.Home.path) { inclusive = false }
                                launchSingleTop = true
                            }
                        }
                        pendingStartProtectedTime.value = false
                    }
                }

                // The Home button, pressed while this is the home screen and already open.
                val returnHome = pendingReturnHome.value
                LaunchedEffect(returnHome) {
                    if (returnHome) {
                        if (seen && !navController.popBackStack(Route.Home.path, inclusive = false)) {
                            navController.navigate(Route.Home.path) { launchSingleTop = true }
                        }
                        pendingReturnHome.value = false
                    }
                }

                // Tapping the practice's notification returns to the practice under way, so it can
                // be ended. If none is under way, there is nothing to open.
                val openPractice = pendingOpenPractice.value
                LaunchedEffect(openPractice) {
                    if (openPractice) {
                        val underway = practiceSessionController.state.value?.finished == false
                        if (underway) {
                            navController.navigate(Route.PracticeSession.path) {
                                popUpTo(Route.Home.path) { inclusive = false }
                                launchSingleTop = true
                            }
                        }
                        pendingOpenPractice.value = false
                    }
                }

                // A gong notice opens the Gong page, including from a cold start. The page is
                // inside this activity, so a pinned protected session stays pinned.
                val openGong = pendingOpenGong.value
                LaunchedEffect(openGong) {
                    if (openGong) {
                        if (seen) {
                            navController.navigate(Route.Gong.path) {
                                popUpTo(Route.Home.path) { inclusive = false }
                                launchSingleTop = true
                            }
                        }
                        pendingOpenGong.value = false
                    }
                }

                val openDevNote = pendingDevNote.value
                val devNotesReady by devNotesRepository.ready.collectAsStateWithLifecycle()
                val devNotesEnabled by devNotesRepository.enabled.collectAsStateWithLifecycle()
                LaunchedEffect(openDevNote, devNotesReady, devNotesEnabled) {
                    if (openDevNote && devNotesReady) {
                        if (devNotesEnabled) devNotesRepository.openCapture()
                        pendingDevNote.value = false
                    }
                }
                }
            }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingUnblockPackage.value = intent.getStringExtra(MainActivity.EXTRA_UNBLOCK_PACKAGE)
        pendingOpenSession.value = intent.getBooleanExtra(MainActivity.EXTRA_OPEN_SESSION, false)
        pendingStartProtectedTime.value = intent.getBooleanExtra(MainActivity.EXTRA_START_PROTECTED_TIME, false)
        pendingOpenPractice.value = intent.getBooleanExtra(MainActivity.EXTRA_OPEN_PRACTICE, false)
        pendingShieldPayload.value = shieldPayloadFrom(intent)
        pendingDevNote.value = intent.getBooleanExtra(MainActivity.EXTRA_DEV_NOTE, false)
        pendingOpenGong.value = intent.getBooleanExtra(MainActivity.EXTRA_OPEN_GONG, false)
        if (isHomeScreen && intent.hasCategory(Intent.CATEGORY_HOME)) pendingReturnHome.value = true
        intent.removeExtra(MainActivity.EXTRA_UNBLOCK_PACKAGE)
        intent.removeExtra(MainActivity.EXTRA_OPEN_SESSION)
        intent.removeExtra(MainActivity.EXTRA_START_PROTECTED_TIME)
        intent.removeExtra(MainActivity.EXTRA_OPEN_PRACTICE)
        intent.removeExtra(MainActivity.EXTRA_DEV_NOTE)
        intent.removeExtra(MainActivity.EXTRA_OPEN_GONG)
        intent.data = null
    }

    /** A shield link from an outside scanner, ignoring any other URI that reaches us. */
    private fun shieldPayloadFrom(intent: Intent?): String? =
        intent?.data?.toString()?.takeIf { ShieldQr.isShieldPayload(it) }

    /**
     * Pin the task while a session runs and Pin screen is on; unpin the moment either ends.
     * Read, Gong, Practise, and Journal stay inside this activity, so pinning is uninterrupted.
     */
    private fun observeScreenPinning() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                combine(
                    sessionManager.observeSessionState(),
                    stayOnProtectionSettings.observeStayOnProtectionLocks(),
                ) { session, locks -> session to locks.pinScreen }
                    .collect { applyScreenPinning() }
            }
        }
    }

    private suspend fun applyScreenPinning() {
        sessionManager.awaitRestored()
        val session = sessionManager.getActiveSession()
        val pinEnabled = stayOnProtectionSettings.getStayOnProtectionLocks().pinScreen
        val sessionKey = session?.startedAtEpochMillis
        val lockTaskNone = ScreenPinning.isLockTaskNone(this)

        if (session == null) {
            pinAttemptTracker.onSessionEnded()
            stayOnProtectionRuntime.pinPromptOutstanding = false
        } else if (!pinEnabled) {
            pinAttemptTracker.onPinDisabled()
            stayOnProtectionRuntime.pinPromptOutstanding = false
        }

        if (pinAttemptTracker.shouldStop(session != null, pinEnabled, lockTaskNone)) {
            ScreenPinning.stop(this)
            stayOnProtectionRuntime.pinPromptOutstanding = false
            return
        }

        val resumed = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        if (pinAttemptTracker.shouldStart(sessionKey, pinEnabled, lockTaskNone, resumed)) {
            pinAttemptTracker.markAttempted(sessionKey!!)
            stayOnProtectionRuntime.pinPromptOutstanding = true
            val started = ScreenPinning.start(this)
            if (!started) stayOnProtectionRuntime.pinPromptOutstanding = false
            if (!ScreenPinning.isLockTaskNone(this)) {
                stayOnProtectionRuntime.pinPromptOutstanding = false
            }
        } else if (!lockTaskNone) {
            stayOnProtectionRuntime.pinPromptOutstanding = false
        } else if (resumed && pinAttemptTracker.hasAttempted(sessionKey)) {
            // The confirmation has left the screen: either it was dismissed, or pinning never took.
            stayOnProtectionRuntime.pinPromptOutstanding = false
        }
    }

    override fun onResume() {
        super.onResume()
        gongPresence.onActivityResumed()
        if (nfcManager.isNfcAvailable() && nfcManager.isNfcEnabled()) {
            nfcManager.enableForegroundReader(
                activity = this,
                mode = ScanMode.SESSION,
            )
        }
        // Pinning can only be asked of a resumed activity. Coming back from the confirmation, or
        // from a process restart mid-session, is the moment to apply it again if it is still due.
        lifecycleScope.launch { applyScreenPinning() }
    }

    override fun onPause() {
        gongPresence.onActivityPaused()
        nfcManager.disableForegroundReader(this)
        super.onPause()
    }
}

private data class Door(val seen: Boolean, val way: WayIn?)

private fun startFor(seen: Boolean, way: WayIn?): String = when {
    seen -> Route.Home.path
    way == WayIn.PRACTISE -> Route.ReadingLanguage.path
    way == WayIn.LEARN -> Route.WhatFalunDafaIs.createRoute(onboarding = true)
    way == WayIn.QUIET -> Route.GettingStarted.path
    else -> Route.Intro.path
}
