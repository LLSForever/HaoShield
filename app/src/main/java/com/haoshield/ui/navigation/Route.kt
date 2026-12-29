package com.haoshield.ui.navigation

import android.net.Uri
import com.haoshield.domain.model.ScanMode

sealed class Route(val path: String) {
    data object Intro : Route("intro")

    /** The choice after the five pages. Not shown again when the introduction is replayed. */
    data object WayIn : Route("way_in")

    /** Which language's books come first. Only the practice path. */
    data object ReadingLanguage : Route("reading_language")

    /**
     * What Falun Dafa is. During onboarding the primary button continues into the Shield;
     * from Settings it simply closes.
     */
    data object WhatFalunDafaIs : Route("what_falun_dafa_is?onboarding={onboarding}") {
        const val ARG_ONBOARDING = "onboarding"

        fun createRoute(onboarding: Boolean): String = "what_falun_dafa_is?onboarding=$onboarding"
    }

    data object GettingStarted : Route("getting_started")

    data object Home : Route("home")

    data object Setup : Route("setup")

    data object Settings : Route("settings")

    /** Hidden until the owner unlocks it on this device. */
    data object DevNotes : Route("dev_notes")

    data object Permissions : Route("permissions")

    /**
     * The running session. The optional argument opens the without-your-Shield flow on arrival,
     * so Settings can reach it without a second copy of that panel existing.
     */
    data object Protected : Route("protected?emergency={emergency}") {
        const val ARG_EMERGENCY = "emergency"

        fun createRoute(emergency: Boolean = false): String = "protected?emergency=$emergency"
    }

    data object Reflection : Route("reflection")

    data object Journal : Route("journal")

    /** The kept library. [ARG_FROM_SESSION] continues the running sitting's page. */
    data object JournalLibrary : Route("journal_library?fromSession={fromSession}") {
        const val ARG_FROM_SESSION = "fromSession"

        fun createRoute(fromSession: Boolean = false): String =
            "journal_library?fromSession=$fromSession"
    }

    data object JournalEditor : Route("journal_editor/{entryId}") {
        const val ARG_ENTRY_ID = "entryId"

        fun createRoute(entryId: Long): String = "journal_editor/$entryId"
    }

    data object Unblock : Route("unblock/{packageName}") {
        fun createRoute(packageName: String): String =
            "unblock/${Uri.encode(packageName)}"
    }

    data object BlockedApps : Route("blocked_apps")

    data object AppPicker : Route("app_picker")

    data object Guide : Route("guide")

    /** Sites to rest in the phone's browsers, read from the address bar. */
    data object Websites : Route("websites")

    /** The gong page: the play button, with the timetable behind its menu. */
    data object Gong : Route("gong")

    /** The gong schedules and presets, in full. */
    data object GongSchedules : Route("gong_schedules")

    /** One gong schedule, opened for editing. */
    data object GongEditor : Route("gong/{scheduleId}") {
        const val ARG_SCHEDULE_ID = "scheduleId"

        fun createRoute(scheduleId: String): String = "gong/${Uri.encode(scheduleId)}"
    }

    /** The home screen's list of apps, when Hǎo Shield is chosen as the phone's home screen. */
    data object Apps : Route("apps")

    /** The reader's front page: the book and its editions. */
    data object ReaderLibrary : Route("reader")

    /**
     * One edition, opened at your saved place. With [ARG_CONTENTS], or when the book has never been
     * opened, it opens at the table of contents, as a book does.
     */
    data object Reader : Route("reader/{editionId}?contents={contents}") {
        const val ARG_EDITION = "editionId"
        const val ARG_CONTENTS = "contents"

        fun createRoute(editionId: String, contents: Boolean = false): String =
            "reader/${Uri.encode(editionId)}?contents=$contents"
    }

    data object QrScanner : Route("qr_scanner/{scanMode}") {
        const val ARG_SCAN_MODE = "scanMode"

        fun createRoute(mode: ScanMode): String = "qr_scanner/${mode.name}"
    }

    /** Practise: guided sessions, the five exercises among them. */
    data object Practice : Route("practice")

    data object PracticeEditor : Route("practice/edit/{routineId}") {
        const val ARG_ROUTINE_ID = "routineId"

        fun createRoute(routineId: String): String = "practice/edit/${Uri.encode(routineId)}"
    }

    /** The practice under way, wherever it was begun. */
    data object PracticeSession : Route("practice/session")
}
