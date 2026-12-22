package com.haoshield.domain.audio

import com.haoshield.domain.model.WayIn
import com.haoshield.domain.practice.PracticeLinks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionMusicTest {

    @Test
    fun `only the practice path plays Pudu`() {
        assertTrue(SessionMusic.usesPudu(WayIn.PRACTISE))
        assertFalse(SessionMusic.usesPudu(WayIn.QUIET))
        assertFalse(SessionMusic.usesPudu(WayIn.LEARN))
        assertFalse(SessionMusic.usesPudu(null))
    }

    @Test
    fun `an existing install on the practice path plays Pudu`() {
        val way = WayIn.resolve(stored = null, hasSeenIntro = true)
        assertTrue(SessionMusic.usesPudu(way))
    }

    @Test
    fun `Pudu is fetched only from the official media host over https`() {
        assertTrue(SessionMusic.isPuduUrl(SessionMusic.PUDU_URL))
        assertTrue(PracticeLinks.isPresetHost(SessionMusic.PUDU_URL))
        assertEquals("media.falundafa.org", PracticeLinks.hostOf(SessionMusic.PUDU_URL))
        assertFalse(SessionMusic.isPuduUrl("http://media.falundafa.org/media1/media/dafa/music/128k/PuDu.mp3"))
        assertFalse(SessionMusic.isPuduUrl("https://example.org/PuDu.mp3"))
        assertFalse(SessionMusic.isPuduUrl("https://media.falundafa.org/media1/media/dafa/music/48k/PuDu.mp3"))
    }

    @Test
    fun `a kept copy has to look like the listed MP3`() {
        val id3 = byteArrayOf('I'.code.toByte(), 'D'.code.toByte(), '3'.code.toByte(), 0)
        val frame = byteArrayOf(0xFF.toByte(), 0xFB.toByte())
        assertTrue(SessionMusic.looksLikePudu(SessionMusic.PUDU_BYTES, id3))
        assertTrue(SessionMusic.looksLikePudu(33_000_000L, frame))
        assertFalse(SessionMusic.looksLikePudu(1_000L, id3))
        assertFalse(SessionMusic.looksLikePudu(SessionMusic.PUDU_BYTES, byteArrayOf(0, 1, 2)))
    }
}
