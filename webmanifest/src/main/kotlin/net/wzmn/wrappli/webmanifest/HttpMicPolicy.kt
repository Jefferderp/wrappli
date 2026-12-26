package net.wzmn.wrappli.webmanifest

import java.net.URI

/** Never take a URL or frame identity from page script. Compare WebView's two origins. */
object HttpMicPolicy {
    fun origin(source: String, page: String?, main: Boolean, mode: String, enabled: Boolean): String? {
        if (!main || !enabled || page == null) return null
        val origin = http(source, mode) ?: return null
        return origin.takeIf { it == http(page.substringBefore('#').substringBefore('?'), mode) }
    }

    private fun http(url: String, mode: String): String? {
        if (!url.startsWith("http://")) return null
        val uri = runCatching { URI("http://" + url.removePrefix("http://").substringBefore('/')) }.getOrNull() ?: return null
        val host = uri.host?.lowercase() ?: return null
        if (uri.userInfo != null || uri.port > 65535 || !PlainHttp.allows(mode, host)) return null
        val h = host.trimEnd('.')
        if (h == "localhost" || h.endsWith(".localhost") || h.matches(Regex("127(\\.\\d+){3}")) ||
            h == "[::1]" || h == "[0:0:0:0:0:0:0:1]") return null
        return "http://$host" + if (uri.port == -1 || uri.port == 80) "" else ":${uri.port}"
    }
}
