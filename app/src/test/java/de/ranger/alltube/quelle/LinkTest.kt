package de.ranger.alltube.quelle

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LinkTest {
    @Test fun `alle Schreibweisen`() {
        val v = Link.Zuvideo("dQw4w9WgXcQ")
        for (u in listOf("https://www.youtube.com/watch?v=dQw4w9WgXcQ", "https://m.youtube.com/watch?app=desktop&v=dQw4w9WgXcQ", "Schau mal: https://youtu.be/dQw4w9WgXcQ?si=abc #x",
            "https://youtube.com/shorts/dQw4w9WgXcQ", "https://www.youtube.com/live/dQw4w9WgXcQ?feature=share", "https://www.youtube.com/embed/dQw4w9WgXcQ")) assertEquals(u, v, linkAus(u))
        assertEquals(Link.Zukanal("@name"), linkAus("https://www.youtube.com/@name/videos"))
        assertEquals(Link.Zukanal("@pokémon"), linkAus("https://www.youtube.com/@pok%C3%A9mon"))
        assertEquals(Link.Zukanal("UC123"), linkAus("https://www.youtube.com/channel/UC123"))
        assertEquals(Link.Zuplaylist("PL1"), linkAus("https://www.youtube.com/playlist?list=PL1"))
    }

    @Test fun `Startzeit`() {
        assertEquals(90_000L, (linkAus("https://youtu.be/dQw4w9WgXcQ?t=90") as Link.Zuvideo).abMs)
        assertEquals(3_723_000L, (linkAus("https://youtu.be/dQw4w9WgXcQ?t=1h2m3s") as Link.Zuvideo).abMs)
    }

    @Test fun `Fremdes bleibt fremd`() {
        for (u in listOf("https://example.com/watch?v=dQw4w9WgXcQ", "https://notyoutube.com/watch?v=dQw4w9WgXcQ", "https://youtu.be/zukurz", "https://www.youtube.com/", "Text")) assertNull(u, linkAus(u))
    }
}
