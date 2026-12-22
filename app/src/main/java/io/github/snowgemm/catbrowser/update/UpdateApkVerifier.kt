package io.github.snowgemm.catbrowser.update

import java.io.File
import java.security.MessageDigest

internal object UpdateApkVerifier {
    /** Whether [file] is the release asset, so a verified download need not be repeated. */
    fun matches(
        file: File,
        expectedSha256: String,
    ): Boolean {
        if (!file.isFile) return false
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        val actual = digest.digest().joinToString("") { "%02x".format(it) }
        return actual.equals(expectedSha256, ignoreCase = true)
    }
}
