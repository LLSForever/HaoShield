package com.haoshield.domain.update

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdatePolicyTest {

    private fun build(code: Long, signer: String? = null) =
        TestBuild(code, "1.0.0-build.$code", "abc", "a".repeat(64), 10, signer)

    @Test
    fun `looks on first open and then every six hours`() {
        val hour = 60L * 60 * 1000
        assertTrue(UpdatePolicy.isDue(nowMillis = 1_000, lastCheckedMillis = null))
        assertFalse(UpdatePolicy.isDue(nowMillis = 5 * hour, lastCheckedMillis = 0))
        assertTrue(UpdatePolicy.isDue(nowMillis = 6 * hour, lastCheckedMillis = 0))
    }

    @Test
    fun `a clock set backwards looks again`() {
        assertTrue(UpdatePolicy.isDue(nowMillis = 100, lastCheckedMillis = 10_000))
    }

    @Test
    fun `only a higher build number is newer`() {
        assertTrue(UpdatePolicy.isNewer(49, build(52)))
        assertFalse(UpdatePolicy.isNewer(52, build(52)))
        assertFalse(UpdatePolicy.isNewer(60, build(52)))
    }

    @Test
    fun `not now sets aside that build but not a later one`() {
        assertTrue(UpdatePolicy.offerOnHome(49, build(52), setAsideVersionCode = null))
        assertFalse(UpdatePolicy.offerOnHome(49, build(52), setAsideVersionCode = 52))
        assertTrue(UpdatePolicy.offerOnHome(49, build(55), setAsideVersionCode = 52))
        assertFalse(UpdatePolicy.offerOnHome(55, build(55), setAsideVersionCode = null))
    }

    @Test
    fun `signer comparison ignores colons and case, and unknown means try`() {
        val installed = setOf("800fa6060cf31a8c")
        assertTrue(UpdatePolicy.sameSigner(installed, "80:0F:A6:06:0C:F3:1A:8C"))
        assertFalse(UpdatePolicy.sameSigner(installed, "11:22"))
        assertTrue(UpdatePolicy.sameSigner(installed, null))
        assertTrue(UpdatePolicy.sameSigner(emptySet(), "11:22"))
    }
}
