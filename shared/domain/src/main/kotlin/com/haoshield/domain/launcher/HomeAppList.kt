package com.haoshield.domain.launcher

/**
 * The home screen's list while protected time runs.
 *
 * Apps chosen to rest leave the ordinary list. They are not gone: a closed line holds them, and
 * opening one is the same written sentence as the boundary. Search does not surface a rested app
 * while that line is closed. An empty search that would have found one says that some apps are
 * resting, so the absence reads as the session and not as a lost app.
 */
object HomeAppList {

    fun <T> arrange(
        apps: List<T>,
        query: String,
        blocked: Set<String>,
        protected: Boolean,
        restedOpen: Boolean,
        packageName: (T) -> String,
        label: (T) -> String,
    ): ArrangedApps<T> {
        if (!protected || blocked.isEmpty()) {
            return ArrangedApps(
                shown = AppSearch.rank(apps, query, label),
                rested = emptyList(),
                someAreResting = false,
            )
        }
        val (resting, open) = apps.partition { packageName(it) in blocked }
        val shown = AppSearch.rank(open, query, label)
        val restedMatches = AppSearch.rank(resting, query, label)
        val typing = query.isNotBlank()
        return ArrangedApps(
            shown = shown,
            rested = when {
                restedOpen -> restedMatches
                typing -> emptyList()
                else -> resting
            },
            someAreResting = !restedOpen && typing && shown.isEmpty() && restedMatches.isNotEmpty(),
        )
    }
}

data class ArrangedApps<T>(
    val shown: List<T>,
    val rested: List<T>,
    /** A search found nothing in view, and a rested app would have matched behind the closed line. */
    val someAreResting: Boolean,
)
