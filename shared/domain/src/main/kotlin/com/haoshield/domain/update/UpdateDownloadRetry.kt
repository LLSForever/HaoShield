package com.haoshield.domain.update

/**
 * What to do when a downloaded APK is larger than `build-info.txt` said, or its hash
 * does not match. The release may have been replaced after the phone last read it.
 */
object UpdateDownloadRetry {
    const val RECENT_RELEASE_MILLIS: Long = 2L * 60 * 1000
    const val RETRY_WAIT_MILLIS: Long = 3_000
    const val CHECKING_AGAIN = "A newer build just came out. Checking again…"
    const val STILL_MISMATCHED = "The download still doesn't match the release. Look again in a moment."

    fun sameRelease(left: TestBuild, right: TestBuild): Boolean =
        left.versionCode == right.versionCode &&
            left.sha256 == right.sha256 &&
            left.sizeBytes == right.sizeBytes

    /**
     * One automatic retry, and only when the fresh build details differ from the ones
     * the download just failed against. A second mismatch, or the same details again,
     * is a real failure.
     */
    fun afterMismatch(
        attempted: TestBuild,
        fresh: TestBuild?,
        alreadyRetried: Boolean,
        releaseUpdatedAtMillis: Long?,
        nowMillis: Long,
    ): Decision {
        if (alreadyRetried || fresh == null || sameRelease(attempted, fresh)) {
            return Decision.Stop(STILL_MISMATCHED)
        }
        return Decision.DownloadAgain(
            build = fresh,
            waitMillis = waitMillis(releaseUpdatedAtMillis, nowMillis),
        )
    }

    /** A release replaced in the last couple of minutes may still be settling. */
    fun waitMillis(releaseUpdatedAtMillis: Long?, nowMillis: Long): Long {
        if (releaseUpdatedAtMillis == null) return RETRY_WAIT_MILLIS
        val age = nowMillis - releaseUpdatedAtMillis
        return if (age in 0..RECENT_RELEASE_MILLIS) RETRY_WAIT_MILLIS else 0L
    }

    sealed interface Decision {
        data class DownloadAgain(val build: TestBuild, val waitMillis: Long) : Decision
        data class Stop(val message: String) : Decision
    }
}
