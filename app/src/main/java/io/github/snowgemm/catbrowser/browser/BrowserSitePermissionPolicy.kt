package io.github.snowgemm.catbrowser.browser

import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSession.PermissionDelegate.ContentPermission

/**
 * Identifies stored GeckoView permissions that cannot be reset to prompt.
 */
internal object BrowserSitePermissionPolicy {
    fun canReset(permission: Int): Boolean = permission != GeckoSession.PermissionDelegate.PERMISSION_PERSISTENT_STORAGE

    /**
     * The value that returns a site to default behavior. GeckoView ignores VALUE_PROMPT for
     * tracking exceptions; VALUE_DENY removes the exception so protection applies again.
     */
    fun resetValue(permission: Int): Int =
        if (permission == GeckoSession.PermissionDelegate.PERMISSION_TRACKING) {
            GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY
        } else {
            GeckoSession.PermissionDelegate.ContentPermission.VALUE_PROMPT
        }

    fun isTrackingEntry(permission: ContentPermission): Boolean =
        permission.permission == GeckoSession.PermissionDelegate.PERMISSION_TRACKING

    fun label(permission: Int): String =
        when (permission) {
            GeckoSession.PermissionDelegate.PERMISSION_GEOLOCATION -> "Vị trí"
            GeckoSession.PermissionDelegate.PERMISSION_DESKTOP_NOTIFICATION -> "Thông báo"
            GeckoSession.PermissionDelegate.PERMISSION_PERSISTENT_STORAGE -> "Lưu trữ lâu dài"
            GeckoSession.PermissionDelegate.PERMISSION_XR -> "Thực tế ảo / XR"
            GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_AUDIBLE -> "Tự phát âm thanh"
            GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_INAUDIBLE -> "Tự phát video"
            GeckoSession.PermissionDelegate.PERMISSION_MEDIA_KEY_SYSTEM_ACCESS -> "Phát nội dung DRM"
            GeckoSession.PermissionDelegate.PERMISSION_TRACKING -> "Cho phép trình theo dõi"
            GeckoSession.PermissionDelegate.PERMISSION_STORAGE_ACCESS -> "Truy cập cookie bên thứ ba"
            GeckoSession.PermissionDelegate.PERMISSION_LOCAL_DEVICE_ACCESS -> "Truy cập thiết bị cục bộ"
            GeckoSession.PermissionDelegate.PERMISSION_LOCAL_NETWORK_ACCESS -> "Truy cập mạng cục bộ"
            else -> "Quyền website ($permission)"
        }

    fun stateLabel(value: Int): String =
        when (value) {
            GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW -> "Được phép"
            GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY -> "Bị chặn"
            else -> "Mặc định"
        }

    fun entry(
        permission: ContentPermission,
        origin: String,
    ): SitePermissionEntry =
        SitePermissionEntry(
            permission = permission,
            origin = origin,
            permissionLabel = label(permission.permission),
            stateLabel = stateLabel(permission.value),
            isPrivate = permission.privateMode,
            canReset = canReset(permission.permission),
        )
}
