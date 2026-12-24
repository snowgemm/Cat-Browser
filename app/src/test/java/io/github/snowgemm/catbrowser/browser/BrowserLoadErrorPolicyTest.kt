package io.github.snowgemm.catbrowser.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mozilla.geckoview.WebRequestError

class BrowserLoadErrorPolicyTest {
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
}
