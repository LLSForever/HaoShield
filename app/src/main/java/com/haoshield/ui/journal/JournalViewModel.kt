package com.haoshield.ui.journal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.haoshield.domain.encouragement.EncouragementHeader
import com.haoshield.domain.encouragement.EncouragementStore
import com.haoshield.domain.model.DayActivities
import com.haoshield.domain.model.DayActivity
import com.haoshield.domain.model.WayIn
import com.haoshield.domain.repository.DayActivityStore
import com.haoshield.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class ReflectionsDayCard(
    val epochDay: Long,
    val dateLabel: String,
    val lines: List<String>,
)

@HiltViewModel
class JournalViewModel @Inject constructor(
    encouragement: EncouragementStore,
    dayActivityStore: DayActivityStore,
    settingsRepository: SettingsRepository,
) : ViewModel() {

    private val zone: ZoneId = ZoneId.systemDefault()

    /** The encouragement sentences belong to the practice path. The graph is always shown. */
    val showsPractice: StateFlow<Boolean> = combine(
        settingsRepository.observeWayIn(),
        settingsRepository.observeHasSeenIntro(),
    ) { stored, seen ->
        WayIn.resolve(stored, seen)?.opensPractice == true
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    val header: StateFlow<EncouragementHeader> = encouragement.observeHeader()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), EncouragementHeader())

    val days: StateFlow<List<ReflectionsDayCard>> = combine(
        dayActivityStore.observeDays(),
        showsPractice,
    ) { stored, practice ->
        val today = LocalDate.now(zone).toEpochDay()
        DayActivities.timeline(stored, today).map { day ->
            ReflectionsDayCard(
                epochDay = day.epochDay,
                dateLabel = dateLabel(day.epochDay, today),
                lines = linesFor(day, practice),
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private fun dateLabel(epochDay: Long, today: Long): String = when (epochDay) {
        today -> "Today"
        today - 1 -> "Yesterday"
        else -> JournalDateFormatter.formatEpochDay(epochDay)
    }

    private fun linesFor(day: DayActivity, practice: Boolean): List<String> {
        if (!practice) {
            return listOf(
                quietTimeLine(day.protectedMillis, day.sessionCount),
            )
        }
        return listOf(
            readingLine(day.readingMillis),
            gongLine(day.gongCount),
            practiceLine(day.practiceCount),
        )
    }

    private fun readingLine(millis: Long): String = when {
        millis <= 0L -> "Reading · none yet"
        millis < 60_000L -> "Reading · a glance"
        else -> "Reading · ${minutesPhrase(millis)}"
    }

    private fun gongLine(count: Int): String = when (count) {
        0 -> "Gong · none yet"
        1 -> "Gong · 1 sitting"
        else -> "Gong · $count sittings"
    }

    private fun practiceLine(count: Int): String = when (count) {
        0 -> "Practice · none yet"
        1 -> "Practice · 1 sitting"
        else -> "Practice · $count sittings"
    }

    private fun quietTimeLine(millis: Long, sessions: Int): String = when {
        sessions <= 0 && millis <= 0L -> "Quiet time · none yet"
        sessions == 1 -> "Quiet time · ${minutesPhrase(millis)}"
        else -> "Quiet time · ${minutesPhrase(millis)} across $sessions sittings"
    }

    private fun minutesPhrase(millis: Long): String {
        val minutes = ((millis + 30_000L) / 60_000L).toInt().coerceAtLeast(1)
        return if (minutes == 1) "1 minute" else "$minutes minutes"
    }
}
