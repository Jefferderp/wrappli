package net.wzmn.wrappli.shell

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.view.Gravity
import android.view.ViewGroup
import android.webkit.WebView
import android.widget.Button
import android.widget.FrameLayout
import androidx.webkit.JavaScriptReplyProxy
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import net.wzmn.wrappli.webmanifest.HttpMicPolicy
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

/** Foreground audio only. SitePermissions owns grants; WebView supplies the origin. */
internal class HttpMic(
    private val activity: Activity,
    private val web: WebView,
    private val permissions: SitePermissions,
    private val config: () -> ShellConfig,
) {
    private class Request(val origin: String, val reply: JavaScriptReplyProxy) {
        var approved = false
        var started = false
        @Volatile var stopped = false
        val outstanding = AtomicInteger()
    }

    private var resumed = false
    private var pending: Request? = null
    private var androidRequest: Request? = null
    private var prompt: AlertDialog? = null
    private var indicator: Button? = null

    private val ui = Handler(Looper.getMainLooper())

    fun install() {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER) ||
            !WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) return
        runCatching {
            val script = activity.assets.open("http-mic.js").bufferedReader().use { it.readText() }
            WebViewCompat.addWebMessageListener(web, "wrappliHttpMic", setOf("*")) { _, message, source, main, reply ->
                if (!main) return@addWebMessageListener
                val r = pending?.takeIf { it.reply === reply }
                when (runCatching { message.data }.getOrNull()) {
                    "start" -> if (r == null) ask(source.toString(), reply)
                    "stop" -> if (r != null) finish(r, null)
                    "ack" -> if (r != null && r.outstanding.get() > 0) r.outstanding.decrementAndGet()
                }
            }
            WebViewCompat.addDocumentStartJavaScript(web, script, setOf("*"))
        }
    }

    private fun origin(source: String): String? {
        if (!resumed || !web.isShown || activity.isDestroyed || activity.isFinishing || activity.isInPictureInPictureMode) return null
        val cfg = config()
        return HttpMicPolicy.origin(source, web.url, true, cfg.plainHttp, cfg.permissionAllowed("microphone"))
    }

    private fun allowed(r: Request) = origin(r.origin) == r.origin && permissions.microphoneGranted(r.origin)

    internal fun ask(source: String, reply: JavaScriptReplyProxy) {
        val site = origin(source)
        if (site == null || pending != null || androidRequest != null || !web.hasWindowFocus()) {
            runCatching { reply.postMessage("NotAllowedError") }
            return
        }
        val r = Request(site, reply)
        pending = r
        prompt = permissions.askHttpMicrophone(site) { granted ->
            if (granted) approve(r) else finish(r, "NotAllowedError")
        }
    }

    private fun holdsMic() = activity.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    private fun approve(r: Request) {
        if (pending !== r) return
        prompt = null
        if (!allowed(r)) { reset(); return }
        r.approved = true
        if (!holdsMic()) {
            androidRequest = r
            activity.requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 713)
        } else focused()
    }

    fun permissionResult(code: Int) {
        if (code != 713) return
        val r = androidRequest ?: return
        androidRequest = null
        if (pending !== r) return
        if (!holdsMic()) finish(r, "NotAllowedError") else focused()
    }

    fun resume() { resumed = true; focused() }
    fun pause() {
        resumed = false
        if (androidRequest == null) reset()
    }

    // Permission activities may deliver their result before onResume/window focus.
    fun focused() {
        val r = pending ?: return
        if (!resumed || !web.hasWindowFocus() || !r.approved || androidRequest != null || r.started) return
        if (!holdsMic() || !allowed(r)) { reset(); return }
        r.started = true
        val root = activity.window.decorView as FrameLayout
        indicator = Button(activity).apply {
            setText(R.string.http_mic_stop)
            setTextColor(android.graphics.Color.WHITE)
            setBackgroundColor(0xffa60019.toInt())
            setOnClickListener { reset() }
            val wrap = ViewGroup.LayoutParams.WRAP_CONTENT
            root.addView(this, FrameLayout.LayoutParams(wrap, wrap, Gravity.TOP or Gravity.END).apply {
                topMargin = (40 * resources.displayMetrics.density).toInt()
            })
        }
        thread(name = "http-microphone") { synchronized(recorderLock) { record(r) } }
    }

    fun reset() {
        pending?.let { finish(it, "AbortError") }
    }

    private fun finish(r: Request, error: String?) {
        if (pending !== r) return
        r.stopped = true
        pending = null
        prompt?.dismiss(); prompt = null
        indicator?.let { (it.parent as? ViewGroup)?.removeView(it) }; indicator = null

        if (error != null) runCatching { r.reply.postMessage(error) }
    }

    @android.annotation.SuppressLint("MissingPermission") // Checked immediately before opening.
    private fun record(r: Request) {
        if (r.stopped) return
        var mic: AudioRecord? = null
        try {
            check(holdsMic())
            val mono = AudioFormat.CHANNEL_IN_MONO
            val pcm = AudioFormat.ENCODING_PCM_16BIT
            val min = AudioRecord.getMinBufferSize(48000, mono, pcm)
            check(min > 0)
            val frame = ByteArray(3840)
            mic = AudioRecord(MediaRecorder.AudioSource.MIC, 48000, mono, pcm, maxOf(min, frame.size * 4))
            if (r.stopped) return
            mic.startRecording()
            check(mic.recordingState == AudioRecord.RECORDSTATE_RECORDING)
            var dropped = 0
            while (!r.stopped) {
                val n = mic.read(frame, 0, frame.size)
                check(n > 0)
                // Bound both the UI queue and the number of unconsumed messages in the renderer.
                if (r.outstanding.get() >= 6) { check(++dropped < 50); continue }
                dropped = 0
                r.outstanding.incrementAndGet()
                val data = ":" + Base64.encodeToString(frame, 0, n, Base64.NO_WRAP)
                ui.post {
                    if (pending === r) {
                        if (!allowed(r) || !holdsMic()) reset()
                        else runCatching { r.reply.postMessage(data) }.onFailure { reset() }
                    }
                }
            }
        } catch (_: Exception) {
            ui.post { finish(r, "NotReadableError") }
        } finally {
            runCatching { mic?.stop() }
            mic?.release()
        }
    }

    private companion object { val recorderLock = Any() }
}
