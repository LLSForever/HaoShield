package com.haoshield.domain.audio

import com.haoshield.domain.model.WayIn
import com.haoshield.domain.practice.PracticeLinks

/**
 * Which sound a protected session plays, and where the Falun Dafa path's recording comes from.
 *
 * The practice path uses the official Pudu (普度) track listed on falundafa.org. Everyone else
 * keeps the bundled session music. The recording is never stored in this repository: the app
 * fetches it from the same media host as the exercise music, keeps a private copy, and falls
 * back to the bundled track when that copy is not yet on the device and the network is not there.
 */
object SessionMusic {

    /**
     * Official 128 kbps Pudu, as listed on the Falun Dafa music pages (checked 22 December 2026):
     * [https://en.falundafa.org/falun-dafa-video-audio-sup.html] and
     * [https://gb.falundafa.org/falun-dafa-video-audio-sup.html]. The site gives the length as
     * 36 minutes and the size as 33 MB.
     */
    const val PUDU_URL =
        "https://media.falundafa.org/media1/media/dafa/music/128k/PuDu.mp3"

    const val PUDU_FILE_NAME = "PuDu.mp3"

    /** The size the media host reported for [PUDU_URL] on the day it was checked. */
    const val PUDU_BYTES = 34_626_981L

    /** True when this path should play Pudu rather than the bundled session music. */
    fun usesPudu(way: WayIn?): Boolean = way?.opensPractice == true

    /** Whether [url] is the one Pudu address this app will fetch. */
    fun isPuduUrl(url: String): Boolean =
        url == PUDU_URL && PracticeLinks.isPlayable(url) && PracticeLinks.isPresetHost(url)

    /**
     * Whether a finished download looks like the Pudu recording: an MP3 of about the listed size.
     * The exact byte count is accepted, and so is a nearby size if the host republishes the file.
     */
    fun looksLikePudu(byteCount: Long, header: ByteArray): Boolean {
        if (byteCount < MIN_PUDU_BYTES || byteCount > MAX_PUDU_BYTES) return false
        return looksLikeMp3(header)
    }

    fun looksLikeMp3(header: ByteArray): Boolean {
        if (header.size >= 3 &&
            header[0] == 'I'.code.toByte() &&
            header[1] == 'D'.code.toByte() &&
            header[2] == '3'.code.toByte()
        ) {
            return true
        }
        if (header.size >= 2) {
            val first = header[0].toInt() and 0xFF
            val second = header[1].toInt() and 0xFF
            return first == 0xFF && (second and 0xE0) == 0xE0
        }
        return false
    }

    private const val MIN_PUDU_BYTES = 20_000_000L
    private const val MAX_PUDU_BYTES = 50_000_000L
}
