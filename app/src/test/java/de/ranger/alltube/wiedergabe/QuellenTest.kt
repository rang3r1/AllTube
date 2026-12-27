package de.ranger.alltube.wiedergabe

import de.ranger.alltube.antwort
import de.ranger.alltube.format
import de.ranger.alltube.offline.Stufe
import de.ranger.alltube.offline.dateien
import org.junit.Assert.assertEquals
import org.junit.Test

class QuellenTest {
    private val quer = listOf(360, 480, 720, 1080, 2160).map { format(it, "video/webm; codecs=\"vp9\"", "u", it) }
    /** Hochkant nennt YouTube die lange Seite als Höhe. */
    private val hochkant = quer.map { it.copy(breite = it.hoehe, hoehe = it.breite) }

    @Test fun hochkantZaehltDieKurzeSeite() {
        for (formate in listOf(quer, hochkant)) {
            assertEquals(1080, formate.bestesBild(1080)!!.itag)
            assertEquals(listOf(360, 480, 720), formate.bilder(720).map { it.itag })
        }
    }

    @Test fun offlineLaedtHochkantInDerGewaehltenStufe() =
        assertEquals(720, antwort(formate = hochkant + format(1, "audio/webm; codecs=\"opus\"", "u")).dateien(Stufe.P720)!!.first().itag)

    @Test fun ohneBreiteGiltDieHoehe() = assertEquals(720, quer.map { it.copy(breite = 0) }.bestesBild(720)!!.itag)
}
