package com.mahjongscores

import android.content.Intent
import android.content.pm.PackageInstaller
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-rGB-w360dp-h760dp-xhdpi")
class UpdatesTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    private val new = Release("9.0.0", "$RELEASES/download/v9.0.0/Sparrow-9.0.0.apk", 10, null)

    @org.junit.After fun reset() { Updates.state = UpdateState.Idle }

    private fun show(s: UpdateState, name: String) {
        ui.runOnUiThread { Updates.state = s }; ui.waitForIdle()
        val v = ui.activity.window.decorView
        val b = android.graphics.Bitmap.createBitmap(v.width, v.height, android.graphics.Bitmap.Config.ARGB_8888)
        android.view.PixelCopy.request(ui.activity.window, b, {}, android.os.Handler(android.os.Looper.getMainLooper()))
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        val f = java.io.File(System.getProperty("shots")!!, "$name.png"); f.parentFile!!.mkdirs()
        f.outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun versions() {
        assertTrue(isNewer("1.10.0", "1.9.9")); assertTrue(isNewer("2", "1.9")); assertTrue(isNewer("1.1.1", "1.1"))
        assertFalse(isNewer("1.1.0", "1.1")); assertFalse(isNewer("1.0.9", "1.1.0")); assertFalse(isNewer("1.2.0", "1.2.0"))
    }

    @Test fun releases() {
        fun json(url: String, name: String = "Sparrow-1.3.0.apk") =
            """{"tag_name":"v1.3.0","draft":false,"assets":[{"name":"notes.txt","browser_download_url":"x","size":1},{"name":"$name","browser_download_url":"$url","size":42,"digest":"sha256:ab"}]}"""
        val url = "$RELEASES/download/v1.3.0/Sparrow-1.3.0.apk"
        assertEquals(Release("1.3.0", url, 42, "ab"), readRelease(json(url)))
        assertNull(readRelease(json("https://example.com/Sparrow-1.3.0.apk")))
        assertNull(readRelease(json(url, "other.zip")))
    }

    @Test fun screens() {
        val m = ui.activity.model
        ui.runOnUiThread { m.setLang(com.mahjongscores.core.Lang.EN); m.setLook(com.mahjongscores.core.Look.LIGHT) }
        show(UpdateState.Found(new), "update-home")
        ui.onNodeWithText("Sparrow 9.0.0 is available").assertExists()
        ui.runOnUiThread { m.tab = 2 }
        show(UpdateState.Latest, "update-x")
        ui.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Check for updates"))
        show(UpdateState.Latest, "update-settings")
        ui.onNodeWithText("Update automatically").performClick()
        assertFalse(Updates.auto(ui.activity))
        ui.onNodeWithText("Update automatically").performClick()
        assertTrue(Updates.auto(ui.activity))
        show(UpdateState.InstallFailed(new), "update-failed")
        ui.runOnUiThread { m.tab = 0; m.setLang(com.mahjongscores.core.Lang.HANT); m.setLook(com.mahjongscores.core.Look.GLASS) }
        show(UpdateState.Installing(new, 40), "update-zh")
        ui.onNodeWithText("正在下載，40%").assertExists()
        ui.runOnUiThread { m.setLang(com.mahjongscores.core.Lang.EN) }
    }

    @Test fun installResults() {
        fun result(status: Int, quiet: Boolean = false) = InstallReceiver().onReceive(ui.activity, Intent()
            .putExtra("version", new.version).putExtra("url", new.url).putExtra("size", new.size).putExtra("quiet", quiet)
            .putExtra(PackageInstaller.EXTRA_STATUS, status).putExtra(Intent.EXTRA_INTENT, Intent("confirm")))
        shadowOf(ui.activity).clearNextStartedActivities()
        result(PackageInstaller.STATUS_PENDING_USER_ACTION)
        assertEquals("confirm", shadowOf(ui.activity).nextStartedActivity.action)
        assertEquals(UpdateState.Found(new), Updates.state)
        result(PackageInstaller.STATUS_PENDING_USER_ACTION, quiet = true)
        assertNull(shadowOf(ui.activity).nextStartedActivity)
        result(PackageInstaller.STATUS_FAILURE_ABORTED); assertEquals(UpdateState.Found(new), Updates.state)
        result(PackageInstaller.STATUS_FAILURE_CONFLICT); assertEquals(UpdateState.InstallFailed(new), Updates.state)
    }

    /** Needs the internet: run with SPARROW_ONLINE=1. Fetches the published release into Android's installer. */
    @Test fun online() {
        org.junit.Assume.assumeTrue(System.getenv("SPARROW_ONLINE") != null)
        val text = java.net.URL("https://api.github.com/repos/henrywyto/sparrow/releases/latest").readText()
        val r = readRelease(text)!!
        assertNotNull(r.sha256)
        var last = 0
        Updates.download(ui.activity, r, quiet = false) { last = it }
        assertEquals(100, last)
        assertThrows(java.io.IOException::class.java) { Updates.download(ui.activity, r.copy(sha256 = "00"), quiet = false) {} }
        assertThrows(java.io.IOException::class.java) { Updates.download(ui.activity, r.copy(size = r.size + 1), quiet = false) {} }
    }
}
