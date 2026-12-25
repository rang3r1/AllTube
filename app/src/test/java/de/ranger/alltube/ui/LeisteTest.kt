package de.ranger.alltube.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class LeisteTest {
    @Test fun ohneWahlGiltDerStandard() = assertEquals(listOf(Seite.START, Seite.SUCHE, Seite.OFFLINE, Seite.MUSIK, Seite.LIVE), leisteAus(null))

    @Test fun eigeneReihenfolgeBleibt() =
        assertEquals("GAMING,OFFLINE,START,SUCHE,LIVE", leisteAus("GAMING,OFFLINE,START,SUCHE,LIVE").joinToString(",") { it.name })

    @Test fun unbekanntesDoppeltesUndFestesFaelltWeg() =
        assertEquals(listOf(Seite.GAMING, Seite.START, Seite.SUCHE, Seite.OFFLINE, Seite.MUSIK), leisteAus("GAMING,ABOS,GAMING,HILFE"))

    @Test fun neuerPunktErsetzt() = assertEquals(STANDARD.take(4) + Seite.NACHRICHTEN, STANDARD.mit(4, Seite.NACHRICHTEN))

    @Test fun vorhandenerPunktTauscht() =
        assertEquals(listOf(Seite.LIVE, Seite.SUCHE, Seite.OFFLINE, Seite.MUSIK, Seite.START), STANDARD.mit(0, Seite.LIVE))
}
