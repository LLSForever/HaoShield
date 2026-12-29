package com.haoshield.data.devnotes

/**
 * A short name for the screen a note was written on. Route arguments stay out of it, so a
 * journal page id or a scanned package never leaves with the note.
 */
object DevNotesScreenNames {
    fun fromRoute(route: String?): String {
        val path = route.orEmpty().substringBefore('?').substringBefore('/')
        return when {
            route.isNullOrBlank() -> "Unknown"
            path == "intro" -> "Introduction"
            path == "way_in" -> "Way in"
            path == "reading_language" -> "Reading language"
            path == "what_falun_dafa_is" -> "What Falun Dafa is"
            path == "getting_started" -> "Getting started"
            path == "home" -> "Home"
            path == "setup" -> "Setup"
            path == "settings" -> "Settings"
            path == "permissions" -> "Permissions"
            path == "protected" -> "Protected time"
            path == "reflection" -> "Reflection"
            path == "journal" -> "Reflections"
            path == "journal_library" -> "Journal"
            path == "journal_editor" -> "Journal page"
            path == "unblock" -> "Unblock"
            path == "blocked_apps" -> "Blocked apps"
            path == "app_picker" -> "App picker"
            path == "guide" -> "Make your Shield"
            path == "websites" -> "Websites"
            path == "gong" && route.contains('/') -> "Gong schedule"
            path == "gong" -> "Gong"
            path == "gong_schedules" -> "Gong schedules"
            path == "apps" -> "Apps"
            path == "reader" && route.contains('/') -> "Reader"
            path == "reader" -> "Read"
            path == "practice" && route.contains("session") -> "Practice"
            path == "practice" && route.contains("edit") -> "Practice editor"
            path == "practice" -> "Practise"
            path == "qr_scanner" -> "Scanner"
            path == "dev_notes" -> "Dev notes"
            else -> "Unknown"
        }
    }
}
