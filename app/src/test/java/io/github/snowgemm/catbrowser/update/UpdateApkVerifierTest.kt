package io.github.snowgemm.catbrowser.update

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class UpdateApkVerifierTest {
    // SHA-256 of the ASCII bytes "cat"
    private val catSha256 = "77af778b51abd4a3c51c5ddd97204a9c3ae614ebccb75a606c3b6865aed6744e"

    @Test
    fun onlyAnUnchangedDownloadCountsAsDownloaded() {
        val cacheDir = Files.createTempDirectory("cat-update-verify").toFile()
        try {
            val apk = cacheDir.resolve("cat-browser-stable-update.apk")
            assertFalse(UpdateApkVerifier.matches(apk, catSha256))

            apk.writeText("cat")
            assertTrue(UpdateApkVerifier.matches(apk, catSha256.uppercase()))

            apk.writeText("cats")
            assertFalse(UpdateApkVerifier.matches(apk, catSha256))
        } finally {
            cacheDir.deleteRecursively()
        }
    }
}
