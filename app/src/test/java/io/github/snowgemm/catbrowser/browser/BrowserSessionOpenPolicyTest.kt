package io.github.snowgemm.catbrowser.browser

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowserSessionOpenPolicyTest {
    @Test
    fun openSessionIsKept() {
        assertTrue(BrowserSessionOpenPolicy.isUsable(isOpen = true, awaitsGeckoViewOpen = false))
    }

    @Test
    fun sessionRequestedByGeckoViewIsKeptUntilItOpensIt() {
        assertTrue(BrowserSessionOpenPolicy.isUsable(isOpen = false, awaitsGeckoViewOpen = true))
    }

    @Test
    fun closedOrMissingSessionIsReplaced() {
        assertFalse(BrowserSessionOpenPolicy.isUsable(isOpen = false, awaitsGeckoViewOpen = false))
        assertFalse(BrowserSessionOpenPolicy.isUsable(isOpen = null, awaitsGeckoViewOpen = true))
    }
}
