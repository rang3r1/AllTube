package de.ranger.alltube.nachweis

import android.util.Log
import de.ranger.alltube.quelle.Art
import de.ranger.alltube.quelle.Dauer
import de.ranger.alltube.quelle.Merkmal
import de.ranger.alltube.quelle.Sortierung
import de.ranger.alltube.quelle.Suchfilter
import de.ranger.alltube.quelle.Zeitraum
import de.ranger.alltube.quelle.alsParams
import de.ranger.alltube.quelle.youtube.YtZugang
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test

/** N4: Beachtet YouTube die selbst gebauten Filterwerte? Schreibt je Filter die Treffer ohne Titel ins Log. */
class FilterMessung {
    private val v = Suchfilter(art = Art.VIDEO)

    private val faelle: Map<String, Suchfilter> = buildMap {
        put("ohne", Suchfilter())
        Art.entries.forEach { put("art-$it", Suchfilter(art = it)) }
        Zeitraum.entries.forEach { put("zeit-$it", v.copy(zeitraum = it)) }
        Dauer.entries.forEach { put("dauer-$it", v.copy(dauer = it)) }
        Merkmal.entries.forEach { put("merkmal-$it", v.copy(merkmale = setOf(it))) }
        Sortierung.entries.drop(1).forEach { put("sort-$it", v.copy(sortierung = it)) }
        // Diese Kombinationen kennt die Tabelle von MediaServiceCore nicht
        put("kombi-jahr-ueber20-aufrufe", v.copy(sortierung = Sortierung.AUFRUFE, zeitraum = Zeitraum.JAHR, dauer = Dauer.UEBER_20))
        put("kombi-woche-unter4-datum", v.copy(sortierung = Sortierung.DATUM, zeitraum = Zeitraum.WOCHE, dauer = Dauer.UNTER_4))
        put("kombi-monat-4bis20-4k", v.copy(zeitraum = Zeitraum.MONAT, dauer = Dauer.VON_4_BIS_20, merkmale = setOf(Merkmal.VIERK)))
        put("kombi-ueber20-aufrufe", v.copy(sortierung = Sortierung.AUFRUFE, dauer = Dauer.UEBER_20))
        put("kombi-playlist-aufrufe", Suchfilter(sortierung = Sortierung.AUFRUFE, art = Art.PLAYLIST))
    }

    @Test fun filter() = runBlocking {
        for ((name, f) in faelle) {
            val zeile = runCatching {
                YtZugang.suche("news", f.alsParams()).take(20).joinToString(";") { "${it.art}~${it.dauerMs / 1000}~${it.zusatz}~${it.live}~${it.videoId}" }
            }.getOrElse { "Fehler ${it.javaClass.simpleName}" }
            // Eine Logzeile fasst rund 4000 Zeichen
            Log.i("AllTube", "FILTER|$name|${zeile.take(3800)}")
            delay(3_000)
        }
    }

    @Test fun suchwortMitAnfuehrungszeichen() = runBlocking {
        assertTrue(YtZugang.suche("\"hello world\" c:\\test", null).isNotEmpty())
    }
}
