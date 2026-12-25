package de.ranger.alltube.sprache

import de.ranger.alltube.quelle.youtube.Antwort
import de.ranger.alltube.quelle.youtube.Formatangabe
import de.ranger.alltube.quelle.youtube.Untertitel

/** [nie]: Sprachen, die im Original bleiben. Alles andere wird nach [ziel] übersetzt, mit [synchron] lieber als Ton denn als Untertitel. */
data class Sprachwahl(val an: Boolean = true, val nie: Set<String> = setOf("de", "en"), val ziel: String = "en", val synchron: Boolean = true)

enum class Tonart { ORIGINAL, SYNCHRON, AUTOMATISCH }
/** [id] ist YouTubes Kennung, null beim einzigen Ton eines Videos. */
data class Tonspur(val id: String?, val sprache: String?, val art: Tonart)

/** „en-US“ und „en“ sind dieselbe Sprache; „iw“ ist der alte Code für Hebräisch. */
fun sprachcode(s: String?): String? = s?.lowercase()?.takeWhile { it.isLetter() }?.ifEmpty { null }?.let { if (it == "iw") "he" else it }

/** YouTube hängt die Art als Zahl an: „en-US.4“ Original, „.3“ vom Kanal synchronisiert, „.10“ automatisch synchronisiert. */
fun Formatangabe.tonspur(): Tonspur = Tonspur(tonspurId, sprachcode(tonspurId), when (tonspurId?.substringAfterLast('.')) {
    "3" -> Tonart.SYNCHRON
    "10" -> Tonart.AUTOMATISCH
    else -> if (synchronisiert) Tonart.AUTOMATISCH else Tonart.ORIGINAL
})

fun Antwort.tonspuren(): List<Tonspur> = formate.filter { it.ton }.map { it.tonspur() }.distinct().sortedWith(compareBy({ it.art }, { it.sprache }))

/** Bei nur einer Tonspur nennt YouTube keine Sprache; dann verrät sie die automatische Mitschrift. */
fun Antwort.originalsprache(): String? = tonspuren().firstOrNull { it.art == Tonart.ORIGINAL }?.sprache
    ?: untertitel.firstOrNull { it.automatisch && !it.uebersetzt }?.let { sprachcode(it.sprache) }

/** [ton] null heißt Original. [untertitel] der Reihe nach versuchen; leer heißt keine. */
data class Fassung(val ton: Tonspur?, val untertitel: List<Untertitel>)

/** Untertitel in [ziel]: vom Kanal geschrieben, dann mitgeschrieben, dann von YouTube übersetzt. */
fun Antwort.untertitelNach(ziel: String): List<Untertitel> =
    untertitel.filter { sprachcode(it.sprache) == ziel }.sortedWith(compareBy({ it.uebersetzt }, { it.automatisch }))

/** Nur was YouTube selbst anbietet. Ohne Angebot oder bei unbekannter Sprache bleibt das Original. */
fun fassung(a: Antwort, w: Sprachwahl): Fassung {
    val original = Fassung(null, emptyList())
    val sprache = a.originalsprache() ?: return original
    if (!w.an || sprache in w.nie || sprache == w.ziel) return original
    val ton = if (w.synchron) a.tonspuren().filter { it.art != Tonart.ORIGINAL && it.sprache == w.ziel }.minByOrNull { it.art } else null
    return if (ton != null) Fassung(ton, emptyList()) else Fassung(null, a.untertitelNach(w.ziel))
}
