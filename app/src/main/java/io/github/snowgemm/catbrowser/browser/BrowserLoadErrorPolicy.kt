package io.github.snowgemm.catbrowser.browser

import org.mozilla.geckoview.WebRequestError

/**
 * Localized messages for failed top-level loads. They are shown in the native error bar
 * above GeckoView's own error page, whose reload retries the failed address. A custom
 * in-page error document cannot offer that: reloading it, or navigating from it, does
 * not retry the failed load.
 */
internal object BrowserLoadErrorPolicy {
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
}
