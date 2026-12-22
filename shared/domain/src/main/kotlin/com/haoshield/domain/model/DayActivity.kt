package com.haoshield.domain.model

/**
 * One local day's quiet activity, kept long enough for Reflections to walk day by day.
 *
 * This is not a score. Amounts sit on the day they belong to and are let go after [KEEP_DAYS],
 * the same season Reflections used to keep for written notes. The Journal library is separate
 * and permanent.
 */
data class DayActivity(
    val epochDay: Long,
    val readingMillis: Long = 0L,
    val gongCount: Int = 0,
    val practiceCount: Int = 0,
    val protectedMillis: Long = 0L,
    val sessionCount: Int = 0,
) {
    fun hasAnything(): Boolean =
        readingMillis > 0L || gongCount > 0 || practiceCount > 0 ||
            protectedMillis > 0L || sessionCount > 0
}

object DayActivities {
    const val KEEP_DAYS = 30

    fun addReading(days: List<DayActivity>, day: Long, millis: Long, today: Long): List<DayActivity> {
        if (millis <= 0L) return fold(days, today)
        return fold(upsert(days, day) { it.copy(readingMillis = it.readingMillis + millis) }, today)
    }

    fun addGong(days: List<DayActivity>, day: Long, today: Long): List<DayActivity> =
        fold(upsert(days, day) { it.copy(gongCount = it.gongCount + 1) }, today)

    fun addPractice(days: List<DayActivity>, day: Long, today: Long): List<DayActivity> =
        fold(upsert(days, day) { it.copy(practiceCount = it.practiceCount + 1) }, today)

    fun addProtected(
        days: List<DayActivity>,
        day: Long,
        millis: Long,
        today: Long,
    ): List<DayActivity> {
        if (millis < 0L) return fold(days, today)
        return fold(
            upsert(days, day) {
                it.copy(
                    protectedMillis = it.protectedMillis + millis,
                    sessionCount = it.sessionCount + 1,
                )
            },
            today,
        )
    }

    fun fold(days: List<DayActivity>, today: Long): List<DayActivity> {
        val earliest = today - (KEEP_DAYS - 1)
        return days
            .filter { it.epochDay in earliest..today && it.hasAnything() }
            .sortedBy { it.epochDay }
    }

    /**
     * Days the horizontal stream can walk: from the first kept day (or today) through today,
     * including quiet days in between so the graph and the cards stay in step.
     */
    fun timeline(days: List<DayActivity>, today: Long): List<DayActivity> {
        val folded = fold(days, today)
        val first = folded.minOfOrNull { it.epochDay } ?: today
        val byDay = folded.associateBy { it.epochDay }
        return (first..today).map { day -> byDay[day] ?: DayActivity(epochDay = day) }
    }

    fun encode(days: List<DayActivity>): String =
        days.joinToString(";") { day ->
            "${day.epochDay},${day.readingMillis},${day.gongCount},${day.practiceCount}," +
                "${day.protectedMillis},${day.sessionCount}"
        }

    fun decode(raw: String?): List<DayActivity> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(';').mapNotNull { token ->
            val fields = token.split(',')
            if (fields.size != 6) return@mapNotNull null
            val day = fields[0].toLongOrNull() ?: return@mapNotNull null
            val reading = fields[1].toLongOrNull() ?: return@mapNotNull null
            val gong = fields[2].toIntOrNull() ?: return@mapNotNull null
            val practice = fields[3].toIntOrNull() ?: return@mapNotNull null
            val protected = fields[4].toLongOrNull() ?: return@mapNotNull null
            val sessions = fields[5].toIntOrNull() ?: return@mapNotNull null
            if (reading < 0L || gong < 0 || practice < 0 || protected < 0L || sessions < 0) {
                return@mapNotNull null
            }
            DayActivity(
                epochDay = day,
                readingMillis = reading,
                gongCount = gong,
                practiceCount = practice,
                protectedMillis = protected,
                sessionCount = sessions,
            )
        }
    }

    private fun upsert(
        days: List<DayActivity>,
        day: Long,
        change: (DayActivity) -> DayActivity,
    ): List<DayActivity> {
        val current = days.toMutableList()
        val index = current.indexOfFirst { it.epochDay == day }
        if (index >= 0) {
            current[index] = change(current[index])
        } else {
            current += change(DayActivity(epochDay = day))
        }
        return current
    }
}

/**
 * Where the focused day sits on the always-visible stroke.
 *
 * A single day rests in the middle. Otherwise the marker travels from the first day on the left
 * to the last day on the right, so a swipe through the cards moves the mark along the ink.
 */
object DayGraphFocus {
    fun markerFraction(focusedIndex: Int, dayCount: Int): Float {
        if (dayCount <= 1) return 0.5f
        val index = focusedIndex.coerceIn(0, dayCount - 1)
        return index.toFloat() / (dayCount - 1).toFloat()
    }

    fun focusedIndex(markerFraction: Float, dayCount: Int): Int {
        if (dayCount <= 1) return 0
        val t = markerFraction.coerceIn(0f, 1f)
        return (t * (dayCount - 1)).toInt().coerceIn(0, dayCount - 1)
    }
}
