package com.haoshield.domain.launcher

/**
 * Favourites the person chose for the home-screen bubble. Empty until they add one.
 * Order is theirs. Keys that no longer match an installed app are dropped when the list is pruned.
 */
object LauncherFavourites {

    fun add(current: List<String>, key: String): List<String> {
        if (key.isBlank() || key in current) return current
        return current + key
    }

    fun remove(current: List<String>, key: String): List<String> =
        current.filterNot { it == key }

    fun move(current: List<String>, from: Int, to: Int): List<String> {
        if (from !in current.indices || to !in current.indices || from == to) return current
        val next = current.toMutableList()
        val item = next.removeAt(from)
        next.add(to, item)
        return next
    }

    fun prune(current: List<String>, present: Set<String>): List<String> =
        current.filter { it in present }

    fun encode(keys: List<String>): String = keys.joinToString(SEPARATOR)

    fun decode(raw: String?): List<String> =
        raw.orEmpty().split(SEPARATOR).map { it.trim() }.filter { it.isNotEmpty() }.distinct()

    private const val SEPARATOR = "\n"
}
