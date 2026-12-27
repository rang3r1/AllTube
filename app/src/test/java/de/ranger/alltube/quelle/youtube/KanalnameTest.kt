package de.ranger.alltube.quelle.youtube

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Werte aus echten YouTube-Antworten. MediaServiceCore nennt als Autor je nach Liste den Kanal, ein Abzeichen oder die ganze Unterzeile. */
class KanalnameTest {
    @Test fun autorMitHandle() {
        assertEquals("GOTO Conferences", kanalname("GOTO Conferences • @GOTO-", "GOTO Conferences • Premieres 12/30/26, 1:00 PM"))
        assertEquals("Rick Astley", kanalname("Rick Astley • @RickAstleyYT", "134K views • 6 months ago"))
        assertEquals("xQc Gaming", kanalname("xQc Gaming  • @xQcGaming", "xQc Gaming  • 7.4K views"))
    }
    @Test fun nameStehtVornInDerUnterzeile() {
        assertEquals("Leonida Files", kanalname(null, "Leonida Files  • 3.3K views • 1 hour ago"))
        assertEquals("Rick Astley", kanalname("CC", "Rick Astley • 47M views • 17 years ago"))
        assertEquals("tagesschau", kanalname("tagesschau • 402K views • 20 hours ago", "tagesschau • 402K views • 20 hours ago"))
    }
    @Test fun ohneNamenBleibtErUnbekannt() {
        assertNull(kanalname("30K views • 1 month ago", "30K views • 1 month ago"))
        assertNull(kanalname("4K", "30K views • 1 month ago"))
        assertNull(kanalname(null, "1.2M views"))
        assertNull(kanalname(null, ""))
    }
}
