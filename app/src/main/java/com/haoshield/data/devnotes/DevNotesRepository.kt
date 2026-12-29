package com.haoshield.data.devnotes

import com.haoshield.BuildConfig
import com.haoshield.domain.service.Clock
import java.time.Instant
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@Singleton
class DevNotesRepository @Inject constructor(
    private val store: DevNotesStore,
    private val http: DevNotesHttp,
    private val network: DevNotesNetwork,
    private val shortcut: DevNotesShortcut,
    private val clock: Clock,
) {
    private val queue = DevNotesQueue()
    private val flush = DevNotesFlush(queue, http)
    private val unlock = DevNotesUnlock()
    private val mutex = Mutex()

    private val _ready = MutableStateFlow(false)
    val ready: StateFlow<Boolean> = _ready.asStateFlow()

    val enabled: StateFlow<Boolean> = store.enabled
    val configured: StateFlow<Boolean> = store.configured
    val notes: StateFlow<List<DevNote>> = store.notes
    val draft: StateFlow<String> = store.draft

    private val _currentScreen = MutableStateFlow("Home")
    val currentScreen: StateFlow<String> = _currentScreen.asStateFlow()

    private val _captureOpen = MutableStateFlow(false)
    val captureOpen: StateFlow<Boolean> = _captureOpen.asStateFlow()

    private val _captureScreen = MutableStateFlow("Home")
    val captureScreen: StateFlow<String> = _captureScreen.asStateFlow()

    suspend fun start() {
        store.load()
        queue.replaceAll(store.notes.value)
        shortcut.sync(store.enabled.value)
        _ready.value = true
        flushQueued()
    }

    fun setCurrentScreen(route: String?) {
        _currentScreen.value = DevNotesScreenNames.fromRoute(route)
    }

    suspend fun onVersionTap(): Boolean {
        val unlocked = unlock.onVersionTap(clock.nowMillis(), store.enabled.value)
        if (unlocked && !store.enabled.value) {
            store.setEnabled(true)
            shortcut.sync(true)
        }
        return store.enabled.value
    }

    suspend fun turnOff() {
        unlock.reset()
        closeCapture()
        store.setEnabled(false)
        shortcut.sync(false)
    }

    suspend fun saveSetup(url: String, key: String): Boolean {
        val normalized = DevNotesUrl.normalize(url) ?: return false
        val existing = store.credentials()
        val secret = key.trim().ifEmpty { existing?.key.orEmpty() }
        if (secret.isEmpty()) return false
        store.saveCredentials(normalized, secret)
        flushQueued()
        return true
    }

    suspend fun clearSetup() {
        store.clearCredentials()
    }

    suspend fun storedUrl(): String = store.storedUrl().orEmpty()

    suspend fun hasStoredKey(): Boolean = store.hasKey()

    suspend fun saveDraft(text: String) {
        store.saveDraft(text)
    }

    suspend fun submitDraft(screen: String = currentScreen.value): Boolean {
        val text = store.draft.value.trim()
        if (text.isEmpty()) return false
        enqueue(text, screen)
        store.saveDraft("")
        return true
    }

    suspend fun retry(id: String) {
        mutex.withLock {
            val credentials = store.credentials()
            flush.retry(
                id = id,
                enabled = store.enabled.value,
                url = credentials?.url,
                key = credentials?.key,
                online = network.isOnline(),
            )
            persistQueue()
        }
    }

    suspend fun testConnection(): DevNotesSendOutcome {
        val credentials = store.credentials()
        return flush.sendTest(
            enabled = store.enabled.value,
            url = credentials?.url,
            key = credentials?.key,
            online = network.isOnline(),
            id = UUID.randomUUID().toString(),
            screen = "Dev notes",
            appVersion = BuildConfig.VERSION_NAME,
            createdAt = Instant.ofEpochMilli(clock.nowMillis()).toString(),
        )
    }

    fun openCapture() {
        if (!store.enabled.value) return
        _captureScreen.value = currentScreen.value
        _captureOpen.value = true
    }

    fun closeCapture() {
        _captureOpen.value = false
    }

    suspend fun flushQueued() {
        if (!_ready.value) return
        mutex.withLock {
            val credentials = store.credentials()
            flush.flush(
                enabled = store.enabled.value,
                url = credentials?.url,
                key = credentials?.key,
                online = network.isOnline(),
            )
            persistQueue()
        }
    }

    fun observeOnline() = network.observeOnline()

    private suspend fun enqueue(text: String, screen: String) {
        mutex.withLock {
            val note = DevNote(
                id = UUID.randomUUID().toString(),
                text = text,
                screen = screen,
                appVersion = BuildConfig.VERSION_NAME,
                createdAt = Instant.ofEpochMilli(clock.nowMillis()).toString(),
                status = DevNoteStatus.QUEUED,
            )
            queue.enqueue(note)
            persistQueue()
        }
        flushQueued()
    }

    private suspend fun persistQueue() {
        store.saveNotes(queue.snapshot())
    }
}
