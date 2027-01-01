package com.haoshield.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.haoshield.ui.theme.HaoMotion
import com.haoshield.domain.model.ScanMode
import com.haoshield.domain.model.ShieldScanResult
import com.haoshield.ui.blockedapps.AppPickerScreen
import com.haoshield.ui.blockedapps.BlockedAppsScreen
import com.haoshield.ui.gong.GongEditorScreen
import com.haoshield.ui.gong.GongListScreen
import com.haoshield.ui.gong.GongTimerScreen
import com.haoshield.domain.model.WayIn
import com.haoshield.ui.guide.MakeShieldGuideScreen
import com.haoshield.ui.home.HomeScreen
import com.haoshield.ui.intro.IntroScreen
import com.haoshield.ui.onboarding.GettingStartedScreen
import com.haoshield.ui.onboarding.ReadingLanguageScreen
import com.haoshield.ui.onboarding.WayInScreen
import com.haoshield.ui.onboarding.WhatFalunDafaScreen
import com.haoshield.ui.journal.JournalEditorScreen
import com.haoshield.ui.journal.JournalLibraryScreen
import com.haoshield.ui.journal.JournalScreen
import com.haoshield.ui.journal.UnblockAppScreen
import com.haoshield.ui.launcher.AppsScreen
import com.haoshield.ui.permissions.PermissionsScreen
import com.haoshield.ui.practice.PracticeEditorScreen
import com.haoshield.ui.practice.PracticeListScreen
import com.haoshield.ui.practice.PracticeSessionScreen
import com.haoshield.ui.reader.ReaderLibraryScreen
import com.haoshield.ui.reader.ReaderScreen
import com.haoshield.ui.protectedscreen.ProtectedScreen
import com.haoshield.ui.reflection.ReflectionScreen
import com.haoshield.ui.scanner.QrScannerScreen
import com.haoshield.ui.devnotes.DevNotesScreen
import com.haoshield.ui.settings.SettingsScreen
import com.haoshield.ui.websites.WebsitesScreen
import com.haoshield.ui.setup.SetupScreen

