package io.github.snowgemm.catbrowser.browser

import org.mozilla.geckoview.WebRequestError
import java.util.Base64

/**
 * Localized error page for failed top-level loads. GeckoView shows nothing when the app
 * returns no page. The retry button navigates to the failed address directly: reloading
 * this data: document would only redraw the error page, not retry the failed load.
 */
internal object BrowserLoadErrorPolicy {
    private const val MAX_DISPLAYED_URL_LENGTH = 500

    fun message(
        category: Int,
        code: Int,
    ): String =
        when {
            category == WebRequestError.ERROR_CATEGORY_SAFEBROWSING ->
                "Trang này đã bị chặn vì có thể gây nguy hiểm cho thiết bị hoặc dữ liệu của bạn."
            code == WebRequestError.ERROR_UNKNOWN_HOST ->
                "Không tìm thấy máy chủ. Kiểm tra lại địa chỉ hoặc kết nối mạng."
            code == WebRequestError.ERROR_OFFLINE ->
                "Thiết bị đang ngoại tuyến. Kiểm tra kết nối mạng rồi thử lại."
            code == WebRequestError.ERROR_NET_TIMEOUT -> "Máy chủ phản hồi quá lâu."
            code == WebRequestError.ERROR_CONNECTION_REFUSED -> "Máy chủ từ chối kết nối."
            code == WebRequestError.ERROR_NET_RESET || code == WebRequestError.ERROR_NET_INTERRUPT ->
                "Kết nối bị gián đoạn khi đang tải trang."
            code == WebRequestError.ERROR_REDIRECT_LOOP -> "Trang chuyển hướng quá nhiều lần."
            category == WebRequestError.ERROR_CATEGORY_SECURITY || code == WebRequestError.ERROR_BAD_HSTS_CERT ->
                "Không thể thiết lập kết nối an toàn: chứng chỉ hoặc cấu hình TLS của trang không hợp lệ."
            category == WebRequestError.ERROR_CATEGORY_PROXY -> "Không thể kết nối qua máy chủ proxy."
            category == WebRequestError.ERROR_CATEGORY_URI -> "Địa chỉ không hợp lệ hoặc không được hỗ trợ."
            category == WebRequestError.ERROR_CATEGORY_CONTENT -> "Trang trả về nội dung bị lỗi."
            else -> "Không thể tải trang này. Kiểm tra kết nối rồi thử lại."
        }

    fun errorPageUri(
        category: Int,
        code: Int,
        failedUrl: String?,
    ): String {
        val address = escapeHtml(failedUrl.orEmpty().take(MAX_DISPLAYED_URL_LENGTH))
        val retryTarget = failedUrl?.takeIf { it.isNotBlank() }
        val retryAction =
            if (retryTarget == null) {
                "location.reload()"
            } else {
                "location.href='${escapeHtml(escapeJsString(retryTarget))}'"
            }
        val html =
            """
            <!doctype html>
            <html lang="vi">
            <head>
            <meta charset="utf-8">
            <meta name="viewport" content="width=device-width,initial-scale=1">
            <meta name="color-scheme" content="light dark">
            <title>Không thể tải trang</title>
            <style>
            body{font-family:sans-serif;margin:0;padding:48px 24px;line-height:1.5}
            h1{font-size:22px}
            .address{word-break:break-all;opacity:.7;font-size:14px}
            button{font-size:16px;padding:10px 22px;border:0;border-radius:14px;background:#416b9b;color:#fff}
            </style>
            </head>
            <body>
            <h1>Không thể tải trang</h1>
            <p>${message(category, code)}</p>
            <p class="address">$address</p>
            <button onclick="$retryAction">Thử lại</button>
            </body>
            </html>
            """.trimIndent()
        val encoded = Base64.getEncoder().encodeToString(html.toByteArray(Charsets.UTF_8))
        return "data:text/html;charset=utf-8;base64,$encoded"
    }

    private fun escapeHtml(value: String): String =
        value
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&#39;")

    private fun escapeJsString(value: String): String =
        value
            .replace("\\", "\\\\")
            .replace("'", "\\'")
            .replace("<", "\\x3c")
            .replace(">", "\\x3e")
            .replace("\n", "\\n")
            .replace("\r", "\\r")
            .replace("\u2028", "\\u2028")
            .replace("\u2029", "\\u2029")
}
