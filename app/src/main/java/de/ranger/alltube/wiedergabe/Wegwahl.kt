package de.ranger.alltube.wiedergabe

import de.ranger.alltube.quelle.Videoquelle
import de.ranger.alltube.quelle.youtube.Antwort
import kotlinx.coroutines.CancellationException
import java.util.EnumMap

/** Reihenfolge nach docs/adr/0001-wiedergabewege.md. */
enum class Weg(val client: String, val sabr: Boolean, val nurMitKonto: Boolean = false, val live: Boolean = false) {
    DIREKT("TV_DOWNGRADED", false), SABR_TV("TV", true, nurMitKonto = true), SABR_WEB("WEB", true),
    LIVE_VISION("VISIONOS", false, live = true), LIVE_VR("ANDROID_VR", false, live = true)
}

enum class Grund { NETZ, BOT, ALTER, VIDEO }

/** [text] ist YouTubes eigene Begründung. */
class NichtSpielbar(val grund: Grund, val text: String?) : Exception("$grund: $text")

class Fund(val weg: Weg, val antwort: Antwort)

/** Ein Wiedergabeversuch für die Diagnose; nie mit URL oder Token. */
data class Versuch(val zeit: Long, val videoId: String, val weg: String, val ergebnis: String)

private val BOT = Regex("\\bbot\\b", RegexOption.IGNORE_CASE)
private val ALTER = Regex("\\bage\\b|\\bAlter", RegexOption.IGNORE_CASE)
const val SPERRE_BOT_MS = 10 * 60_000L
const val SPERRE_FEHLER_MS = 2 * 60_000L

/** Sucht den ersten Weg, der ein Video hergibt. Gesperrte Wege kommen zuletzt dran statt gar nicht, sonst scheiterte jedes Video. */
class Wegwahl(private val quelle: Videoquelle, private val jetzt: () -> Long = System::currentTimeMillis) {
    private val gesperrtBis = EnumMap<Weg, Long>(Weg::class.java)
    private val _versuche = ArrayDeque<Versuch>()
    val versuche: List<Versuch> get() = synchronized(_versuche) { _versuche.toList() }

    fun notieren(videoId: String, weg: String, ergebnis: String) = synchronized(_versuche) {
        _versuche.addFirst(Versuch(jetzt(), videoId, weg, ergebnis))
        if (_versuche.size > 50) _versuche.removeLast()
    }

    fun sperren(weg: Weg, ms: Long) = synchronized(gesperrtBis) { gesperrtBis[weg] = jetzt() + ms }

    fun reihenfolge(angemeldet: Boolean, live: Boolean = false): List<Weg> = synchronized(gesperrtBis) {
        Weg.entries.filter { it.live == live && (angemeldet || !it.nurMitKonto) }.sortedBy { w -> (gesperrtBis[w] ?: 0).takeIf { it > jetzt() } ?: 0 }
    }

    /** [ausser]: Wege, die bei diesem Video schon gescheitert sind. Mit [nurDirekt] kommen nur Wege mit ladbaren Dateien infrage. */
    suspend fun finden(videoId: String, ausser: Set<Weg> = emptySet(), nurDirekt: Boolean = false, live: Boolean = false): Fund {
        var grund: NichtSpielbar? = null
        for (weg in reihenfolge(quelle.angemeldet(), live) - ausser) {
            if (nurDirekt && weg.sabr) continue
            val a = try { quelle.laden(weg.client, videoId) } catch (e: CancellationException) { throw e } catch (e: Exception) { null }
            val text = a?.status
            when {
                a == null -> { notieren(videoId, weg.name, "keine Antwort"); if (grund == null) grund = NichtSpielbar(Grund.NETZ, null) }
                a.spielbar && a.live && !live && !nurDirekt -> return finden(videoId, ausser, live = true)
                a.spielbar && a.brauchbar(weg) -> return Fund(weg, a)
                text != null && BOT.containsMatchIn(text) -> {
                    sperren(weg, SPERRE_BOT_MS)
                    notieren(videoId, weg.name, "Bot-Prüfung")
                    grund = NichtSpielbar(Grund.BOT, text)
                }
                else -> {
                    notieren(videoId, weg.name, text ?: "keine Formate")
                    // Eine Bot-Prüfung sagt mehr als die Absage des nächsten Wegs
                    if (grund?.grund != Grund.BOT) grund = NichtSpielbar(if (text != null && ALTER.containsMatchIn(text)) Grund.ALTER else Grund.VIDEO, text)
                }
            }
        }
        throw grund ?: NichtSpielbar(Grund.VIDEO, null)
    }

    private fun Antwort.brauchbar(weg: Weg) = when {
        live -> weg.live && hlsUrl != null
        weg.sabr -> sabrUrl != null
        else -> formate.any { it.url != null }
    }
}
