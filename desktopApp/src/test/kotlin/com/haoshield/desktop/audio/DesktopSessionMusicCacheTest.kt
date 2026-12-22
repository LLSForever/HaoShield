package com.haoshield.desktop.audio

import com.haoshield.domain.audio.SessionMusic
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class DesktopSessionMusicCacheTest {

    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `an empty folder is not a kept copy`() {
        val cache = DesktopSessionMusicCache(folder.root)
        assertFalse(cache.isPuduKept())
    }

    @Test
    fun `a complete MP3 of the listed size is kept`() {
        val cache = DesktopSessionMusicCache(folder.root)
        val file = cache.puduFile()
        file.parentFile.mkdirs()
        writeMp3(file, 21_000_000)
        assertTrue(cache.isPuduKept())
    }

    @Test
    fun `a scrap of a file is not treated as Pudu`() {
        val cache = DesktopSessionMusicCache(folder.root)
        val file = cache.puduFile()
        file.parentFile.mkdirs()
        file.writeBytes(byteArrayOf('I'.code.toByte(), 'D'.code.toByte(), '3'.code.toByte()))
        assertFalse(cache.isPuduKept())
    }

    private fun writeMp3(file: File, size: Int) {
        file.outputStream().use { output ->
            output.write(byteArrayOf('I'.code.toByte(), 'D'.code.toByte(), '3'.code.toByte()))
            val rest = ByteArray(size - 3)
            output.write(rest)
        }
    }
}
