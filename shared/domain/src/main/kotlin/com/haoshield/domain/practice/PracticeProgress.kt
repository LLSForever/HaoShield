package com.haoshield.domain.practice

/**
 * Where a practice stands, worked out from the player's position: which step, and how much of the
 * whole is left. Steps whose recording hasn't been opened yet count at their stated minutes.
 */
data class PracticeProgress(
    val stepIndex: Int,
    val stepCount: Int,
    val stepPositionMillis: Long,
    val stepLengthMillis: Long,
    val remainingMillis: Long,
) {
    val stepFraction: Float
        get() = if (stepLengthMillis <= 0) 0f else (stepPositionMillis.toFloat() / stepLengthMillis).coerceIn(0f, 1f)

    val isLastStep: Boolean get() = stepIndex >= stepCount - 1

    companion object {
        /**
         * @param knownLengths the real length of each step's recording where the player knows it,
         *   null where it doesn't yet; indexed like [PracticeRoutine.steps].
         */
        fun of(
            routine: PracticeRoutine,
            stepIndex: Int,
            positionMillis: Long,
            knownLengths: List<Long?>,
        ): PracticeProgress {
            val steps = routine.steps
            if (steps.isEmpty()) return PracticeProgress(0, 0, 0, 0, 0)
            val index = stepIndex.coerceIn(0, steps.lastIndex)
            fun lengthOf(i: Int): Long =
                knownLengths.getOrNull(i)?.takeIf { it > 0 } ?: (steps[i].minutes * 60_000L)
            val length = lengthOf(index)
            val position = positionMillis.coerceIn(0, length)
            val after = (index + 1..steps.lastIndex).sumOf(::lengthOf)
            return PracticeProgress(
                stepIndex = index,
                stepCount = steps.size,
                stepPositionMillis = position,
                stepLengthMillis = length,
                remainingMillis = (length - position) + after,
            )
        }
    }
}

/** "About 2 hours", "About 45 minutes", "Under a minute": a length said the way a person says it. */
fun describeLength(millis: Long): String {
    val minutes = ((millis + 30_000) / 60_000).toInt()
    return when {
        millis < 60_000 -> "Under a minute"
        minutes < 60 -> if (minutes == 1) "1 minute" else "$minutes minutes"
        else -> {
            val h = minutes / 60
            val m = minutes % 60
            val hours = if (h == 1) "1 hour" else "$h hours"
            if (m == 0) hours else "$hours $m min"
        }
    }
}
