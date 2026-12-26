package net.wzmn.wrappli.shell

import android.Manifest
import android.app.Activity
import android.net.Uri
import android.view.View
import android.widget.TextView
import android.webkit.WebView
import androidx.webkit.JavaScriptExecutionException
import androidx.webkit.JavaScriptReplyProxy
import androidx.webkit.WebViewOutcomeReceiver
import net.wzmn.wrappli.webmanifest.PlainHttp
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlertDialog

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class HttpMicTest {
    private val origin = "http://chat.test:8080"
    private val url = Uri.parse(origin)
    private val config = ShellConfig("Chat", url, url, null, null, null, null, false, "header", plainHttp = PlainHttp.ALL)
    private val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
    private val prefs = activity.getSharedPreferences(SitePermissions.PREFS, Activity.MODE_PRIVATE)
    private val web = object : WebView(activity) {
        override fun getUrl() = "$origin/chat"
        override fun hasWindowFocus() = true
        override fun isShown() = true
    }
    private val messages = mutableListOf<String>()
    private val reply = object : JavaScriptReplyProxy() {
        override fun postMessage(message: String) { messages += message }
        override fun postMessage(message: ByteArray) = error("unexpected binary reply")
        override fun executeJavaScript(script: String, receiver: WebViewOutcomeReceiver<String, JavaScriptExecutionException>?) = error("unexpected script")
    }

    // Stop at the OS permission boundary; no real microphone is needed.
    private fun request() {
        shadowOf(activity.application).denyPermissions(Manifest.permission.RECORD_AUDIO)
        val bridge = HttpMic(activity, web, SitePermissions(activity, config)) { config }
        bridge.resume()
        bridge.ask(origin, reply)
    }

    @Test fun savedGrantSkipsBridgeDialogButStillRequestsAndroidPermission() {
        prefs.edit().putString("$origin|microphone", SitePermissions.ALLOW).apply()
        request()
        assertFalse(ShadowAlertDialog.getLatestAlertDialog()?.isShowing == true)
        assertTrue(messages.isEmpty())
        assertTrue(Manifest.permission.RECORD_AUDIO in shadowOf(activity).lastRequestedPermission.requestedPermissions)
    }

    private fun choose(label: Int) {
        val dialog = ShadowAlertDialog.getLatestAlertDialog()
        assertTrue(dialog.isShowing)
        val views = arrayListOf<View>()
        dialog.window!!.decorView.findViewsWithText(views, activity.getString(label), View.FIND_VIEWS_WITH_TEXT)
        views.filterIsInstance<TextView>().single { it.text.toString() == activity.getString(label) }.performClick()
        assertFalse(dialog.isShowing)
    }

    @Test fun alwaysSurvivesReopeningAndForgettingRestoresTheQuestion() {
        request()
        choose(R.string.perm_always)
        val reopened = SitePermissions(activity, config)
        repeat(3) {
            var result: Boolean? = null
            assertNull(reopened.askHttpMicrophone(origin) { result = it })
            assertEquals(true, result)
        }
        assertFalse(reopened.microphoneGranted("http://chat.test:9090"))
        assertFalse(reopened.microphoneGranted("https://chat.test:8080"))
        assertFalse(reopened.microphoneGranted("http://other.test:8080"))
        SitePermissions.forget(activity, origin, SitePermissions.Kind.MICROPHONE)
        assertFalse(reopened.microphoneGranted(origin))
        assertTrue(reopened.askHttpMicrophone(origin) {}?.isShowing == true)
    }

    @Test fun temporaryApprovalDoesNotBecomePermanent() {
        val permissions = SitePermissions(activity, config)
        permissions.askHttpMicrophone(origin) { assertTrue(it) }
        choose(R.string.perm_once)
        assertTrue(permissions.microphoneGranted(origin))
        assertNull(permissions.askHttpMicrophone(origin) { assertTrue(it) })
        assertFalse(SitePermissions(activity, config).microphoneGranted(origin))
    }

    @Test fun denialIsRememberedWithoutAskingAndroid() {
        request()
        choose(R.string.perm_never)
        request()
        assertEquals(listOf("NotAllowedError", "NotAllowedError"), messages)
        assertFalse(ShadowAlertDialog.getLatestAlertDialog().isShowing)
        assertNull(shadowOf(activity).lastRequestedPermission)
    }

    @Test fun appBlockOverridesSavedGrant() {
        prefs.edit().putString("$origin|microphone", SitePermissions.ALLOW).apply()
        val blocked = config.copy(blockedPermissions = setOf("microphone"))
        val permissions = SitePermissions(activity, blocked)
        assertFalse(permissions.microphoneGranted(origin))
        var result: Boolean? = null
        assertNull(permissions.askHttpMicrophone(origin) { result = it })
        assertEquals(false, result)
    }
}
