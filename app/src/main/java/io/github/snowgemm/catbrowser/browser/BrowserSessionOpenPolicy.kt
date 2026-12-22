package io.github.snowgemm.catbrowser.browser

internal object BrowserSessionOpenPolicy {
    /**
     * A tab keeps its session while it is open, or while GeckoView has yet to open a session it
     * requested. Replacing the latter would leave GeckoView opening an orphaned session.
     *
     * @param isOpen the current session's state, or null when the tab has no session.
     */
    fun isUsable(
        isOpen: Boolean?,
        awaitsGeckoViewOpen: Boolean,
    ): Boolean = isOpen != null && (isOpen || awaitsGeckoViewOpen)
}
