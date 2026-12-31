package com.haoshield.domain.blocking

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SoftBlockPolicyTest {

    @Test
    fun `the switch is off by default in the decision, and off changes nothing`() {
        assertFalse(SoftBlockPolicy.shouldSoftBlockApp(openSocial().copy(enabled = false)))
        assertFalse(
            SoftBlockPolicy.shouldSoftBlockSite(
                enabled = false,
                sessionActive = false,
                host = "instagram.com",
                socialHosts = SOCIAL_HOSTS,
                passActive = false,
            ),
        )
    }

    @Test
    fun `with the switch on and no session, a chosen social app rests`() {
        assertTrue(SoftBlockPolicy.shouldSoftBlockApp(openSocial()))
    }

    @Test
    fun `during a session the soft block stays out of the way`() {
        assertFalse(SoftBlockPolicy.shouldSoftBlockApp(openSocial().copy(sessionActive = true)))
        assertFalse(
            SoftBlockPolicy.shouldSoftBlockSite(
                enabled = true,
                sessionActive = true,
                host = "www.instagram.com",
                socialHosts = SOCIAL_HOSTS,
                passActive = false,
            ),
        )
    }

    @Test
    fun `a written intention opens the app for the allowance window`() {
        val now = 1_000_000L
        val until = now + SoftBlockPolicy.windowMillis
        assertFalse(
            SoftBlockPolicy.shouldSoftBlockApp(
                openSocial().copy(nowMillis = now, allowanceExpiresAtMillis = until),
            ),
        )
        assertTrue(
            SoftBlockPolicy.shouldSoftBlockApp(
                openSocial().copy(nowMillis = until, allowanceExpiresAtMillis = until),
            ),
        )
        assertEquals(15L, SoftBlockPolicy.windowMinutes)
    }

    @Test
    fun `a site pass keeps a social site open`() {
        assertFalse(
            SoftBlockPolicy.shouldSoftBlockSite(
                enabled = true,
                sessionActive = false,
                host = "instagram.com",
                socialHosts = SOCIAL_HOSTS,
                passActive = true,
            ),
        )
        assertTrue(
            SoftBlockPolicy.shouldSoftBlockSite(
                enabled = true,
                sessionActive = false,
                host = "m.instagram.com",
                socialHosts = SOCIAL_HOSTS,
                passActive = false,
            ),
        )
    }

    @Test
    fun `guardrail apps are never softly blocked`() {
        val guardrails = listOf(
            OWN_PACKAGE,
            "com.android.systemui",
            "android",
            "com.android.settings",
            "com.android.phone",
            "com.google.android.dialer",
            "com.android.emergency",
            "com.android.permissioncontroller",
            "com.google.android.permissioncontroller",
            "com.google.android.inputmethod.latin",
            "com.oem.phoneapp",
        )
        guardrails.forEach { packageName ->
            assertFalse(
                packageName,
                SoftBlockPolicy.shouldSoftBlockApp(
                    openSocial().copy(
                        packageName = packageName,
                        socialPackages = SOCIAL_PACKAGES + packageName,
                        defaultDialerPackage = "com.oem.phoneapp",
                        inputMethodPackage = "com.google.android.inputmethod.latin",
                    ),
                ),
            )
        }
    }

    @Test
    fun `the lock screen and a dark display are never covered`() {
        assertFalse(SoftBlockPolicy.shouldSoftBlockApp(openSocial().copy(keyguardLocked = true)))
        assertFalse(SoftBlockPolicy.shouldSoftBlockApp(openSocial().copy(screenInteractive = false)))
    }

    @Test
    fun `video and custom apps stay session-only`() {
        assertFalse(
            SoftBlockPolicy.shouldSoftBlockApp(
                openSocial().copy(packageName = "com.google.android.youtube"),
            ),
        )
        assertFalse(
            SoftBlockPolicy.shouldSoftBlockApp(
                openSocial().copy(packageName = "com.example.custom"),
            ),
        )
    }

    @Test
    fun `the social lists follow what is still chosen`() {
        assertEquals(
            setOf("com.instagram.android"),
            SoftBlockPolicy.socialPackages(
                blockedPackages = setOf("com.instagram.android", "com.google.android.youtube"),
                socialPresetPackages = SOCIAL_PACKAGES,
            ),
        )
        assertEquals(
            setOf("instagram.com"),
            SoftBlockPolicy.socialHosts(setOf("instagram.com", "youtube.com", "news.example.com")),
        )
    }

    private fun openSocial() = SoftBlockAppState(
        enabled = true,
        sessionActive = false,
        packageName = INSTAGRAM,
        ownPackage = OWN_PACKAGE,
        socialPackages = SOCIAL_PACKAGES,
        nowMillis = 0L,
    )

    private companion object {
        const val OWN_PACKAGE = "com.haoshield"
        const val INSTAGRAM = "com.instagram.android"
        val SOCIAL_PACKAGES = setOf(
            "com.instagram.android",
            "com.zhiliaoapp.musically",
            "com.facebook.katana",
        )
        val SOCIAL_HOSTS = setOf("instagram.com", "facebook.com")
    }
}
