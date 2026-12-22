package com.haoshield.desktop.data

import com.haoshield.domain.model.JournalEntry
import com.haoshield.domain.model.JournalEntryType
import com.haoshield.domain.repository.JournalRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File

/**
 * The journal, as a plain text file — one entry per line, oldest first.
 *
 * Room's place on the desktop, until there is enough here to want a database. The format is
 * deliberately legible: this is the person's own writing, and they should be able to open the file
 * and read it without the app.
 */
class DesktopJournalRepository(private val file: File) : JournalRepository {

    private val entries = MutableStateFlow(readFromDisk())

    override fun observeEntries(): Flow<List<JournalEntry>> = entries.asStateFlow()

    override suspend fun getEntry(id: Long): JournalEntry? = entries.value.firstOrNull { it.id == id }

    // A mutex rather than @Synchronized: these are suspending, and blocking a coroutine's thread to
    // guard a file write is exactly what a mutex is for.
    private val writeLock = Mutex()

    override suspend fun saveEntry(entry: JournalEntry): JournalEntry = writeLock.withLock {
        val saved = if (entry.id == 0L) {
            entry.copy(id = (entries.value.maxOfOrNull { it.id } ?: 0L) + 1L)
        } else {
            entry
        }
        val current = entries.value.toMutableList()
        val index = current.indexOfFirst { it.id == saved.id }
        if (index >= 0) current[index] = saved else current += saved
        entries.value = current
        writeToDisk(current)
        saved
    }

    override suspend fun deleteEntry(id: Long) = writeLock.withLock {
        val kept = entries.value.filterNot { it.id == id }
        if (kept.size != entries.value.size) {
            entries.value = kept
            writeToDisk(kept)
        }
    }

    override suspend fun pruneEntriesBefore(cutoffEpochMillis: Long) {
        // Journal pages stay until the person deletes them.
    }

    private fun readFromDisk(): List<JournalEntry> {
        if (!file.exists()) return emptyList()
        return runCatching {
            file.readLines().mapNotNull(::decode)
        }.getOrDefault(emptyList())
    }

    private fun writeToDisk(values: List<JournalEntry>) {
        runCatching {
            file.parentFile?.mkdirs()
            val temp = File(file.parentFile, "${file.name}.tmp")
            temp.writeText(values.joinToString("\n", postfix = "\n", transform = ::encode))
            if (!temp.renameTo(file)) {
                file.delete()
                temp.renameTo(file)
            }
        }
    }

    // id \t createdAt \t sessionId \t type \t unblocked \t updatedAt \t title \t content
    // Older files omitted updatedAt and title; decode still reads those six-column lines.
    private fun encode(entry: JournalEntry): String = listOf(
        entry.id.toString(),
        entry.createdAtEpochMillis.toString(),
        entry.sessionId?.toString().orEmpty(),
        entry.type.name,
        entry.unblockedPackageName.orEmpty(),
        entry.updatedAtEpochMillis.toString(),
        escape(entry.title.orEmpty()),
        escape(entry.content),
    ).joinToString("\t")

    private fun decode(line: String): JournalEntry? {
        if (line.isBlank()) return null
        val parts = line.split("\t")
        if (parts.size < 6) return null

        val created = parts[1].toLongOrNull() ?: return null
        val modern = parts.size >= 8
        val content = if (modern) {
            unescape(parts.drop(7).joinToString("\t"))
        } else {
            unescape(parts.drop(5).joinToString("\t"))
        }
        return JournalEntry(
            id = parts[0].toLongOrNull() ?: return null,
            createdAtEpochMillis = created,
            sessionId = parts[2].toLongOrNull(),
            type = runCatching { JournalEntryType.valueOf(parts[3]) }
                .getOrDefault(JournalEntryType.REFLECTION),
            unblockedPackageName = parts[4].takeIf(String::isNotBlank),
            updatedAtEpochMillis = if (modern) parts[5].toLongOrNull() ?: created else created,
            title = if (modern) unescape(parts[6]).takeIf { it.isNotBlank() } else null,
            content = content,
        )
    }

    private fun escape(value: String): String =
        value.replace("\\", "\\\\").replace("\n", "\\n").replace("\t", "\\t")

    private fun unescape(value: String): String =
        value.replace("\\t", "\t").replace("\\n", "\n").replace("\\\\", "\\")
}
