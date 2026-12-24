package io.github.snowgemm.catbrowser.browser

import java.util.Locale

/** The translation state GeckoView reports for one page. */
internal data class PageTranslation(
    val detectedLanguage: String? = null,
    val translatedTo: String? = null,
)

internal object BrowserTranslationPolicy {
    /** Languages match on their primary subtag, as Firefox Translations treats them. */
    fun sameLanguage(
        first: String,
        second: String,
    ): Boolean = primarySubtag(first) == primarySubtag(second)

    /** The supported code for a language tag such as `vi-VN`, or null. */
    fun supportedCode(
        tag: String?,
        supported: List<String>,
    ): String? {
        if (tag.isNullOrBlank()) return null
        return supported.firstOrNull { it.equals(tag, ignoreCase = true) }
            ?: supported.firstOrNull { sameLanguage(it, tag) }
    }

    /** The first preferred language the page is not already written in; Vietnamese, then English. */
    fun defaultTarget(
        preferred: List<String>,
        source: String?,
        supported: List<String>,
    ): String? =
        (preferred + listOf("vi", "en"))
            .asSequence()
            .mapNotNull { supportedCode(it, supported) }
            .firstOrNull { source == null || !sameLanguage(it, source) }

    fun canTranslate(
        source: String?,
        target: String?,
    ): Boolean = source != null && target != null && !sameLanguage(source, target)

    /** Formatted by hand so the Vietnamese decimal comma does not depend on installed locale data. */
    fun downloadSizeLabel(bytes: Long): String {
        val tenths = (bytes + BYTES_PER_TENTH_MEGABYTE / 2) / BYTES_PER_TENTH_MEGABYTE
        return "${tenths / 10},${tenths % 10} MB"
    }

    private fun primarySubtag(tag: String): String = tag.substringBefore('-').lowercase(Locale.ROOT)

    private const val BYTES_PER_TENTH_MEGABYTE = 100_000L
}
