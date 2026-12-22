package io.github.snowgemm.catbrowser.browser

internal object BrowserExternalLinkPolicy {
    /**
     * The link to open when the main activity is created. A recreated activity (rotation or
     * process restore) keeps its tabs, and reopening it from Recents redelivers an old intent,
     * so neither may load the launch link again.
     *
     * @param unopenedUrl a link saved because the browser had not started before recreation.
     */
    fun urlForActivityStart(
        intentUrl: String?,
        isRecreation: Boolean,
        unopenedUrl: String?,
        launchedFromHistory: Boolean,
    ): String? =
        when {
            isRecreation -> unopenedUrl
            launchedFromHistory -> null
            else -> intentUrl
        }

    /** Links from other apps must not replace the page the user is on, or a private tab. */
    fun opensInNewTab(
        activeTabIsPrivate: Boolean,
        activeTabIsBlankStartPage: Boolean,
        canCreateTab: Boolean,
    ): Boolean = canCreateTab && (activeTabIsPrivate || !activeTabIsBlankStartPage)
}
