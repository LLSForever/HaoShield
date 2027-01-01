package com.haoshield.domain.launcher

/**
 * The bubble's lists. Hidden apps stay off every list until restored. Favourites keep the
 * person's order. Everything else is alphabetical. Search looks only at names, and a blank
 * query is not a search: it returns the ordinary lists.
 */
object LauncherCatalog {

    fun <T> visible(
        apps: List<T>,
        hidden: Set<String>,
        key: (T) -> String,
    ): List<T> = apps.filterNot { key(it) in hidden }

    fun <T> favourites(
        apps: List<T>,
        favouriteKeys: List<String>,
        hidden: Set<String>,
        key: (T) -> String,
    ): List<T> {
        val byKey = visible(apps, hidden, key).associateBy(key)
        return favouriteKeys.mapNotNull { byKey[it] }
    }

    fun <T> others(
        apps: List<T>,
        favouriteKeys: List<String>,
        hidden: Set<String>,
        key: (T) -> String,
        label: (T) -> String,
    ): List<T> {
        val fav = favouriteKeys.toSet()
        return visible(apps, hidden, key)
            .filterNot { key(it) in fav }
            .sortedBy { label(it).lowercase() }
    }

    /**
     * Search results: matching favourites first, in favourite order, then other matches.
     * A blank query returns nothing here; the caller shows the ordinary lists instead.
     */
    fun <T> search(
        apps: List<T>,
        query: String,
        favouriteKeys: List<String>,
        hidden: Set<String>,
        key: (T) -> String,
        label: (T) -> String,
    ): SearchResults<T> {
        if (query.isBlank()) return SearchResults(emptyList(), emptyList())
        val fav = favourites(apps, favouriteKeys, hidden, key)
            .filter { AppSearch.matches(label(it), query) }
        val rest = AppSearch.rank(
            others(apps, favouriteKeys, hidden, key, label).filter { AppSearch.matches(label(it), query) },
            query,
            label,
        )
        return SearchResults(fav, rest)
    }

    /** Index of the first other-app whose name begins with [letter], or null. */
    fun <T> indexForLetter(
        others: List<T>,
        letter: Char,
        label: (T) -> String,
    ): Int? {
        val want = letter.uppercaseChar()
        val index = others.indexOfFirst { app ->
            label(app).firstOrNull()?.uppercaseChar() == want
        }
        return index.takeIf { it >= 0 }
    }
}

data class SearchResults<T>(
    val favourites: List<T>,
    val others: List<T>,
) {
    val isEmpty: Boolean get() = favourites.isEmpty() && others.isEmpty()
}
