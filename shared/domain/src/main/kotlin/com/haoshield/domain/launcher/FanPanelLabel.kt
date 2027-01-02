package com.haoshield.domain.launcher

/**
 * What a fan panel writes for an app name.
 *
 * Up to eight letters, spaces ignored, stay whole. A longer name of several words
 * becomes the initials of its first four words. A longer single word keeps its first
 * six letters.
 */
object FanPanelLabel {
    fun of(name: String): String {
        val letters = name.filter { !it.isWhitespace() }
        if (letters.length <= 8) return letters.uppercase()
        val words = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.size > 1) {
            return words.take(4).mapNotNull { word ->
                word.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()
            }.joinToString("")
        }
        return letters.take(6).uppercase()
    }
}
