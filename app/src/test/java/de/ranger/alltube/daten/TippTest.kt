package de.ranger.alltube.daten

import de.ranger.alltube.FakePrefs
import de.ranger.alltube.quelle.Kanal
import de.ranger.alltube.quelle.Video
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TippTest {
    private fun gesehen(n: Int, kanalId: String? = null) = List(n) { Gesehen(Video("$kanalId$it", "", kanal = "Kanal $kanalId", kanalId = kanalId), 0, 0) }
    private val e = Einstellungen(FakePrefs())

    @Test fun `schlaegt einen oft gesehenen Kanal als Liebling vor`() {
        assertNull(tipp(e, gesehen(2, "UC1"), heute = 10))
        assertEquals(Tipp.Liebling(Kanal("UC1", "Kanal UC1")), tipp(e, gesehen(3, "UC1") + gesehen(2, "UC2"), heute = 10))
        e.lieblingUmschalten(Kanal("UC1", "x"))
        assertNull(tipp(e, gesehen(3, "UC1"), heute = 10))
    }

    @Test fun `jeder Tipp nur einmal und hoechstens einer am Tag`() {
        val viel = gesehen(3, "UC1") + gesehen(20)
        assertEquals(TippArt.LIEBLING, tipp(e, viel, 10)?.art)
        e.tippErledigt(TippArt.LIEBLING, 10)
        assertNull(tipp(e, viel, 10))
        assertEquals(TippArt.GESTEN, tipp(e, viel, 11)?.art)
        e.tippErledigt(TippArt.GESTEN, 11)
        assertEquals(TippArt.THEMA, tipp(e, viel, 12)?.art)
        e.tippErledigt(TippArt.THEMA, 12)
        assertNull(tipp(e, viel, 99))
    }

    @Test fun `kein Thementipp, wenn es schon ein eigenes Thema gibt`() {
        e.tippErledigt(TippArt.GESTEN, 1)
        e.themen += Startthema.Eigen("Rad", "rad")
        assertNull(tipp(e, gesehen(20), 5))
    }
}
