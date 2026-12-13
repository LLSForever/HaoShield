package com.haoshield.domain.websites

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WebsiteHostsTest {

    @Test
    fun `the forms browsers show all come down to the host`() {
        assertEquals("instagram.com", WebsiteHosts.fromAddress("instagram.com"))
        assertEquals("www.instagram.com", WebsiteHosts.fromAddress("https://www.instagram.com/p/abc?x=1"))
        assertEquals("m.facebook.com", WebsiteHosts.fromAddress("m.facebook.com/home.php"))
        assertEquals("reddit.com", WebsiteHosts.fromAddress("  HTTP://Reddit.com:443/r/x#top "))
        assertEquals("x.com", WebsiteHosts.fromAddress("x.com."))
    }

    @Test
    fun `searches, titles and other schemes are not sites`() {
        assertNull(WebsiteHosts.fromAddress(null))
        assertNull(WebsiteHosts.fromAddress(""))
        assertNull(WebsiteHosts.fromAddress("cat videos"))
        assertNull(WebsiteHosts.fromAddress("Search or type URL"))
        assertNull(WebsiteHosts.fromAddress("instagram"))
        assertNull(WebsiteHosts.fromAddress("3.5"))
        assertNull(WebsiteHosts.fromAddress("192.168.1.1"))
        assertNull(WebsiteHosts.fromAddress("chrome://newtab"))
        assertNull(WebsiteHosts.fromAddress("about:blank"))
        assertNull(WebsiteHosts.fromAddress("bad_host.com"))
    }

    @Test
    fun `typed entries keep their bare host without www`() {
        assertEquals("facebook.com", WebsiteHosts.normaliseEntry("https://www.facebook.com/"))
        assertEquals("news.ycombinator.com", WebsiteHosts.normaliseEntry("news.ycombinator.com"))
        assertNull(WebsiteHosts.normaliseEntry("not a site"))
    }

    @Test
    fun `a listed site covers its subdomains and nothing that merely ends the same`() {
        assertTrue(WebsiteHosts.matches("facebook.com", "facebook.com"))
        assertTrue(WebsiteHosts.matches("m.facebook.com", "facebook.com"))
        assertFalse(WebsiteHosts.matches("notfacebook.com", "facebook.com"))
        assertFalse(WebsiteHosts.matches("facebook.com.evil.net", "facebook.com"))
        assertEquals(
            "pinterest.com.au",
            WebsiteHosts.matchingEntry("www.pinterest.com.au", setOf("com.au", "pinterest.com.au")),
        )
        assertNull(WebsiteHosts.matchingEntry("example.org", WebsitePresets.defaultHosts))
    }

    @Test
    fun `every preset host is already in kept form`() {
        WebsitePresets.groups.flatMap { it.hosts }.forEach { host ->
            assertEquals(host, WebsiteHosts.normaliseEntry(host))
        }
    }
}
