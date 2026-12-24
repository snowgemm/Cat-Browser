package io.github.snowgemm.catbrowser.browser

internal object BrowserReaderPolicy {
    val FONT_SIZES = listOf(15, 17, 19, 22, 26)
    val LINE_SPACINGS = listOf(1.35f, 1.6f, 1.9f)
    const val DEFAULT_FONT_SIZE = 19
    const val DEFAULT_LINE_SPACING = 1.6f

    /**
     * Splits extracted plain text into paragraphs. The extractor keeps paragraph breaks as
     * line breaks and may repeat the title, which the reader view already shows.
     */
    fun paragraphs(
        text: String,
        title: String,
    ): List<String> =
        text
            .lineSequence()
            .map(String::trim)
            .filter(String::isNotEmpty)
            .toList()
            .let { lines -> if (lines.firstOrNull() == title.trim()) lines.drop(1) else lines }

    fun fontSizeStep(
        current: Int,
        step: Int,
    ): Int {
        val index = FONT_SIZES.indexOf(normalizeFontSize(current))
        return FONT_SIZES[(index + step).coerceIn(0, FONT_SIZES.lastIndex)]
    }

    fun nextLineSpacing(current: Float): Float {
        val index = LINE_SPACINGS.indexOf(normalizeLineSpacing(current))
        return LINE_SPACINGS[(index + 1) % LINE_SPACINGS.size]
    }

    fun normalizeFontSize(value: Int): Int = if (value in FONT_SIZES) value else DEFAULT_FONT_SIZE

    fun normalizeLineSpacing(value: Float): Float = if (value in LINE_SPACINGS) value else DEFAULT_LINE_SPACING
}
