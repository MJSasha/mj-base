package dev.mjbase.ui.updates

import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.File

class UpdateVerificationTest {
    private val config = UpdateConfig("MJSasha/mj-watch", "MJWatch-mobile.apk", "testing")
    private val packageName = "dev.mjwatch.mobile"
    private val valid = """
        {"schemaVersion":1,"channel":"testing","versionCode":1200,"versionName":"0.13.5",
        "releaseUrl":"https://github.com/MJSasha/mj-watch/releases/tag/test-1200",
        "packages":{"mobile":{"packageName":"dev.mjwatch.mobile",
        "url":"https://github.com/MJSasha/mj-watch/releases/download/test-1200/MJWatch-mobile.apk",
        "sha256":"${"0".repeat(64)}","size":3}}}
    """.trimIndent()

    @Test
    fun acceptsMobileManifestAndRejectsWrongPackageChannelOrAsset() {
        assertEquals(MjRelease("0.13.5", 1200, 3), parseManifest(valid, config, packageName).release)
        listOf(
            valid.replace("dev.mjwatch.mobile", "dev.mjwatch.tv"),
            valid.replace("testing", "stable"),
            valid.replace("download/test-1200", "download/test-1199"),
            valid.replace("github.com/MJSasha", "github.example/MJSasha"),
            valid.replace("MJWatch-mobile.apk", "MJWatch-tv.apk"),
            valid.replace("\"size\":3", "\"size\":157286401"),
        ).forEach { invalid ->
            assertThrows(IllegalArgumentException::class.java) { parseManifest(invalid, config, packageName) }
        }
    }

    @Test
    fun stableReleaseRequiresMatchingTagAndIncreasingSemVerAndVersionCode() {
        val bank = UpdateConfig("MJSasha/mj-bank", "MJBank.apk", "stable")
        val manifest = valid.replace("testing", "stable")
            .replace("mj-watch", "mj-bank")
            .replace("MJWatch-mobile.apk", "MJBank.apk")
            .replace("dev.mjwatch.mobile", "dev.mjbank")
            .replace("test-1200", "v0.13.5")
        val update = parseManifest(manifest, bank, "dev.mjbank")
        assertTrue(update.isNewerThan(1199, "0.9.99"))
        assertFalse(update.isNewerThan(1200, "0.9.99"))
        assertFalse(update.isNewerThan(1199, "0.13.5"))
        assertFalse(update.isNewerThan(1199, "0.14.0"))
        assertThrows(IllegalArgumentException::class.java) {
            parseManifest(manifest.replace("v0.13.5", "v0.13.4"), bank, "dev.mjbank")
        }
    }

    @Test
    fun rejectsAnApkWhoseBytesDoNotMatchItsManifest() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val apk = File.createTempFile("test-update-", ".apk", context.cacheDir)
        try {
            apk.writeText("bad")
            assertThrows(IllegalArgumentException::class.java) {
                context.verifyUpdate(apk, parseManifest(valid, config, packageName))
            }
        } finally {
            apk.delete()
        }
    }
}
