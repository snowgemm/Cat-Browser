package io.github.snowgemm.catbrowser.browser

internal enum class SiteConnection {
    CHECKING,
    SECURE,
    MIXED_CONTENT,
    CERTIFICATE_EXCEPTION,
    INSECURE,
    UNAVAILABLE,
}

internal object BrowserSiteInfoPolicy {
    private val webScheme = Regex("^https?://", RegexOption.IGNORE_CASE)

    /** The host of an http(s) address, without credentials or port. */
    fun webHost(url: String): String? {
        val scheme = webScheme.find(url) ?: return null
        val authority =
            url
                .substring(scheme.value.length)
                .takeWhile { it != '/' && it != '?' && it != '#' }
                .substringAfterLast('@')
        val host =
            if (authority.startsWith("[")) {
                authority.substringBefore(']') + "]"
            } else {
                authority.substringBefore(':')
            }
        return host.lowercase().trimEnd('.').takeIf { it.isNotEmpty() }
    }

    fun connection(
        url: String,
        security: BrowserPageSecurity?,
        showsLoadError: Boolean,
    ): SiteConnection =
        when {
            showsLoadError || webHost(url) == null -> SiteConnection.UNAVAILABLE
            url.startsWith("http://", ignoreCase = true) -> SiteConnection.INSECURE
            security == null -> SiteConnection.CHECKING
            security.isException -> SiteConnection.CERTIFICATE_EXCEPTION
            security.activeMixedContentLoaded || security.passiveMixedContentLoaded -> SiteConnection.MIXED_CONTENT
            security.isSecure -> SiteConnection.SECURE
            else -> SiteConnection.INSECURE
        }

    /**
     * Hosts whose data "clear site data" removes. Sites usually set cookies for their apex
     * domain, so a www host also covers the domain without "www.".
     */
    fun siteDataHosts(host: String): List<String> {
        val apex = host.removePrefix("www.")
        return if (apex != host && '.' in apex) listOf(host, apex) else listOf(host)
    }
}
