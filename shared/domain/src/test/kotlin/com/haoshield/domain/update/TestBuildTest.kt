package com.haoshield.domain.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TestBuildTest {

    private val sha = "a".repeat(64)
    private val signer = "80:0F:A6:06:0C:F3:1A:8C:FA:70:01:71:4A:ED:0E:26:29:FE:45:E4:93:FF:B8:F1:12:43:44:7B:2F:78:86:39"

    private fun info(vararg extra: String) = (
        listOf("versionCode=52", "versionName=1.0.0-build.52", "commit=abc1234", "sha256=$sha", "size=1234") +
            extra
        ).joinToString("\n")

    @Test
    fun `reads a full build-info file`() {
        val build = TestBuild.parse(info("signer=$signer"))!!
        assertEquals(52L, build.versionCode)
        assertEquals("1.0.0-build.52", build.versionName)
        assertEquals("abc1234", build.commit)
        assertEquals(sha, build.sha256)
        assertEquals(1234L, build.sizeBytes)
        assertEquals("800fa6060cf31a8cfa7001714aed0e2629fe45e493ffb8f11243447b2f788639", build.signerSha256)
    }

    @Test
    fun `blank lines, comments, spaces and unknown keys are ignored`() {
        val build = TestBuild.parse("# made by CI\n\n versionCode = 7 \nnewKey=x\nsha256=$sha\nsize=9\n")!!
        assertEquals(7L, build.versionCode)
        assertEquals("build 7", build.versionName)
        assertNull(build.signerSha256)
    }

    @Test
    fun `a missing or malformed required line gives nothing`() {
        assertNull(TestBuild.parse(""))
        assertNull(TestBuild.parse("versionCode=x\nsha256=$sha\nsize=1"))
        assertNull(TestBuild.parse("versionCode=3\nsha256=nothex\nsize=1"))
        assertNull(TestBuild.parse("versionCode=3\nsha256=$sha"))
        assertNull(TestBuild.parse("versionCode=0\nsha256=$sha\nsize=1"))
        assertNull(TestBuild.parse("<html>Not Found</html>"))
    }

    @Test
    fun `an unreadable signer is dropped, not fatal`() {
        val build = TestBuild.parse(info("signer="))!!
        assertNull(build.signerSha256)
    }

    @Test
    fun `upper-case hashes are accepted`() {
        val build = TestBuild.parse("versionCode=3\nsha256=${"A".repeat(64)}\nsize=1")!!
        assertEquals(sha, build.sha256)
        assertTrue(build.sha256.all { !it.isUpperCase() })
        assertFalse(build.sha256.isEmpty())
    }
}
