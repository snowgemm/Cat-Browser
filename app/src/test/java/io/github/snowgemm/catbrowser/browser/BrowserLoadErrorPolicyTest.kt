package io.github.snowgemm.catbrowser.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mozilla.geckoview.WebRequestError
import java.util.Base64

class BrowserLoadErrorPolicyTest {
    private fun decode(uri: String): String {
        assertTrue(uri.startsWith("data:text/html;charset=utf-8;base64,"))
        return String(Base64.getDecoder().decode(uri.substringAfter(",")), Charsets.UTF_8)
    }

    @Test
    fun distinguishesCommonNetworkAndSecurityFailures() {
        val unknownHost =
            BrowserLoadErrorPolicy.message(
                WebRequestError.ERROR_CATEGORY_NETWORK,
                WebRequestError.ERROR_UNKNOWN_HOST,
            )
        val offline =
            BrowserLoadErrorPolicy.message(
                WebRequestError.ERROR_CATEGORY_NETWORK,
                WebRequestError.ERROR_OFFLINE,
            )
        val badCertificate =
            BrowserLoadErrorPolicy.message(
                WebRequestError.ERROR_CATEGORY_SECURITY,
                WebRequestError.ERROR_SECURITY_BAD_CERT,
            )

        assertNotEquals(unknownHost, offline)
        assertTrue(badCertificate.contains("chứng chỉ"))
    }

    @Test
    fun unknownFailuresKeepAGenericMessage() {
        assertEquals(
            "Không thể tải trang này. Kiểm tra kết nối rồi thử lại.",
            BrowserLoadErrorPolicy.message(
                WebRequestError.ERROR_CATEGORY_UNKNOWN,
                WebRequestError.ERROR_UNKNOWN,
            ),
        )
    }

    @Test
    fun errorPageShowsEscapedAddressAndRetry() {
        val html =
            decode(
                BrowserLoadErrorPolicy.errorPageUri(
                    WebRequestError.ERROR_CATEGORY_NETWORK,
                    WebRequestError.ERROR_CONNECTION_REFUSED,
                    "https://example.com/?q=<script>\"&'",
                ),
            )

        assertTrue(html.contains("https://example.com/?q=&lt;script&gt;&quot;&amp;&#39;"))
        assertFalse(html.contains("<script>"))
        assertTrue(html.contains("Máy chủ từ chối kết nối."))
        assertTrue(html.contains("location.href='https://example.com/?q="))
        assertTrue(html.contains("\\x3cscript\\x3e"))
        assertFalse(html.contains("location.reload()"))
    }

    @Test
    fun errorPageRetryNavigatesToFailedUrl() {
        val html =
            decode(
                BrowserLoadErrorPolicy.errorPageUri(
                    WebRequestError.ERROR_CATEGORY_NETWORK,
                    WebRequestError.ERROR_CONNECTION_REFUSED,
                    "http://10.0.2.2:8001/retry.html",
                ),
            )

        assertTrue(html.contains("location.href='http://10.0.2.2:8001/retry.html'"))
    }

    @Test
    fun errorPageRetryReloadsWhenFailedUrlIsMissing() {
        val html =
            decode(
                BrowserLoadErrorPolicy.errorPageUri(
                    WebRequestError.ERROR_CATEGORY_NETWORK,
                    WebRequestError.ERROR_CONNECTION_REFUSED,
                    null,
                ),
            )

        assertTrue(html.contains("location.reload()"))
    }
}
