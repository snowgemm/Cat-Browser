@file:Suppress("ktlint:standard:function-naming")

package io.github.snowgemm.catbrowser.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.snowgemm.catbrowser.browser.BrowserController
import io.github.snowgemm.catbrowser.browser.BrowserSiteInfoPolicy
import io.github.snowgemm.catbrowser.browser.BrowserTab
import io.github.snowgemm.catbrowser.browser.SiteConnection
import io.github.snowgemm.catbrowser.browser.SiteInfoState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SiteInfoSheet(
    controller: BrowserController,
    tab: BrowserTab,
    info: SiteInfoState,
) {
    var confirmClear by remember(info.tabId) { mutableStateOf(false) }
    val connection = BrowserSiteInfoPolicy.connection(tab.url, tab.pageSecurity, tab.showsLoadError)

    ModalBottomSheet(
        onDismissRequest = controller.siteInfo::close,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(info.host, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            ConnectionSummary(connection)
            HorizontalDivider()

            TrackingProtectionRow(controller, info)
            HorizontalDivider()

            Text("Quyền của trang", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            when {
                info.isLoadingPermissions -> SupportingText("Đang tải…")
                info.permissions.isEmpty() -> SupportingText("Trang này chưa được lưu quyền nào.")
                else ->
                    info.permissions.forEach { entry ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(entry.permissionLabel, fontSize = 14.sp)
                                SupportingText(entry.stateLabel)
                            }
                            if (entry.canReset) {
                                TextButton(onClick = { controller.siteInfo.resetPermission(entry) }) {
                                    Text("Đặt lại")
                                }
                            }
                        }
                    }
            }
            HorizontalDivider()

            OutlinedButton(onClick = { confirmClear = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Xóa cookie và dữ liệu trang")
            }
            SupportingText(
                "Xóa dữ liệu do ${info.host} lưu trên thiết bị. Dữ liệu do bên thứ ba tạo không bị xóa, " +
                    "và các tab khác đang mở trang này có thể tạo lại dữ liệu.",
            )
            info.message?.let { message ->
                Text(message, color = MaterialTheme.colorScheme.primary, fontSize = 13.sp)
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Xóa dữ liệu của trang?") },
            text = { Text("Bạn có thể bị đăng xuất khỏi ${info.host}.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmClear = false
                        controller.clearSiteData()
                    },
                ) { Text("Xóa") }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Huỷ") } },
        )
    }
}

@Composable
private fun ConnectionSummary(connection: SiteConnection) {
    val (title, detail) =
        when (connection) {
            SiteConnection.CHECKING -> "Đang kiểm tra kết nối" to "Chờ trang tải xong."
            SiteConnection.SECURE -> "Kết nối an toàn" to "Dữ liệu gửi tới trang được mã hóa bằng HTTPS."
            SiteConnection.MIXED_CONTENT ->
                "Kết nối an toàn một phần" to "Trang có tải thêm nội dung không được mã hóa."
            SiteConnection.CERTIFICATE_EXCEPTION ->
                "Chứng chỉ không được xác minh" to "Không nên nhập mật khẩu hay thông tin thẻ trên trang này."
            SiteConnection.INSECURE ->
                "Kết nối không an toàn" to "Người khác trong mạng có thể đọc dữ liệu bạn gửi."
            SiteConnection.UNAVAILABLE -> "Không có thông tin kết nối" to "Trang chưa được tải."
        }
    Row(verticalAlignment = Alignment.CenterVertically) {
        BrowserGlyph(
            if (connection == SiteConnection.SECURE) BrowserGlyphType.LOCK else BrowserGlyphType.GLOBE,
            modifier = Modifier.size(20.dp),
            tint =
                when (connection) {
                    SiteConnection.SECURE -> MaterialTheme.colorScheme.primary
                    SiteConnection.CERTIFICATE_EXCEPTION, SiteConnection.INSECURE -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
        )
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            SupportingText(detail)
        }
    }
}

@Composable
private fun TrackingProtectionRow(
    controller: BrowserController,
    info: SiteInfoState,
) {
    val protected = info.trackingProtected
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Chống theo dõi trên trang này", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            SupportingText(
                when {
                    !controller.trackingProtectionEnabled -> "Đang tắt cho mọi trang trong Cài đặt."
                    protected == false -> "Đang tắt cho trang này. Trang có thể theo dõi bạn."
                    info.isPrivate -> "Tắt nếu trang hoạt động sai. Ngoại lệ ẩn danh mất khi đóng phiên."
                    else -> "Tắt nếu trang hoạt động sai. Trang sẽ được tải lại."
                },
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = controller.trackingProtectionEnabled && protected != false,
            onCheckedChange = controller::setSiteTrackingProtection,
            enabled = controller.trackingProtectionEnabled && protected != null,
            modifier = Modifier.semantics { contentDescription = "Công tắc chống theo dõi" },
        )
    }
}

@Composable
private fun SupportingText(text: String) {
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, lineHeight = 17.sp)
}
