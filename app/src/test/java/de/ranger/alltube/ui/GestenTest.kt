package de.ranger.alltube.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class GestenTest {
    private val feld = Size(1000f, 500f)

    @Test fun stelleUnterDenFingernBleibt() {
        // Ecke oben links heranholen: das Bild rückt um die halbe Breite und Höhe nach rechts unten
        assertEquals(Ausschnitt(2f, Offset(500f, 250f)), Ausschnitt().bewegt(2f, Offset.Zero, Offset.Zero, feld))
        assertEquals(Ausschnitt(2f), Ausschnitt().bewegt(2f, Offset(500f, 250f), Offset.Zero, feld))
    }

    @Test fun bildBleibtImRahmen() {
        assertEquals(Offset(500f, -250f), Ausschnitt(2f).bewegt(1f, Offset.Zero, Offset(9_000f, -9_000f), feld).weg)
        assertEquals(Ausschnitt(), Ausschnitt(2f, Offset(500f, 250f)).bewegt(.1f, Offset(10f, 10f), Offset.Zero, feld))
        assertEquals(5f, Ausschnitt(4f).bewegt(3f, Offset.Zero, Offset.Zero, feld).zoom)
    }

    @Test fun spruengeAddierenSich() {
        val f = Sprungfolge()
        assertFalse(f.laeuft(true, 0))
        assertEquals(1, f.doppelt(true, 0))
        assertEquals(2, f.einzeln(true, 500))
        assertEquals(4, f.doppelt(true, 900))
        // Andere Seite oder Pause beginnt neu
        assertEquals(1, f.doppelt(false, 1_000))
        assertEquals(1, f.doppelt(false, 5_000))
    }
}
