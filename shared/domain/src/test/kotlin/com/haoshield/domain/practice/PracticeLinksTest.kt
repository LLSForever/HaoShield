package com.haoshield.domain.practice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PracticeLinksTest {

    private val preset = "https://media.falundafa.org/media1/media/dafa/exercise/320k/exercise_01.mp3"

    @Test
    fun `only plain https addresses can be played`() {
        assertTrue(PracticeLinks.isPlayable("https://example.org/guide.mp3"))
        assertTrue(PracticeLinks.isPlayable("https://example.org:443/guide.mp3"))
        assertFalse(PracticeLinks.isPlayable("http://example.org/guide.mp3"))
        assertFalse(PracticeLinks.isPlayable("https://me:secret@example.org/guide.mp3"))
        assertFalse(PracticeLinks.isPlayable("https://example.org:8443/guide.mp3"))
        assertFalse(PracticeLinks.isPlayable("file:///sdcard/guide.mp3"))
        assertFalse(PracticeLinks.isPlayable("not a link"))
    }

    @Test
    fun `a preset link may not be redirected off the practice's site`() {
        assertTrue(PracticeLinks.mayFollow(preset, preset))
        assertTrue(PracticeLinks.mayFollow(preset, "https://MEDIA.falundafa.org/other.mp3"))
        assertFalse(PracticeLinks.mayFollow(preset, "https://elsewhere.example/exercise_01.mp3"))
        assertFalse(PracticeLinks.mayFollow(preset, "http://media.falundafa.org/exercise_01.mp3"))
    }

    @Test
    fun `a person's own link may move between https hosts but never to plain http`() {
        val own = "https://share.example/guide"
        assertTrue(PracticeLinks.mayFollow(own, "https://cdn.example/guide.mp3"))
        assertFalse(PracticeLinks.mayFollow(own, "http://cdn.example/guide.mp3"))
    }

    @Test
    fun `the host shown beside a link`() {
        assertEquals("media.falundafa.org", PracticeLinks.hostOf(preset))
        assertEquals(null, PracticeLinks.hostOf("http://example.org"))
    }
}
