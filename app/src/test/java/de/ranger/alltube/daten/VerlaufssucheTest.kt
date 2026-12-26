package de.ranger.alltube.daten

import de.ranger.alltube.quelle.Video
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VerlaufssucheTest {
    private val v = Video("a", "Brot backen im Holzofen", "Backstube • 12 Aufrufe", kanal = "Backstube")

    @Test fun alleWoerterInTitelOderKanal() {
        assertTrue(v.passtZu("HOLZ brot"))
        assertTrue(v.passtZu(" backstube  ofen "))
        assertTrue(v.copy(kanal = null).passtZu("backstube"))
        assertFalse(v.passtZu("brot kuchen"))
        assertTrue(v.passtZu("  "))
    }
}
