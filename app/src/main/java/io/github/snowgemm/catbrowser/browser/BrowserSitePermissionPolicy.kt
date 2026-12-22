package io.github.snowgemm.catbrowser.browser

import org.mozilla.geckoview.GeckoSession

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
}
