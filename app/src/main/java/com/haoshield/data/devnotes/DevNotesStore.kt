package com.haoshield.data.devnotes

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class DevNotesCredentials(
    val url: String,
    val key: String,
)

/**
 * Everything Dev notes keeps, in the app's no-backup folder so it is left out of cloud backup
 * and device transfer. The webhook address and key are encrypted with [DevNotesCrypto] before
 * they touch disk, and neither is ever written to a log.
 */
@Singleton
class DevNotesStore @Inject constructor(
    @ApplicationContext context: Context,
    private val crypto: DevNotesCrypto,
) {
    private val folder = File(context.noBackupFilesDir, "dev-notes")
    private val mutex = Mutex()

    private val _enabled = MutableStateFlow(false)
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    private val _configured = MutableStateFlow(false)
    val configured: StateFlow<Boolean> = _configured.asStateFlow()

    private val _notes = MutableStateFlow<List<DevNote>>(emptyList())
    val notes: StateFlow<List<DevNote>> = _notes.asStateFlow()

    private val _draft = MutableStateFlow("")
    val draft: StateFlow<String> = _draft.asStateFlow()

    private val _loaded = MutableStateFlow(false)
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()

    suspend fun load() = mutex.withLock {
        withContext(Dispatchers.IO) {
            folder.mkdirs()
            _enabled.value = enabledFile().takeIf { it.exists() }?.readText() == "1"
            _draft.value = draftFile().takeIf { it.exists() }?.readText().orEmpty()
            _notes.value = notesFile().takeIf { it.exists() }?.readText()?.let(DevNotesCodec::decode)
                .orEmpty()
            _configured.value = readCredentials() != null
            _loaded.value = true
        }
    }

    suspend fun setEnabled(enabled: Boolean) = mutex.withLock {
        withContext(Dispatchers.IO) {
            folder.mkdirs()
            enabledFile().writeText(if (enabled) "1" else "0")
            _enabled.value = enabled
        }
    }

    suspend fun saveDraft(text: String) = mutex.withLock {
        withContext(Dispatchers.IO) {
            folder.mkdirs()
            draftFile().writeText(text)
            _draft.value = text
        }
    }

    suspend fun saveNotes(notes: List<DevNote>) = mutex.withLock {
        withContext(Dispatchers.IO) {
            folder.mkdirs()
            notesFile().writeText(DevNotesCodec.encode(notes))
            _notes.value = notes
        }
    }

    suspend fun saveCredentials(url: String, key: String) = mutex.withLock {
        withContext(Dispatchers.IO) {
            folder.mkdirs()
            val payload = buildString {
                append(DevNotePayload.quote(url))
                append('\n')
                append(DevNotePayload.quote(key))
            }
            credentialsFile().writeBytes(crypto.encrypt(payload.toByteArray(Charsets.UTF_8)))
            _configured.value = true
        }
    }

    suspend fun clearCredentials() = mutex.withLock {
        withContext(Dispatchers.IO) {
            credentialsFile().delete()
            _configured.value = false
        }
    }

    suspend fun credentials(): DevNotesCredentials? = mutex.withLock {
        withContext(Dispatchers.IO) { readCredentials() }
    }

    /** The stored address, for the setup field. The key is never returned to the UI in the clear
     *  except as a masked placeholder that the owner can replace. */
    suspend fun storedUrl(): String? = credentials()?.url

    suspend fun hasKey(): Boolean = credentials()?.key?.isNotEmpty() == true

    private fun readCredentials(): DevNotesCredentials? {
        val file = credentialsFile()
        if (!file.exists()) return null
        return try {
            val plain = crypto.decrypt(file.readBytes()).toString(Charsets.UTF_8)
            val lines = plain.split('\n', limit = 2)
            if (lines.size != 2) return null
            val url = unquote(lines[0]) ?: return null
            val key = unquote(lines[1]) ?: return null
            if (DevNotesUrl.normalize(url) == null || key.isBlank()) return null
            DevNotesCredentials(url, key)
        } catch (_: Exception) {
            null
        }
    }

    private fun unquote(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.length < 2 || trimmed.first() != '"' || trimmed.last() != '"') return null
        val inner = trimmed.substring(1, trimmed.length - 1)
        val out = StringBuilder()
        var i = 0
        while (i < inner.length) {
            val ch = inner[i]
            if (ch == '\\' && i + 1 < inner.length) {
                when (val next = inner[i + 1]) {
                    '"', '\\', '/' -> out.append(next)
                    'b' -> out.append('\b')
                    'f' -> out.append('\u000C')
                    'n' -> out.append('\n')
                    'r' -> out.append('\r')
                    't' -> out.append('\t')
                    'u' -> {
                        if (i + 5 >= inner.length) return null
                        val hex = inner.substring(i + 2, i + 6)
                        val code = hex.toIntOrNull(16) ?: return null
                        out.append(code.toChar())
                        i += 4
                    }
                    else -> return null
                }
                i += 2
            } else {
                out.append(ch)
                i++
            }
        }
        return out.toString()
    }

    private fun enabledFile() = File(folder, "enabled")
    private fun draftFile() = File(folder, "draft")
    private fun notesFile() = File(folder, "notes.json")
    private fun credentialsFile() = File(folder, "credentials.bin")
}
