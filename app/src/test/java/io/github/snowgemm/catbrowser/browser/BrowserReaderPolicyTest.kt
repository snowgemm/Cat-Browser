package io.github.snowgemm.catbrowser.browser

import org.junit.Assert.assertEquals
import org.junit.Test

class BrowserReaderPolicyTest {
    @Test
    fun keepsParagraphsAndDropsARepeatedTitle() {
        assertEquals(
            listOf("Đoạn một.", "Đoạn hai."),
            BrowserReaderPolicy.paragraphs("Tiêu đề\n  Đoạn một.  \n\nĐoạn hai.\n", "Tiêu đề "),
        )
        assertEquals(listOf("Chỉ có nội dung."), BrowserReaderPolicy.paragraphs("Chỉ có nội dung.", "Khác"))
        assertEquals(emptyList<String>(), BrowserReaderPolicy.paragraphs(" \n ", "x"))
    }

    @Test
    fun fontSizeStaysWithinTheOfferedSizes() {
        assertEquals(22, BrowserReaderPolicy.fontSizeStep(19, 1))
        assertEquals(26, BrowserReaderPolicy.fontSizeStep(26, 1))
        assertEquals(15, BrowserReaderPolicy.fontSizeStep(15, -1))
        assertEquals(BrowserReaderPolicy.DEFAULT_FONT_SIZE, BrowserReaderPolicy.normalizeFontSize(100))
    }

    @Test
    fun lineSpacingCyclesThroughEveryOption() {
        val visited =
            generateSequence(BrowserReaderPolicy.DEFAULT_LINE_SPACING, BrowserReaderPolicy::nextLineSpacing)
                .take(BrowserReaderPolicy.LINE_SPACINGS.size)
                .toList()
        assertEquals(BrowserReaderPolicy.LINE_SPACINGS.toSet(), visited.toSet())
    }
}