@Composable
fun HaoShieldNavHost(
    navController: NavHostController,
    startDestination: String = Route.Home.path,
) {
    NavHost(
        navController = navController,
        startDestination = startDestination,
        // Screen changes are quiet crossfades — turning a page, not pushing a card.
        enterTransition = { fadeIn(animationSpec = tween(HaoMotion.STANDARD)) },
        exitTransition = { fadeOut(animationSpec = tween(HaoMotion.STANDARD)) },
        popEnterTransition = { fadeIn(animationSpec = tween(HaoMotion.STANDARD)) },
        popExitTransition = { fadeOut(animationSpec = tween(HaoMotion.STANDARD)) },
    ) {
        composable(Route.Intro.path) {
            IntroScreen(
                onFinished = {
                    if (navController.previousBackStackEntry != null) {
                        // Replayed from Settings. The choice is a separate row, on purpose.
                        navController.popBackStack()
                    } else {
                        navController.navigate(Route.WayIn.path)
                    }
                },
            )
        }
        composable(Route.WayIn.path) {
            WayInScreen(
                onChosen = { way ->
                    navController.navigate(nextAfterChoice(way))
                },
            )
        }
        composable(Route.ReadingLanguage.path) {
            ReadingLanguageScreen(
                onContinue = { navController.navigate(Route.GettingStarted.path) },
                onBack = { if (!navController.popBackStack()) navController.navigate(Route.WayIn.path) },
            )
        }
        composable(
            route = Route.WhatFalunDafaIs.path,
            arguments = listOf(
                navArgument(Route.WhatFalunDafaIs.ARG_ONBOARDING) {
                    type = NavType.BoolType
                    defaultValue = false
                },
            ),
        ) { entry ->
            val onboarding = entry.arguments
                ?.getBoolean(Route.WhatFalunDafaIs.ARG_ONBOARDING) == true
            WhatFalunDafaScreen(
                onboarding = onboarding,
                onContinue = {
                    if (onboarding) {
                        navController.navigate(Route.GettingStarted.path)
                    } else {
                        navController.popBackStack()
                    }
                },
                onBack = {
                    if (!navController.popBackStack()) navController.navigate(Route.WayIn.path)
                },
            )
        }
        composable(Route.GettingStarted.path) {
            GettingStartedScreen(
                onMakeShield = {
                    // Land on Home first so the guide's back returns there, then open the guide.
                    navController.leaveOnboarding()
                    navController.navigate(Route.Guide.path)
                },
                onBeginLightly = { navController.leaveOnboarding() },
                onBack = { if (!navController.popBackStack()) navController.navigate(Route.WayIn.path) },
            )
        }
        composable(Route.Home.path) {
            HomeScreen(
                onNavigate = navController::navigate,
                onNavigateToProtected = {
                    navController.navigate(Route.Protected.createRoute()) {
                        popUpTo(Route.Home.path) { inclusive = false }
                        launchSingleTop = true
                    }
                },
            )
        }
        composable(Route.Setup.path) {
            SetupScreen(
                onNavigateToProtected = {
                    navController.navigate(Route.Protected.createRoute()) {
                        popUpTo(Route.Home.path) { inclusive = false }
                        launchSingleTop = true
                    }
                },
                onNavigateBack = { navController.popBackStack() },
            )
        }
        composable(Route.Settings.path) {
            SettingsScreen(
                onNavigateBack = { navController.popBackStack() },
                onNavigateToGuide = { navController.navigate(Route.Guide.path) },
                onNavigateToPermissions = { navController.navigate(Route.Permissions.path) },
                onNavigateToIntro = { navController.navigate(Route.Intro.path) },
                onNavigateToWhatItIs = {
                    navController.navigate(Route.WhatFalunDafaIs.createRoute(onboarding = false))
                },
                onNavigateToBlockedApps = { navController.navigate(Route.BlockedApps.path) },
                onNavigateToWebsites = { navController.navigate(Route.Websites.path) },
                // The door reuses the session's own without-your-Shield flow rather than a
                // second copy of it living here.
                onLeaveWithoutShield = {
                    navController.navigate(Route.Protected.createRoute(emergency = true)) {
                        popUpTo(Route.Home.path) { inclusive = false }
                        launchSingleTop = true
                    }
                },
                onNavigateToDevNotes = { navController.navigate(Route.DevNotes.path) },
            )
        }
        composable(Route.DevNotes.path) {
            DevNotesScreen(
                onNavigateBack = { navController.popBackStack() },
            )
        }
        composable(Route.Permissions.path) {
            PermissionsScreen(
                onNavigateBack = { navController.popBackStack() },
            )
        }
        composable(
            route = Route.Protected.path,
            arguments = listOf(
                navArgument(Route.Protected.ARG_EMERGENCY) {
                    type = NavType.BoolType
                    defaultValue = false
                },
            ),
            // Entering and leaving a session is the app's most meaningful transition — slower.
            enterTransition = { fadeIn(animationSpec = tween(HaoMotion.SLOW)) },
            exitTransition = { fadeOut(animationSpec = tween(HaoMotion.SLOW)) },
            popEnterTransition = { fadeIn(animationSpec = tween(HaoMotion.SLOW)) },
            popExitTransition = { fadeOut(animationSpec = tween(HaoMotion.SLOW)) },
        ) { entry ->
            ProtectedScreen(
                openEmergencyExit = entry.arguments
                    ?.getBoolean(Route.Protected.ARG_EMERGENCY) == true,
                onNavigateHome = {
                    navController.navigate(Route.Home.path) {
                        popUpTo(Route.Home.path) { inclusive = true }
                        launchSingleTop = true
                    }
                },
                onNavigateToReflection = {
                    navController.navigate(Route.Reflection.path) {
                        popUpTo(Route.Home.path) { inclusive = false }
                        launchSingleTop = true
                    }
                },
                onNavigateToScanner = {
                    navController.navigate(Route.QrScanner.createRoute(ScanMode.SESSION))
                },
                onNavigateToReader = {
                    navController.navigate(Route.ReaderLibrary.path) { launchSingleTop = true }
                },
                onNavigateToGong = {
                    navController.navigate(Route.Gong.path) { launchSingleTop = true }
                },
                onNavigateToPractice = {
                    navController.navigate(Route.Practice.path) { launchSingleTop = true }
                },
                onNavigateToJournal = {
                    navController.navigate(Route.JournalLibrary.createRoute(fromSession = true)) {
                        launchSingleTop = true
                    }
                },
            )
        }
        composable(
            route = Route.Reflection.path,
            enterTransition = { fadeIn(animationSpec = tween(HaoMotion.SLOW)) },
            exitTransition = { fadeOut(animationSpec = tween(HaoMotion.SLOW)) },
            popEnterTransition = { fadeIn(animationSpec = tween(HaoMotion.SLOW)) },
            popExitTransition = { fadeOut(animationSpec = tween(HaoMotion.SLOW)) },
        ) {
            ReflectionScreen(
                onDone = {
                    navController.navigate(Route.Home.path) {
                        popUpTo(Route.Home.path) { inclusive = true }
                        launchSingleTop = true
                    }
                },
            )
        }
        composable(Route.BlockedApps.path) {
            BlockedAppsScreen(
                onNavigateBack = { navController.popBackStack() },
                onNavigateToAppPicker = { navController.navigate(Route.AppPicker.path) },
            )
        }
        composable(Route.Websites.path) {
            WebsitesScreen(
                onNavigateBack = { navController.popBackStack() },
            )
        }
        composable(Route.AppPicker.path) {
            AppPickerScreen(
                onNavigateBack = { navController.popBackStack() },
            )
        }
        composable(Route.Journal.path) {
            JournalScreen(
                onNavigateBack = { navController.popBackStack() },
                onOpenLibrary = {
                    navController.navigate(Route.JournalLibrary.createRoute()) {
                        launchSingleTop = true
                    }
                },
                onOpenEntry = { id ->
                    navController.navigate(Route.JournalEditor.createRoute(id))
                },
            )
        }
        composable(
            route = Route.JournalLibrary.path,
            arguments = listOf(
                navArgument(Route.JournalLibrary.ARG_FROM_SESSION) {
                    type = NavType.BoolType
                    defaultValue = false
                },
            ),
        ) {
            JournalLibraryScreen(
                onNavigateBack = { navController.popBackStack() },
                onOpenEntry = { id ->
                    navController.navigate(Route.JournalEditor.createRoute(id))
                },
            )
        }
        composable(
            route = Route.JournalEditor.path,
            arguments = listOf(
                navArgument(Route.JournalEditor.ARG_ENTRY_ID) { type = NavType.LongType },
            ),
        ) {
            JournalEditorScreen(
                onNavigateBack = { navController.popBackStack() },
            )
        }
        composable(
            route = Route.Unblock.path,
            arguments = listOf(
                navArgument("packageName") { type = NavType.StringType },
            ),
        ) {
            UnblockAppScreen(
                onComplete = { navController.popBackStack() },
                onCancel = { navController.popBackStack() },
            )
        }
        composable(Route.Guide.path) {
            MakeShieldGuideScreen(
                onNavigateBack = { navController.popBackStack() },
                onNavigateToScanner = { mode ->
                    navController.navigate(Route.QrScanner.createRoute(mode))
                },
            )
        }
        composable(Route.Gong.path) {
            GongTimerScreen(
                onNavigateBack = { navController.popBackStack() },
                onOpenSchedule = { id ->
                    navController.navigate(Route.GongEditor.createRoute(id)) { launchSingleTop = true }
                },
                onOpenSchedules = {
                    navController.navigate(Route.GongSchedules.path) { launchSingleTop = true }
                },
            )
        }
        composable(Route.GongSchedules.path) {
            GongListScreen(
                onNavigateBack = { navController.popBackStack() },
                onOpenSchedule = { id ->
                    navController.navigate(Route.GongEditor.createRoute(id)) { launchSingleTop = true }
                },
            )
        }
        composable(
            route = Route.GongEditor.path,
            arguments = listOf(
                navArgument(Route.GongEditor.ARG_SCHEDULE_ID) { type = NavType.StringType },
            ),
        ) {
            GongEditorScreen(
                onNavigateBack = { navController.popBackStack() },
            )
        }
        composable(Route.Apps.path) {
            AppsScreen(
                onNavigateBack = { navController.popBackStack() },
                onPassBoundary = { packageName ->
                    navController.navigate(Route.Unblock.createRoute(packageName))
                },
            )
        }
        composable(Route.ReaderLibrary.path) {
            ReaderLibraryScreen(
                onNavigateBack = { navController.popBackStack() },
                onOpenEdition = { edition ->
                    navController.navigate(Route.Reader.createRoute(edition.id))
                },
                onOpenContents = { edition ->
                    navController.navigate(Route.Reader.createRoute(edition.id, contents = true))
                },
            )
        }
        composable(
            route = Route.Reader.path,
            arguments = listOf(
                navArgument(Route.Reader.ARG_EDITION) { type = NavType.StringType },
                navArgument(Route.Reader.ARG_CONTENTS) {
                    type = NavType.BoolType
                    defaultValue = false
                },
            ),
        ) {
            ReaderScreen(
                onNavigateBack = { navController.popBackStack() },
            )
        }
        composable(Route.Practice.path) {
            PracticeListScreen(
                onNavigateBack = { navController.popBackStack() },
                onOpenSession = {
                    navController.navigate(Route.PracticeSession.path) { launchSingleTop = true }
                },
                onOpenEditor = { id -> navController.navigate(Route.PracticeEditor.createRoute(id)) },
                onOpenGong = { navController.navigate(Route.Gong.path) { launchSingleTop = true } },
            )
        }
        composable(
            route = Route.PracticeEditor.path,
            arguments = listOf(
                navArgument(Route.PracticeEditor.ARG_ROUTINE_ID) { type = NavType.StringType },
            ),
        ) {
            PracticeEditorScreen(onNavigateBack = { navController.popBackStack() })
        }
        composable(Route.PracticeSession.path) {
            PracticeSessionScreen(
                onNavigateBack = { navController.popBackStack() },
                onOpenProtected = {
                    navController.navigate(Route.Protected.createRoute()) {
                        popUpTo(Route.Home.path) { inclusive = false }
                        launchSingleTop = true
                    }
                },
            )
        }
        composable(
            route = Route.QrScanner.path,
            arguments = listOf(
                navArgument(Route.QrScanner.ARG_SCAN_MODE) { type = NavType.StringType },
            ),
        ) {
            QrScannerScreen(
                onFinished = { result ->
                    // Session start/end navigation is owned by MainActivity's global collector
                    // (it rebuilds the back stack via popUpTo(Home)); popping here too would race
                    // with it. For registration and errors, just return to the caller.
                    when (result) {
                        is ShieldScanResult.SessionStarted,
                        is ShieldScanResult.SessionEnded -> Unit
                        else -> navController.popBackStack()
                    }
                },
                onCancel = { navController.popBackStack() },
            )
        }
    }
}

/** Where the choice leads. Every path still arrives at "Two ways to begin". */
private fun nextAfterChoice(way: WayIn): String = when (way) {
    WayIn.PRACTISE -> Route.ReadingLanguage.path
    WayIn.LEARN -> Route.WhatFalunDafaIs.createRoute(onboarding = true)
    WayIn.QUIET -> Route.GettingStarted.path
}

/** Home replaces the whole door, whichever step the door began on. */
private fun NavHostController.leaveOnboarding() {
    navigate(Route.Home.path) {
        popUpTo(graph.startDestinationId) { inclusive = true }
        launchSingleTop = true
    }
}