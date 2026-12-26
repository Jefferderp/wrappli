package net.wzmn.wrappli.manager

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IconSearchTest {
    @Test fun namesMatchWhateverTheirSpelling() {
        assertEquals(0, IconSearch.rank(IconSearch.key("youtube-music"), IconSearch.key("YouTube Music")))
        assertTrue(IconSearch.rank("spotifydark", "spotify")!! < IconSearch.rank("yourspotify", "spotify")!!)
        assertNull(IconSearch.rank("github", "spotify"))
        assertNull(IconSearch.rank("max", "x"))
        assertNull(IconSearch.rank("anything", ""))
    }

    @Test fun readsBothLists() {
        val d = IconSearch.dashboard("""{"png":["spotify.png","notes.txt"],"svg":["spotify.svg"]}""")
        assertEquals(listOf("https://cdn.jsdelivr.net/gh/homarr-labs/dashboard-icons/png/spotify.png"), d.map { it.url })
        val s = IconSearch.simple("""[{"title":"Node.js","slug":"nodedotjs","hex":"5FA04E"},{"title":"Bad","slug":"../x","hex":"0"}]""")
        assertEquals(listOf(IconSearch.Found("Node.js", "https://cdn.jsdelivr.net/npm/simple-icons/icons/nodedotjs.svg", 0xff5FA04E.toInt())), s)
    }

    @Test fun firstNamesAreTheAppsAndItsSites() {
        assertEquals(listOf("My music", "spotify"), IconSearch.firstNames("My music", "https://open.spotify.com/"))
        assertEquals(listOf("Spotify"), IconSearch.firstNames("Spotify", "https://open.spotify.com/"))
        assertEquals(listOf("Home"), IconSearch.firstNames("Home", "https://192.168.1.5:8080/"))
    }
}
