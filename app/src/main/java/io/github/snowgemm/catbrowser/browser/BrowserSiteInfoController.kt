package io.github.snowgemm.catbrowser.browser

import android.os.Handler
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.mozilla.geckoview.GeckoSession.PermissionDelegate.ContentPermission
import org.mozilla.geckoview.StorageController

internal data class SiteInfoState(
    val tabId: String,
    val url: String,
    val host: String,
    val isPrivate: Boolean,
    val permissions: List<SitePermissionEntry> = emptyList(),
    val isLoadingPermissions: Boolean = true,
    val trackingProtected: Boolean? = null,
    val message: String? = null,
)

/** The per-site privacy sheet: tracking protection, stored permissions, and site data. */
internal class BrowserSiteInfoController(
    private val storageController: StorageController,
    private val storageHandler: Handler,
    private val mainHandler: Handler,
) {
    var state by mutableStateOf<SiteInfoState?>(null)
        private set
    private var generation = 0

    fun open(tab: BrowserTab) {
        val host = BrowserSiteInfoPolicy.webHost(tab.url) ?: return
        state =
            SiteInfoState(
                tabId = tab.id,
                url = tab.url,
                host = host,
                isPrivate = tab.isPrivate,
                trackingProtected = tab.trackingPermission?.let { it.value != ContentPermission.VALUE_ALLOW },
            )
        loadPermissions()
    }

    fun close() {
        generation++
        state = null
    }

    fun setTrackingProtection(
        tab: BrowserTab,
        enabled: Boolean,
    ) {
        val current = state?.takeIf { it.tabId == tab.id } ?: return
        val permission = tab.trackingPermission ?: return
        storageController.setPermission(
            permission,
            if (enabled) ContentPermission.VALUE_DENY else ContentPermission.VALUE_ALLOW,
        )
        state = current.copy(trackingProtected = enabled)
        tab.session?.takeIf { it.isOpen }?.reload()
    }

    fun resetPermission(entry: SitePermissionEntry) {
        if (!entry.canReset) return
        storageController.setPermission(
            entry.permission,
            BrowserSitePermissionPolicy.resetValue(entry.permission.permission),
        )
        loadPermissions()
    }

    fun clearSiteData(
        tab: BrowserTab,
        flags: Long,
    ) {
        val current = state?.takeIf { it.tabId == tab.id } ?: return
        val request = generation
        state = current.copy(message = "Đang xóa dữ liệu…")
        val hosts = BrowserSiteInfoPolicy.siteDataHosts(current.host)
        storageHandler.post {
            var remaining = hosts.size
            var failed = false

            fun finished() {
                if (--remaining > 0) return
                mainHandler.post {
                    if (request != generation) return@post
                    val message =
                        if (failed) "Không thể xóa dữ liệu của trang này." else "Đã xóa cookie và dữ liệu trang."
                    state = state?.copy(message = message)
                    if (!failed) tab.session?.takeIf { it.isOpen }?.reload()
                }
            }
            hosts.forEach { host ->
                storageController.clearDataFromHost(host, flags).accept(
                    { finished() },
                    {
                        failed = true
                        finished()
                    },
                )
            }
        }
    }

    private fun loadPermissions() {
        val current = state ?: return
        val request = ++generation
        state = current.copy(isLoadingPermissions = true)
        storageHandler.post {
            storageController.getPermissions(current.url, current.isPrivate).accept(
                { permissions -> publish(request, permissions.orEmpty(), null) },
                { publish(request, emptyList(), "Không thể tải quyền của trang này.") },
            )
        }
    }

    private fun publish(
        request: Int,
        permissions: List<ContentPermission>,
        message: String?,
    ) {
        mainHandler.post {
            if (request != generation) return@post
            val entries =
                permissions
                    .filterNot(BrowserSitePermissionPolicy::isTrackingEntry)
                    .map { BrowserSitePermissionPolicy.entry(it, state?.host ?: it.uri) }
                    .sortedBy { it.permissionLabel }
            state =
                state?.copy(
                    permissions = entries,
                    isLoadingPermissions = false,
                    message = message ?: state?.message,
                )
        }
    }
}
