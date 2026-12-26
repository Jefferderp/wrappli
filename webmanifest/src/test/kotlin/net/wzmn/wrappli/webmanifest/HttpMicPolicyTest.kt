package net.wzmn.wrappli.webmanifest

import org.junit.Assert.*
import org.junit.Test

class HttpMicPolicyTest {
    private fun allowed(source: String, url: String = "$source/app", main: Boolean = true,
                        mode: String = PlainHttp.ALL, enabled: Boolean = true) =
        HttpMicPolicy.origin(source, url, main, mode, enabled)

    @Test fun mainPageOnlyAndExactOrigin() {
        val host = "http://voice.example.com:8080"
        assertEquals(host, allowed(host))
        assertEquals("http://voice.example.com", allowed("http://voice.example.com:80/", "http://voice.example.com/a"))
        assertEquals("http://[fd00::1]:1234", allowed("http://[fd00::1]:1234"))
        assertNull(allowed(host, main = false))
        assertNull(allowed(host, enabled = false))
        assertNull(allowed(host, "http://voice.example.com:8081/"))
        assertNull(allowed(host, "http://voice.example.com:8080@evil.test/"))
        assertNull(allowed(host, "https://voice.example.com:8080/"))
        for (bad in listOf("", "null", "file:///", "data:abc", "https://test.com", "http://localhost", "http://site.localhost", "http://127.0.0.1", "http://[::1]")) assertNull(bad, allowed(bad))
    }

    @Test fun followsExistingHttpSetting() {
        val host = "http://192.168.50.10:8080"
        assertEquals(host, allowed(host, mode = PlainHttp.LOCAL))
        assertNull(allowed(host, mode = PlainHttp.OFF))
        assertNull(allowed("http://voice.example.com", mode = PlainHttp.LOCAL))
    }
}
