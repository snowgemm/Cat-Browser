package io.github.snowgemm.catbrowser.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowserTranslationPolicyTest {
    private val supported = listOf("en", "fr", "vi", "zh-Hans")

    @Test
    fun matchesRegionalTagsToSupportedCodes() {
        assertEquals("vi", BrowserTranslationPolicy.supportedCode("vi-VN", supported))
        assertEquals("zh-Hans", BrowserTranslationPolicy.supportedCode("zh-CN", supported))
        assertEquals("zh-Hans", BrowserTranslationPolicy.supportedCode("ZH-hans", supported))
        assertNull(BrowserTranslationPolicy.supportedCode("de", supported))
        assertNull(BrowserTranslationPolicy.supportedCode(null, supported))
    }

    @Test
    fun defaultTargetIsAPreferredLanguageOtherThanThePageLanguage() {
        assertEquals("fr", BrowserTranslationPolicy.defaultTarget(listOf("de", "fr-FR"), "en", supported))
        assertEquals("vi", BrowserTranslationPolicy.defaultTarget(listOf("en-US"), "en", supported))
        assertEquals("en", BrowserTranslationPolicy.defaultTarget(listOf("vi"), "vi", supported))
        assertEquals("vi", BrowserTranslationPolicy.defaultTarget(emptyList(), null, supported))
    }

    @Test
    fun onlyTranslatesBetweenDifferentLanguages() {
        assertTrue(BrowserTranslationPolicy.canTranslate("fr", "vi"))
        assertFalse(BrowserTranslationPolicy.canTranslate("en", "en-GB"))
        assertFalse(BrowserTranslationPolicy.canTranslate(null, "vi"))
    }

    @Test
    fun formatsDownloadSizesForVietnameseReaders() {
        assertEquals("17,3 MB", BrowserTranslationPolicy.downloadSizeLabel(17_290_000))
    }
}
