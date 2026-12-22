package io.github.snowgemm.catbrowser.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BrowserSiteInfoPolicyTest {
    private val secure =
        BrowserPageSecurity(
            isSecure = true,
            isException = false,
            activeMixedContentLoaded = false,
            passiveMixedContentLoaded = false,
        )

    @Test
    fun webHostDropsCredentialsPortAndPath() {
        assertEquals("example.com", BrowserSiteInfoPolicy.webHost("https://user:pw@Example.com:8443/a?b#c"))
        assertEquals("[2001:db8::1]", BrowserSiteInfoPolicy.webHost("http://[2001:db8::1]:80/"))
        assertEquals("bücher.example", BrowserSiteInfoPolicy.webHost("https://bücher.example./path"))
        assertNull(BrowserSiteInfoPolicy.webHost("about:blank"))
        assertNull(BrowserSiteInfoPolicy.webHost("moz-extension://abc/page.html"))
        assertNull(BrowserSiteInfoPolicy.webHost("data:text/html,x"))
    }

    @Test
    fun connectionNeverReportsPlainHttpOrProblemsAsSecure() {
        val url = "https://example.com/"
        assertEquals(SiteConnection.SECURE, BrowserSiteInfoPolicy.connection(url, secure, false))
        assertEquals(SiteConnection.CHECKING, BrowserSiteInfoPolicy.connection(url, null, false))
        assertEquals(
            SiteConnection.INSECURE,
            BrowserSiteInfoPolicy.connection("http://example.com/", secure, false),
        )
        assertEquals(
            SiteConnection.CERTIFICATE_EXCEPTION,
            BrowserSiteInfoPolicy.connection(url, secure.copy(isException = true), false),
        )
        assertEquals(
            SiteConnection.MIXED_CONTENT,
            BrowserSiteInfoPolicy.connection(url, secure.copy(passiveMixedContentLoaded = true), false),
        )
        assertEquals(SiteConnection.UNAVAILABLE, BrowserSiteInfoPolicy.connection(url, secure, true))
    }

    @Test
    fun wwwHostsAlsoClearTheirApexDomain() {
        assertEquals(listOf("www.example.com", "example.com"), BrowserSiteInfoPolicy.siteDataHosts("www.example.com"))
        assertEquals(listOf("news.example.com"), BrowserSiteInfoPolicy.siteDataHosts("news.example.com"))
        assertEquals(listOf("www.localhost"), BrowserSiteInfoPolicy.siteDataHosts("www.localhost"))
    }
}
