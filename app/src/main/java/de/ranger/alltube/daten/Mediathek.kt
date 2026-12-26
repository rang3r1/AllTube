package de.ranger.alltube.daten

import de.ranger.alltube.quelle.Eintrag
import de.ranger.alltube.quelle.Kanal
import de.ranger.alltube.quelle.Playlist
import de.ranger.alltube.quelle.Video
import java.text.Collator

/** Abschnitte der Mediathek unter „Alles“, in eigener Reihenfolge. */
enum class Mediathekteil { WEITERSEHEN, PLAETZE, PLAYLISTS, OFFLINE, KANAELE, SUCHEN }
/** Die Kanäle stehen schon unter „Abos“, hier nur auf Wunsch oder über den Filter. */
val TEILE_AB_WERK = Mediathekteil.entries - Mediathekteil.KANAELE

/** STANDARD ist YouTubes Reihenfolge, bei Offline das zuletzt Gespeicherte. */
enum class Ordnung { STANDARD, ZULETZT, NAME }

fun <T : Eintrag> List<T>.geordnet(o: Ordnung, zuletzt: List<String>, name: (T) -> String): List<T> = when (o) {
    Ordnung.STANDARD -> this
    Ordnung.ZULETZT -> sortedBy { e -> zuletzt.indexOf(e.id).let { if (it < 0) Int.MAX_VALUE else it } }
    Ordnung.NAME -> Collator.getInstance().let { c -> sortedWith { a, b -> c.compare(name(a), name(b)) } }
}

const val FESTE_PLAETZE = 4
/** Später ansehen und Mag ich haben bei YouTube feste Kennungen; ihren Namen liefert die Anzeige. */
val PLAETZE_AB_WERK: List<Ziel> = listOf(Ziel.Playlistziel(Playlist("WL", "")), Ziel.Fest(Seite.OFFLINE), Ziel.Playlistziel(Playlist("LL", "")), Ziel.Fest(Seite.VERLAUF))

/** Derselbe Ort, auch wenn sich Name oder Bild geändert haben. */
fun Ziel.gleich(z: Ziel) = when (this) {
    is Ziel.Playlistziel -> z is Ziel.Playlistziel && z.playlist.id == playlist.id
    is Ziel.Kanalziel -> z is Ziel.Kanalziel && z.kanal.id == kanal.id
    else -> this == z
}

/** Belegt [platz] oder hängt an; steht [neu] schon woanders, tauschen beide. */
fun List<Ziel>.platziert(platz: Int, neu: Ziel): List<Ziel> {
    val alt = indexOfFirst { it.gleich(neu) }
    return if (platz >= size) (if (alt >= 0) this else (this + neu).take(FESTE_PLAETZE))
    else mapIndexed { i, z -> if (i == platz) neu else if (i == alt) this[platz] else z }
}

fun List<Ziel>.nutzbar(angemeldet: Boolean) = filter { angemeldet || it !is Ziel.Playlistziel || it.playlist.id !in setOf("WL", "LL") }

enum class Fundort { PLAYLISTS, OFFLINE, KANAELE, VERLAUF }

/** Sucht in allem Eigenen; Bereiche ohne Treffer fehlen. Playlists zählen nach Namen, nicht nach Inhalt. */
fun eigenes(suche: String, playlists: List<Playlist>, offline: List<Video>, kanaele: List<Kanal>, verlauf: List<Video>): List<Pair<Fundort, List<Eintrag>>> {
    if (suche.isBlank()) return emptyList()
    val worte = suche.split(' ').filter { it.isNotEmpty() }
    fun String.trifft() = worte.all { contains(it, ignoreCase = true) }
    return listOf(
        Fundort.PLAYLISTS to playlists.filter { it.titel.trifft() }, Fundort.OFFLINE to offline.filter { it.passtZu(suche) },
        Fundort.KANAELE to kanaele.filter { it.name.trifft() }, Fundort.VERLAUF to verlauf.filter { it.passtZu(suche) },
    ).map { (ort, l) -> ort to l.distinctBy { it.id } }.filter { it.second.isNotEmpty() }
}
