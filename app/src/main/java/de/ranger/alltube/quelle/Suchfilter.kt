package de.ranger.alltube.quelle

import java.io.ByteArrayOutputStream
import java.util.Base64

// Die Zahlen sind Feldnummern und Werte aus YouTubes Filter-Nachricht (Protobuf im Parameter „params“ der Suche).
enum class Sortierung(val wert: Int) { RELEVANZ(0), BEWERTUNG(1), DATUM(2), AUFRUFE(3) }
enum class Zeitraum(val wert: Int) { STUNDE(1), HEUTE(2), WOCHE(3), MONAT(4), JAHR(5) }
enum class Art(val wert: Int) { VIDEO(1), KANAL(2), PLAYLIST(3), FILM(4) }
enum class Dauer(val wert: Int) { UNTER_4(1), VON_4_BIS_20(3), UEBER_20(2) }
enum class Merkmal(val feld: Int) { HD(4), UNTERTITEL(5), LIVE(8), VIERK(14), HDR(25) }

data class Suchfilter(
    val sortierung: Sortierung = Sortierung.RELEVANZ, val zeitraum: Zeitraum? = null, val art: Art? = null,
    val dauer: Dauer? = null, val merkmale: Set<Merkmal> = emptySet(),
)

/**
 * Der fertige Wert für die Suche, null ohne Filter. Eigenbau, weil MediaServiceCore nur eine feste Tabelle kennt und jede
 * andere Kombination ohne Hinweis ungefiltert sucht.
 */
fun Suchfilter.alsParams(): String? {
    val filter = ByteArrayOutputStream().apply {
        zeitraum?.let { feld(1, it.wert) }
        art?.let { feld(2, it.wert) }
        dauer?.let { feld(3, it.wert) }
        merkmale.sortedBy { it.feld }.forEach { feld(it.feld, 1) }
    }.toByteArray()
    val alles = ByteArrayOutputStream().apply {
        if (sortierung != Sortierung.RELEVANZ) feld(1, sortierung.wert)
        if (filter.isNotEmpty()) { varint(2 shl 3 or 2); varint(filter.size); write(filter) }
    }.toByteArray()
    return if (alles.isEmpty()) null else Base64.getUrlEncoder().encodeToString(alles).replace("=", "%3D")
}

private fun ByteArrayOutputStream.feld(nummer: Int, wert: Int) { varint(nummer shl 3); varint(wert) }

private fun ByteArrayOutputStream.varint(wert: Int) {
    var v = wert
    while (v > 127) { write(v and 127 or 128); v = v ushr 7 }
    write(v)
}
