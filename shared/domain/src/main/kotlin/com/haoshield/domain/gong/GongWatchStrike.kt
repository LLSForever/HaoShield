package com.haoshield.domain.gong

/**
 * What a paired watch is told when a gong strikes: the schedule, and which part has begun.
 *
 * Kept apart from the sitting's own notice so a watch can treat each strike as a fresh alert
 * rather than an update to an ongoing one.
 */
data class GongWatchStrikeNotice(
    val title: String,
    val line: String,
)

/** One posted strike alert: a new id, and the previous strike's id to take away first. */
data class GongWatchStrikeDispatch(
    val notificationId: Int,
    val cancelId: Int?,
    val title: String,
    val line: String,
)

/**
 * Whether and how a strike reaches a watch.
 *
 * Each strike gets a fresh id so Fitbit, Wear OS, Galaxy and Garmin companions treat it as a
 * new event. The previous strike notification is cancelled so the shade does not fill up.
 */
object GongWatchStrikes {

    const val FIRST_ID = 0x6070
    const val LAST_ID = 0x60FF
    const val NO_ID = 0

    fun notice(
        scheduleName: String,
        kind: GongRingKind,
        segmentIndex: Int,
        segmentCount: Int,
        partLabel: String = "",
        fallbackLine: String = "",
    ): GongWatchStrikeNotice {
        val title = scheduleName.ifBlank { "Gong" }
        val line = when (kind) {
            GongRingKind.PRE_ALERT -> fallbackLine.ifBlank { "Begins soon" }
            GongRingKind.END -> "Finished"
            GongRingKind.START, GongRingKind.SEGMENT -> when {
                segmentCount <= 0 -> fallbackLine.ifBlank { title }
                partLabel.isNotBlank() && segmentCount > 1 ->
                    "$partLabel · Part ${segmentIndex + 1} of $segmentCount"
                segmentCount > 1 -> "Part ${segmentIndex + 1} of $segmentCount"
                else -> fallbackLine.ifBlank { "Until the sitting ends" }
            }
        }
        return GongWatchStrikeNotice(title = title, line = line)
    }

    fun shouldPost(enabled: Boolean, notificationsAllowed: Boolean): Boolean =
        enabled && notificationsAllowed

    fun nextId(lastId: Int): Int = when {
        lastId < FIRST_ID || lastId >= LAST_ID -> FIRST_ID
        else -> lastId + 1
    }

    /**
     * Plans one strike alert. Null when the toggle is off or notifications are not allowed.
     */
    fun plan(
        enabled: Boolean,
        notificationsAllowed: Boolean,
        lastId: Int,
        notice: GongWatchStrikeNotice,
    ): GongWatchStrikeDispatch? {
        if (!shouldPost(enabled, notificationsAllowed)) return null
        val id = nextId(lastId)
        return GongWatchStrikeDispatch(
            notificationId = id,
            cancelId = lastId.takeIf { it in FIRST_ID..LAST_ID },
            title = notice.title,
            line = notice.line,
        )
    }
}
