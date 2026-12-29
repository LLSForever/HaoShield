package com.haoshield.data.devnotes

/**
 * Sends queued notes, one at a time. Nothing is posted unless Dev notes is enabled on this
 * device and the owner has stored an HTTPS address and a key. A claimed id is not claimed
 * again until that send finishes, so a retry cannot overlap the first POST.
 */
class DevNotesFlush(
    private val queue: DevNotesQueue,
    private val transport: DevNotesTransport,
) {
    suspend fun flush(
        enabled: Boolean,
        url: String?,
        key: String?,
        online: Boolean,
    ) {
        if (!enabled) return
        val target = url?.let(DevNotesUrl::normalize) ?: return
        val secret = key?.trim().orEmpty()
        if (secret.isEmpty()) return
        if (!online) return

        while (true) {
            val note = queue.claimNext() ?: break
            val outcome = deliver(target, secret, note)
            // A dropped connection leaves the note queued. Stop this round rather than
            // claiming the same id again until the network is actually back.
            if (outcome == DevNotesSendOutcome.RETRY_LATER) break
        }
    }

    suspend fun retry(
        id: String,
        enabled: Boolean,
        url: String?,
        key: String?,
        online: Boolean,
    ) {
        if (!queue.retry(id)) return
        flush(enabled, url, key, online)
    }

    suspend fun sendTest(
        enabled: Boolean,
        url: String?,
        key: String?,
        online: Boolean,
        id: String,
        screen: String,
        appVersion: String,
        createdAt: String,
    ): DevNotesSendOutcome {
        if (!enabled) return DevNotesSendOutcome.FAILED
        val target = url?.let(DevNotesUrl::normalize) ?: return DevNotesSendOutcome.FAILED
        val secret = key?.trim().orEmpty()
        if (secret.isEmpty()) return DevNotesSendOutcome.FAILED
        if (!online) return DevNotesSendOutcome.RETRY_LATER
        val body = DevNotePayload.json(
            kind = DevNoteKind.TEST,
            id = id,
            text = "",
            screen = screen,
            appVersion = appVersion,
            createdAt = createdAt,
        )
        return transport.send(target, secret, body)
    }

    private suspend fun deliver(url: String, key: String, note: DevNote): DevNotesSendOutcome {
        val outcome = try {
            transport.send(url, key, DevNotePayload.json(note))
        } catch (_: Exception) {
            DevNotesSendOutcome.RETRY_LATER
        }
        when (outcome) {
            DevNotesSendOutcome.SENT -> queue.markSent(note.id)
            DevNotesSendOutcome.RETRY_LATER -> queue.releaseToQueue(note.id)
            DevNotesSendOutcome.FAILED -> queue.markFailed(note.id)
        }
        return outcome
    }
}
