package com.haoshield.domain.model

/**
 * The Reflections ridge. Each day stands on its own: a practised day rises, and a day with
 * no reading or practice falls into a valley. The line is not a running total.
 */
object DayRidge {
    const val VALLEY = 0.08f

    fun height(day: DayActivity, practice: Boolean): Float {
        if (practice) {
            if (day.readingMillis <= 0L && day.gongCount <= 0 && day.practiceCount <= 0) return VALLEY
            val reading = (day.readingMillis / 60_000f / 45f).coerceIn(0f, 1f)
            val gong = (day.gongCount / 3f).coerceIn(0f, 1f)
            val exercise = (day.practiceCount / 3f).coerceIn(0f, 1f)
            return (0.28f + 0.72f * maxOf(reading, gong, exercise)).coerceIn(0.28f, 1f)
        }
        if (day.protectedMillis <= 0L && day.sessionCount <= 0) return VALLEY
        val quiet = (day.protectedMillis / 60_000f / 45f).coerceIn(0f, 1f)
        return (0.28f + 0.72f * quiet).coerceIn(0.28f, 1f)
    }

    fun missed(day: DayActivity, practice: Boolean): Boolean = height(day, practice) <= VALLEY + 0.001f
}
