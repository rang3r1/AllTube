package de.ranger.alltube.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.toSize

private const val HOECHSTZOOM = 5f
private const val FOLGE_MS = 1_000L

/** Vergrößerter Teil des Bildes; [weg] verschiebt es aus der Mitte. */
data class Ausschnitt(val zoom: Float = 1f, val weg: Offset = Offset.Zero) {
    /** Die Stelle unter den Fingern bleibt unter ihnen, und das Bild lässt sich nicht aus dem Rahmen schieben. */
    fun bewegt(faktor: Float, finger: Offset, zug: Offset, feld: Size): Ausschnitt {
        val z = (zoom * faktor).coerceIn(1f, HOECHSTZOOM)
        val c = finger - feld.center
        val w = c - (c - weg) * (z / zoom) + zug
        val x = feld.width * (z - 1) / 2
        val y = feld.height * (z - 1) / 2
        return Ausschnitt(z, Offset(w.x.coerceIn(-x, x), w.y.coerceIn(-y, y)))
    }
}

/** Zwei Finger zoomen, vergrößert verschiebt auch einer. Greift vor den übrigen Gesten zu, damit dabei weder Ton noch Vollbild anspringen. */
fun Modifier.zoombar(jetzt: () -> Ausschnitt, neu: (Ausschnitt) -> Unit) = pointerInput(Unit) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        var aktiv = false
        var strecke = Offset.Zero
        do {
            val e = awaitPointerEvent(PointerEventPass.Initial)
            val zug = e.calculatePan()
            strecke += zug
            if (e.changes.count { it.pressed } > 1 || jetzt().zoom > 1f && strecke.getDistance() >= viewConfiguration.touchSlop) aktiv = true
            if (aktiv) {
                val mitte = e.calculateCentroid()
                if (mitte != Offset.Unspecified) neu(jetzt().bewegt(e.calculateZoom(), mitte, zug, size.toSize()))
                e.changes.forEach { it.consume() }
            }
        } while (e.changes.any { it.pressed })
        // Fast zurückgezoomt heißt zurück; sonst blieben Helligkeit, Ton und Verkleinern unbemerkt gesperrt
        if (aktiv && jetzt().zoom < 1.05f) neu(Ausschnitt())
    }
}

/** Zählt Sprünge in dieselbe Richtung zusammen, solange sie dicht aufeinander folgen. */
class Sprungfolge {
    private var vor = false
    private var anzahl = 0
    private var zuletzt = 0L

    fun laeuft(vor: Boolean, ms: Long) = anzahl > 0 && vor == this.vor && ms - zuletzt < FOLGE_MS

    /** Ein Doppeltipp beginnt mit einem Sprung; danach zählt jeder Tipp. Liefert die Sprünge seit Beginn der Folge. */
    fun doppelt(vor: Boolean, ms: Long) = dazu(vor, ms, if (laeuft(vor, ms)) 2 else 1)
    fun einzeln(vor: Boolean, ms: Long) = dazu(vor, ms, 1)

    private fun dazu(vor: Boolean, ms: Long, n: Int): Int {
        anzahl = if (laeuft(vor, ms)) anzahl + n else n
        this.vor = vor
        zuletzt = ms
        return anzahl
    }
}
