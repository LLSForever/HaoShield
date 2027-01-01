package com.haoshield.ui.journal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.haoshield.domain.encouragement.EncouragementHeader
import com.haoshield.domain.encouragement.EncouragementStore
import com.haoshield.domain.model.DayActivities
import com.haoshield.domain.model.DayActivity
import com.haoshield.domain.model.DayRidge
import com.haoshield.domain.model.JournalByDay
import com.haoshield.domain.model.JournalEntry
import com.haoshield.domain.model.JournalEntryType
import com.haoshield.domain.model.WayIn
import com.haoshield.domain.repository.DayActivityStore
import com.haoshield.domain.repository.JournalRepository
import com.haoshield.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ReflectionsDayCard(
    val epochDay: Long,
    val dateLabel: String,
    val lines: List<String>,
    val rows: List<DayFact> = emptyList(),
    val ridge: Float = DayRidge.VALLEY,
    val missed: Boolean = true,
)

data class DayFact(val label: String, val value: String)

data class DayJournalPage(
    val id: Long,
    val timeLabel: String,
    val text: String,
)

@HiltViewModel
class JournalViewModel @Inject constructor(
    encouragement: EncouragementStore,
    dayActivityStore: DayActivityStore,
    settingsRepository: SettingsRepository,
    private val journalRepository: JournalRepository,
) : ViewModel() {

    private val _openEditor = Channel<Long>(Channel.BUFFERED)
    val openEditor = _openEditor.receiveAsFlow()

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
                dateLabel = ridgeDateLabel(day.epochDay),
                lines = linesFor(day, practice),
                rows = rowsFor(day, practice),
                ridge = DayRidge.height(day, practice),
                missed = DayRidge.missed(day, practice),
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val journal: StateFlow<Map<Long, List<DayJournalPage>>> = journalRepository.observeEntries()
        .combine(days) { entries, timeline ->
            timeline.associate { day ->
                day.epochDay to JournalByDay.onDay(entries, day.epochDay, zone).map { entry ->
                    DayJournalPage(
                        id = entry.id,
                        timeLabel = JournalByDay.timeOfDay(entry, zone),
                        text = entry.content.trim(),
                    )
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    fun writeAbout(epochDay: Long) {
        viewModelScope.launch {
            val today = LocalDate.now(zone).toEpochDay()
            val millis = if (epochDay == today) {
                System.currentTimeMillis()
            } else {
                LocalDate.ofEpochDay(epochDay).atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
            }
            val saved = journalRepository.saveEntry(
                JournalEntry(
                    content = "",
                    createdAtEpochMillis = millis,
                    type = JournalEntryType.JOURNAL,
                    updatedAtEpochMillis = millis,
                ),
            )
            _openEditor.send(saved.id)
        }
    }

    private fun rowsFor(day: DayActivity, practice: Boolean): List<DayFact> {
        if (!practice) {
            return listOf(DayFact("Quiet time", quietValue(day)))
        }
        return listOf(
            DayFact("Reading", readingValue(day.readingMillis)),
            DayFact("Gong", sittingValue(day.gongCount)),
            DayFact("Practice", sittingValue(day.practiceCount)),
        )
    }

    private fun readingValue(millis: Long): String = when {
        millis <= 0L -> "none yet"
        millis < 60_000L -> "a glance"
        else -> minutesPhrase(millis)
    }

    private fun sittingValue(count: Int): String = when (count) {
        0 -> "none yet"
        1 -> "1 sitting"
        else -> "$count sittings"
    }

    private fun quietValue(day: DayActivity): String = when {
        day.sessionCount <= 0 && day.protectedMillis <= 0L -> "none yet"
        else -> minutesPhrase(day.protectedMillis)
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
