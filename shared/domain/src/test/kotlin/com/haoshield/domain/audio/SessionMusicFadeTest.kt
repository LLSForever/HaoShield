package com.haoshield.domain.audio

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionMusicFadeTest {

    @Test
    fun `the fade lasts about a second and starts from the sitting volume`() {
        assertEquals(1_000L, SessionMusicFade.DURATION_MILLIS)
        assertTrue(SessionMusicFade.DURATION_MILLIS in 800L..1_200L)
        assertEquals(0.22f, SessionMusicFade.VOLUME)
        assertEquals(0.22f, SessionMusicFade.volumeAfter(0.22f, 0L))
        assertEquals(0f, SessionMusicFade.volumeAfter(0.22f, 1_000L))
        assertEquals(0f, SessionMusicFade.volumeAfter(0.22f, 4_000L))
    }

    @Test
    fun `halfway through the fade sits halfway down`() {
        assertEquals(0.11f, SessionMusicFade.volumeAfter(0.22f, 500L), 0.0001f)
    }

    @Test
    fun `a clock that has not started or a silent start stays put`() {
        assertEquals(0.22f, SessionMusicFade.volumeAfter(0.22f, -20L))
        assertEquals(0f, SessionMusicFade.volumeAfter(0f, 400L))
        assertEquals(0f, SessionMusicFade.volumeAfter(0.22f, 10L, durationMillis = 0L))
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `a finished fade reaches silence and asks to pause`() = runTest {
        val volumes = mutableListOf<Float>()
        var playing = true
        val finished = SessionMusicFader().fadeOut(
            startVolume = SessionMusicFade.VOLUME,
            setVolume = { volumes += it },
            isPlaying = { playing },
        )
        assertTrue(finished)
        assertEquals(0.22f, volumes.first())
        assertEquals(0f, volumes.last())
        assertTrue(volumes.zipWithNext().all { (a, b) -> b <= a })
        playing = false
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `a fade that finds the track already paused does nothing`() = runTest {
        val volumes = mutableListOf<Float>()
        val finished = SessionMusicFader().fadeOut(
            startVolume = SessionMusicFade.VOLUME,
            setVolume = { volumes += it },
            isPlaying = { false },
        )
        assertFalse(finished)
        assertTrue(volumes.isEmpty())
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `stopping mid-fade ends without asking to pause again`() = runTest {
        val volumes = mutableListOf<Float>()
        var playing = true
        val job = launch {
            SessionMusicFader().fadeOut(
                startVolume = SessionMusicFade.VOLUME,
                setVolume = { volumes += it },
                isPlaying = { playing },
            )
        }
        runCurrent()
        advanceTimeBy(200)
        playing = false
        job.join()
        assertTrue(volumes.isNotEmpty())
        assertTrue(volumes.last() > 0f)
        assertFalse(job.isCancelled)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `cancelling a fade leaves restoring the volume to the caller`() = runTest {
        val volumes = mutableListOf<Float>()
        val job = launch {
            SessionMusicFader().fadeOut(
                startVolume = SessionMusicFade.VOLUME,
                setVolume = { volumes += it },
                isPlaying = { true },
            )
        }
        runCurrent()
        advanceTimeBy(200)
        job.cancel()
        job.join()
        assertTrue(job.isCancelled)
        assertTrue(volumes.isNotEmpty())
        assertTrue(volumes.last() > 0f)
    }
}
