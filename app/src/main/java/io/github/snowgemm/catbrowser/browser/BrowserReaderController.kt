package io.github.snowgemm.catbrowser.browser

import android.annotation.SuppressLint
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.mozilla.geckoview.ExperimentalGeckoViewApi
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.PageExtractionController

internal data class ReaderState(
    val tabId: String,
    val url: String,
    val title: String,
    val isLoading: Boolean = true,
    val paragraphs: List<String> = emptyList(),
    val message: String? = null,
)

/**
 * Reader mode backed by GeckoView's page extractor, which applies Firefox's reader parsing
 * on the device. Extracted text is held in memory only, including for private tabs.
 */
@OptIn(ExperimentalGeckoViewApi::class)
internal class BrowserReaderController(
    private val preferences: SharedPreferences,
) {
    var state by mutableStateOf<ReaderState?>(null)
        private set
    var fontSize by mutableIntStateOf(
        BrowserReaderPolicy.normalizeFontSize(
            preferences.getInt(KEY_FONT_SIZE, BrowserReaderPolicy.DEFAULT_FONT_SIZE),
        ),
    )
        private set
    var lineSpacing by mutableFloatStateOf(
        BrowserReaderPolicy.normalizeLineSpacing(
            preferences.getFloat(KEY_LINE_SPACING, BrowserReaderPolicy.DEFAULT_LINE_SPACING),
        ),
    )
        private set
    private var generation = 0

    fun open(tab: BrowserTab) {
        val session = tab.session?.takeIf { it.isOpen } ?: return
        val request = ++generation
        state = ReaderState(tabId = tab.id, url = tab.url, title = tab.title)
        extract(session).accept(
            { text -> finish(request, tab, session, text) },
            { fail(request, "Không thể đọc nội dung của trang này.") },
        )
    }

    fun close() {
        generation++
        state = null
    }

    fun changeFontSize(step: Int) {
        fontSize = BrowserReaderPolicy.fontSizeStep(fontSize, step)
        preferences.edit().putInt(KEY_FONT_SIZE, fontSize).apply()
    }

    fun cycleLineSpacing() {
        lineSpacing = BrowserReaderPolicy.nextLineSpacing(lineSpacing)
        preferences.edit().putFloat(KEY_LINE_SPACING, lineSpacing).apply()
    }

    /**
     * The article text, or null when the page has no readable article.
     *
     * The suppression is for a lint false positive: its opt-in detector does not honor
     * `@OptIn(markerClass = ...)` for usages in this function, even though the compiler
     * accepts the class-level opt-in above.
     */
    @SuppressLint("UnsafeOptInUsageError")
    @OptIn(ExperimentalGeckoViewApi::class)
    private fun extract(session: GeckoSession): GeckoResult<String> {
        val extractor = session.sessionPageExtractor
        return extractor.pageMetadata.then { metadata: PageExtractionController.PageMetadata? ->
            if (metadata?.isReaderable == true) {
                extractor.getPageContent(PageExtractionController.ContentParams(true, true))
            } else {
                GeckoResult.fromValue<String>(null)
            }
        }
    }

    private fun finish(
        request: Int,
        tab: BrowserTab,
        session: GeckoSession,
        text: String?,
    ) {
        val current = state?.takeIf { request == generation } ?: return
        // A navigation while extracting would otherwise show the previous page's text.
        if (tab.session !== session || tab.url != current.url) return close()
        val paragraphs = BrowserReaderPolicy.paragraphs(text.orEmpty(), current.title)
        if (paragraphs.isEmpty()) {
            fail(request, "Trang này không có bài viết phù hợp với chế độ đọc.")
        } else {
            state = current.copy(isLoading = false, paragraphs = paragraphs)
        }
    }

    private fun fail(
        request: Int,
        message: String,
    ) {
        if (request != generation) return
        state = state?.copy(isLoading = false, message = message)
    }

    private companion object {
        const val KEY_FONT_SIZE = "reader_font_size"
        const val KEY_LINE_SPACING = "reader_line_spacing"
    }
}
