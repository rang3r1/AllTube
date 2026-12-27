package de.ranger.alltube.wiedergabe

import de.ranger.alltube.quelle.Abschnitt
import de.ranger.alltube.quelle.Video

/** Warteschlange; [index] ist das laufende Video. */
data class Schlange(val videos: List<Video> = emptyList(), val index: Int = 0) {
    val naechstes get() = videos.getOrNull(index + 1)
    val voriges get() = videos.getOrNull(index - 1)

    /** Springt zu [v] oder fügt es hinter dem laufenden ein; Früheres bleibt für „Zurück“ stehen. */
    fun zu(v: Video): Schlange {
        val da = videos.indexOfFirst { it.id == v.id }
        if (da >= 0) return copy(index = da)
        if (videos.isEmpty()) return Schlange(listOf(v))
        // Nicht unbegrenzt wachsen lassen: vom Alten fällt das Älteste weg
        val frueher = videos.take(index + 1).takeLast(100)
        return Schlange(frueher + v + videos.drop(index + 1), frueher.size)
    }

    /** Der später geladene Rest einer Playlist. [mischen] verteilt ihn unter alles, was noch kommt. */
    fun nachgereicht(rest: List<Video>, mischen: Boolean): Schlange {
        val neu = rest.filter { r -> videos.none { it.id == r.id } }
        return if (mischen) copy(videos = videos.take(index + 1) + (videos.drop(index + 1) + neu).shuffled()) else copy(videos = videos + neu)
    }

    /** [gleich]: direkt nach dem laufenden, sonst ans Ende. */
    fun mit(v: Video, gleich: Boolean): Schlange {
        val hier = videos.getOrNull(index) ?: return Schlange(listOf(v))
        if (hier.id == v.id) return this
        val ohne = videos.filter { it.id != v.id }
        val i = ohne.indexOf(hier)
        return Schlange(if (gleich) ohne.take(i + 1) + v + ohne.drop(i + 1) else ohne + v, i)
    }

    fun ohne(v: Video): Schlange {
        val i = videos.indexOfFirst { it.id == v.id }
        return if (i < 0 || i == index) this else Schlange(videos.filterIndexed { n, _ -> n != i }, if (i < index) index - 1 else index)
    }
}

/** Wohin es ab [ms] geht, wenn dort ein Abschnitt läuft; aneinandergrenzende zusammen. */
fun List<Abschnitt>.sprungziel(ms: Long): Long? {
    var ziel = ms
    while (true) ziel = firstOrNull { ziel >= it.vonMs && ziel < it.bisMs - 300 }?.bisMs ?: break
    return ziel.takeIf { it != ms }
}
