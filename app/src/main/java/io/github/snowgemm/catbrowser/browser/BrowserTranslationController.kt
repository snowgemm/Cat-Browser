package io.github.snowgemm.catbrowser.browser

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.TranslationsController.Language
import org.mozilla.geckoview.TranslationsController.RuntimeTranslation
import org.mozilla.geckoview.TranslationsController.SessionTranslation

internal data class TranslationLanguage(
    val code: String,
    val name: String,
)

internal data class TranslationSheetState(
    val tabId: String,
    val isLoading: Boolean = true,
    val sources: List<TranslationLanguage> = emptyList(),
    val targets: List<TranslationLanguage> = emptyList(),
    val source: String? = null,
    val target: String? = null,
    val downloadBytes: Long? = null,
    val isTranslating: Boolean = false,
    val message: String? = null,
)

/**
 * User-triggered page translation with Firefox Translations, which runs on the device.
 * Language data is only downloaded after the size has been shown and the user confirms.
 */
internal class BrowserTranslationController {
    var state by mutableStateOf<TranslationSheetState?>(null)
        private set
    private var generation = 0

    fun open(tab: BrowserTab) {
        if (tab.session?.isOpen != true) return
        val request = ++generation
        state = TranslationSheetState(tabId = tab.id)
        RuntimeTranslation.isTranslationsEngineSupported().accept(
            { supported ->
                if (supported == true) {
                    loadLanguages(request, tab)
                } else {
                    fail(request, "Thiết bị này không hỗ trợ dịch trang.")
                }
            },
            { fail(request, "Không thể khởi động tính năng dịch.") },
        )
    }

    fun close() {
        generation++
        state = null
    }

    fun selectSource(code: String) = select(source = code, target = state?.target)

    fun selectTarget(code: String) = select(source = state?.source, target = code)

    fun translate(tab: BrowserTab) {
        val current = state?.takeIf { it.tabId == tab.id && !it.isTranslating } ?: return
        val source = current.source ?: return
        val target = current.target ?: return
        val downloadBytes = current.downloadBytes ?: return
        val translation = tab.session?.takeIf { it.isOpen }?.sessionTranslation ?: return
        if (!BrowserTranslationPolicy.canTranslate(source, target)) return

        val request = generation
        state = current.copy(isTranslating = true, message = null)
        // Downloading is only allowed when the size was shown on the confirm button.
        val options =
            SessionTranslation.TranslationOptions
                .Builder()
                .downloadModel(downloadBytes > 0)
                .build()
        translation.translate(source, target, options).accept(
            {},
            { fail(request, "Không dịch được trang này.") },
        )
    }

    fun restoreOriginal(tab: BrowserTab) {
        tab.session
            ?.takeIf { it.isOpen }
            ?.sessionTranslation
            ?.restoreOriginalPage()
    }

    fun attach(
        tab: BrowserTab,
        session: GeckoSession,
    ) {
        session.translationsSessionDelegate =
            object : SessionTranslation.Delegate {
                override fun onTranslationStateChange(
                    session: GeckoSession,
                    translationState: SessionTranslation.TranslationState?,
                ) {
                    if (tab.session !== session) return
                    update(tab, translationState)
                }
            }
    }

    private fun update(
        tab: BrowserTab,
        translation: SessionTranslation.TranslationState?,
    ) {
        tab.pageTranslation =
            translation?.let {
                PageTranslation(
                    detectedLanguage = it.detectedLanguages?.docLangTag,
                    translatedTo = it.requestedTranslationPair?.toLanguage,
                )
            }
        val current = state?.takeIf { it.tabId == tab.id && it.isTranslating } ?: return
        when {
            translation?.error != null -> fail(generation, "Không dịch được trang này.")
            translation?.hasVisibleChange == true && current.target == tab.pageTranslation?.translatedTo -> close()
        }
    }

    private fun loadLanguages(
        request: Int,
        tab: BrowserTab,
    ) {
        RuntimeTranslation
            .listSupportedLanguages()
            .then { support ->
                RuntimeTranslation.preferredLanguages().then { preferred ->
                    GeckoResult.fromValue(support to preferred.orEmpty())
                }
            }.accept(
                { loaded ->
                    val support = loaded?.first
                    showLanguages(
                        request,
                        tab,
                        sources = support?.fromLanguages.orEmpty().map { it.toLanguageEntry() },
                        targets = support?.toLanguages.orEmpty().map { it.toLanguageEntry() },
                        preferred = loaded?.second.orEmpty(),
                    )
                },
                { fail(request, "Không tải được danh sách ngôn ngữ.") },
            )
    }

    private fun showLanguages(
        request: Int,
        tab: BrowserTab,
        sources: List<TranslationLanguage>,
        targets: List<TranslationLanguage>,
        preferred: List<String>,
    ) {
        val current = state?.takeIf { request == generation } ?: return
        if (sources.isEmpty() || targets.isEmpty()) return fail(request, "Không tải được danh sách ngôn ngữ.")
        val source =
            BrowserTranslationPolicy.supportedCode(tab.pageTranslation?.detectedLanguage, sources.map { it.code })
        val target = BrowserTranslationPolicy.defaultTarget(preferred, source, targets.map { it.code })
        state =
            current.copy(
                isLoading = false,
                sources = sources.sortedBy { it.name },
                targets = targets.sortedBy { it.name },
            )
        select(source, target)
    }

    private fun select(
        source: String?,
        target: String?,
    ) {
        val current = state?.takeIf { !it.isTranslating } ?: return
        state = current.copy(source = source, target = target, downloadBytes = null, message = null)
        if (source == null || target == null || !BrowserTranslationPolicy.canTranslate(source, target)) return
        val request = generation
        RuntimeTranslation.checkPairDownloadSize(source, target).accept(
            { bytes ->
                val latest = state?.takeIf { request == generation && it.source == source && it.target == target }
                if (latest != null) state = latest.copy(downloadBytes = bytes ?: 0L)
            },
            { fail(request, "Không kiểm tra được dung lượng cần tải.") },
        )
    }

    private fun fail(
        request: Int,
        message: String,
    ) {
        if (request != generation) return
        state = state?.copy(isLoading = false, isTranslating = false, message = message)
    }

    private fun Language.toLanguageEntry() = TranslationLanguage(code, localizedDisplayName ?: code)
}
