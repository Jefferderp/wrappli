package net.wzmn.wrappli.shell

import android.os.SystemClock
import android.webkit.WebView

/**
 * Where [web]'s page was scrolled when a video went to full screen. The engine moves the page to its top then, and in a
 * WebView it never puts it back (seen on the owner's phone, 2026-12-27), so [restore] does, once full screen is over and
 * the page has its former width again (the screen may still be turning).
 */
class KeptScroll(private val web: WebView) {
    private val x = web.scrollX
    private val y = web.scrollY
    private val width = web.width
    private val tall = web.contentHeight
    private val url = web.url
    private var since = 0L

    fun restore() {
        if (y == 0 && x == 0) return
        since = SystemClock.uptimeMillis()
        look()
    }

    private fun look() = web.evaluateJavascript("!document.fullscreenElement") { left ->
        val waited = SystemClock.uptimeMillis() - since
        when {
            // Another page (the next video), or the user or the site already moved this one: theirs.
            web.url != url || web.scrollY != 0 -> Unit
            left == "true" && web.width == width && !web.isLayoutRequested -> web.scrollTo(x, y)
            // The phone is held the other way now: about the same place in a page of another height.
            left == "true" && waited > TURN_MS -> web.scrollTo(0, if (tall > 0) (y.toLong() * web.contentHeight / tall).toInt() else y)
            waited < GIVE_UP_MS -> web.postDelayed(::look, 30)
        }
    }

    private companion object {
        const val TURN_MS = 1500L
        const val GIVE_UP_MS = 4000L
    }
}
