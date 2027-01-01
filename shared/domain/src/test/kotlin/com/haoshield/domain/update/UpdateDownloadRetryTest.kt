package com.haoshield.domain.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateDownloadRetryTest {

    private fun build(code: Long, size: Long, sha: String = "a".repeat(64)) =
        TestBuild(code, "1.0.0-build.$code", "abc", sha, size, null)

    @Test
    fun `a changed release is downloaded again`() {
        val decision = UpdateDownloadRetry.afterMismatch(
            attempted = build(120, 1_000),
            fresh = build(121, 2_000, "b".repeat(64)),
            alreadyRetried = false,
            releaseUpdatedAtMillis = 1_000,
            nowMillis = 2_000,
        )
        val again = decision as UpdateDownloadRetry.Decision.DownloadAgain
        assertEquals(121L, again.build.versionCode)
        assertEquals(UpdateDownloadRetry.RETRY_WAIT_MILLIS, again.waitMillis)
    }

    @Test
    fun `the same details again are a real mismatch`() {
        val same = build(121, 2_000)
        val decision = UpdateDownloadRetry.afterMismatch(
            attempted = same,
            fresh = same,
            alreadyRetried = false,
            releaseUpdatedAtMillis = null,
            nowMillis = 0,
        )
        assertTrue(decision is UpdateDownloadRetry.Decision.Stop)
    }

    @Test
    fun `a second mismatch stops`() {
        val decision = UpdateDownloadRetry.afterMismatch(
            attempted = build(120, 1_000),
            fresh = build(121, 2_000),
            alreadyRetried = true,
            releaseUpdatedAtMillis = null,
            nowMillis = 0,
        )
        assertEquals(
            UpdateDownloadRetry.STILL_MISMATCHED,
            (decision as UpdateDownloadRetry.Decision.Stop).message,
        )
    }

    @Test
    fun `an older release is retried without waiting`() {
        val now = 10L * 60 * 1000
        assertEquals(0L, UpdateDownloadRetry.waitMillis(now - 3L * 60 * 1000, now))
        assertEquals(UpdateDownloadRetry.RETRY_WAIT_MILLIS, UpdateDownloadRetry.waitMillis(null, now))
    }
}
