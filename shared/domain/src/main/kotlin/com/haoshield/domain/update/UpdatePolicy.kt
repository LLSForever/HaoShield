package com.haoshield.domain.update

/**
 * When the app looks for a newer test build, and when it says so.
 *
 * Quiet by design: at most one look every few hours, only when the app is opened, and a build
 * set aside with "Not now" is never offered on Home again. Settings still lists it.
 */
object UpdatePolicy {

    /** Opening the app more often than this doesn't look again. */
    const val CHECK_EVERY_MILLIS: Long = 6L * 60 * 60 * 1000

    fun isDue(nowMillis: Long, lastCheckedMillis: Long?): Boolean =
        lastCheckedMillis == null ||
            nowMillis - lastCheckedMillis >= CHECK_EVERY_MILLIS ||
            // The clock went backwards (travel, a manual change): don't wait days to look.
            nowMillis < lastCheckedMillis

    fun isNewer(installedVersionCode: Long, published: TestBuild): Boolean =
        published.versionCode > installedVersionCode

    /** Whether Home shows its one quiet line for this build. */
    fun offerOnHome(
        installedVersionCode: Long,
        published: TestBuild,
        setAsideVersionCode: Long?,
    ): Boolean =
        isNewer(installedVersionCode, published) &&
            (setAsideVersionCode == null || published.versionCode > setAsideVersionCode)

    /**
     * Whether a build signed by [publishedSigner] can install over one signed by [installedSigners].
     * Unknown on either side means "try": Android has the last word and says why if it refuses.
     */
    fun sameSigner(installedSigners: Set<String>, publishedSigner: String?): Boolean =
        publishedSigner == null || installedSigners.isEmpty() ||
            TestBuild.normaliseDigest(publishedSigner) in installedSigners.map(TestBuild::normaliseDigest)
}
