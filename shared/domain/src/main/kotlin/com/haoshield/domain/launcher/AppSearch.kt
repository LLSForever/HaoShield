package com.haoshield.domain.launcher

import java.text.Normalizer

/**
 * The home screen's search: it looks only at the names of apps on the phone, and nothing typed
 * leaves it. Matching ignores case and accents, so "cafe" finds "Café", and a name matches when
 * the words typed each begin one of its words or appear inside it.
 */
object AppSearch {

    /** True when [label] is a match for what was typed. A blank query matches everything. */
    fun matches(label: String, query: String): Boolean {
        val wanted = fold(query).split(' ').filter { it.isNotEmpty() }
        if (wanted.isEmpty()) return true
        val name = fold(label)
        return wanted.all { name.contains(it) }
    }

    /**
     * Orders matches so names that begin with the query come first, then names with a word that
     * begins with it, then the rest; within each, the order given (alphabetical) is kept.
     */
    fun <T> rank(items: List<T>, query: String, label: (T) -> String): List<T> {
        val q = fold(query).trim()
        val matching = items.filter { matches(label(it), query) }
        if (q.isEmpty()) return matching
        return matching.sortedBy { item ->
            val name = fold(label(item))
            when {
                name.startsWith(q) -> 0
                name.split(' ').any { it.startsWith(q) } -> 1
                else -> 2
            }
        }
    }

    private val marks = Regex("\\p{Mn}+")
    private val spaces = Regex("[\\s\\p{Punct}]+")

    private fun fold(text: String): String =
        Normalizer.normalize(text, Normalizer.Form.NFD)
            .replace(marks, "")
            .lowercase()
            .replace(spaces, " ")
}
