package io.github.snowgemm.catbrowser.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowserExternalLinkPolicyTest {
    private val link = "https://example.com/from-another-app"

    @Test
    fun freshLaunchOpensIntentLink() {
        assertEquals(
            link,
            BrowserExternalLinkPolicy.urlForActivityStart(
                intentUrl = link,
                isRecreation = false,
                unopenedUrl = null,
                launchedFromHistory = false,
            ),
        )
    }

    @Test
    fun recreationDoesNotReloadLaunchLink() {
        assertNull(
            BrowserExternalLinkPolicy.urlForActivityStart(
                intentUrl = link,
                isRecreation = true,
                unopenedUrl = null,
                launchedFromHistory = false,
            ),
        )
    }

    @Test
    fun recreationKeepsLinkThatWasNeverOpened() {
        assertEquals(
            link,
            BrowserExternalLinkPolicy.urlForActivityStart(
                intentUrl = "https://example.com/older",
                isRecreation = true,
                unopenedUrl = link,
                launchedFromHistory = false,
            ),
        )
    }

    @Test
    fun reopeningFromRecentsDoesNotReplayOldLink() {
        assertNull(
            BrowserExternalLinkPolicy.urlForActivityStart(
                intentUrl = link,
                isRecreation = false,
                unopenedUrl = null,
                launchedFromHistory = true,
            ),
        )
    }

    @Test
    fun externalLinkKeepsCurrentPageAndPrivateTab() {
        assertTrue(
            BrowserExternalLinkPolicy.opensInNewTab(
                activeTabIsPrivate = false,
                activeTabIsBlankStartPage = false,
                canCreateTab = true,
            ),
        )
        assertTrue(
            BrowserExternalLinkPolicy.opensInNewTab(
                activeTabIsPrivate = true,
                activeTabIsBlankStartPage = true,
                canCreateTab = true,
            ),
        )
    }

    @Test
    fun externalLinkReusesEmptyStartPageOrRespectsTabLimit() {
        assertFalse(
            BrowserExternalLinkPolicy.opensInNewTab(
                activeTabIsPrivate = false,
                activeTabIsBlankStartPage = true,
                canCreateTab = true,
            ),
        )
        assertFalse(
            BrowserExternalLinkPolicy.opensInNewTab(
                activeTabIsPrivate = false,
                activeTabIsBlankStartPage = false,
                canCreateTab = false,
            ),
        )
    }
}
