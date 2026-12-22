package com.haoshield.ui.journal

import com.haoshield.domain.model.JournalEntry
import com.haoshield.domain.model.JournalEntryType
import com.haoshield.domain.model.JournalLibrary

/** One sitting's worth of journal entries, so an intention, its unblocks, and its reflection read
 *  together as a single return to yourself rather than scattered rows. */
data class JournalSessionGroup(
    val key: String,
    val dateLabel: String,
    val latestMillis: Long,
    val entries: List<JournalEntryUiModel>,
)

data class JournalEntryUiModel(
    val id: Long,
    val content: String,
    val formattedTime: String,
    val typeLabel: String,
    val appLabel: String?,
    val title: String,
    val preview: String,
    val updatedAtEpochMillis: Long,
    /** Library pages stay at full strength; they are kept until the person deletes them. */
    val alpha: Float = 1f,
) {
    val isUnblockEntry: Boolean
        get() = appLabel != null
}

fun JournalEntry.toUiModel(
    appLabel: String? = null,
    nowMillis: Long = System.currentTimeMillis(),
): JournalEntryUiModel {
    val resolvedAppLabel = unblockedPackageName?.let { packageName ->
        appLabel ?: packageName
    }

    return JournalEntryUiModel(
        id = id,
        content = content,
        formattedTime = JournalDateFormatter.formatTime(createdAtEpochMillis),
        typeLabel = when (type) {
            JournalEntryType.UNBLOCK -> "Unblock intention"
            JournalEntryType.REFLECTION -> "Reflection"
            JournalEntryType.EMERGENCY_EXIT -> "Ended without Shield"
            JournalEntryType.JOURNAL -> "Journal"
        },
        appLabel = resolvedAppLabel,
        title = JournalLibrary.displayTitle(this),
        preview = JournalLibrary.preview(this),
        updatedAtEpochMillis = updatedAtEpochMillis,
    )
}
