package de.ranger.alltube.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.ranger.alltube.daten.Einstellungen
import de.ranger.alltube.quelle.Bewertung
import de.ranger.alltube.quelle.Details
import de.ranger.alltube.quelle.Kanal
import de.ranger.alltube.quelle.Videoquelle

/** Zeigt Bewertung und Abo sofort an und nimmt sie zurück, wenn YouTube ablehnt. Die Fehler gehen an den Aufrufer weiter. */
class Kontoaktionen(private val quelle: Videoquelle, private val einstellungen: Einstellungen, private val detailsAendern: ((Details) -> Details) -> Unit) {
    /** Null, solange noch nichts geladen ist. */
    var aboKanaele by mutableStateOf<List<Kanal>?>(null)

    /** Ohne geladene Abos nein: Doppelt abonnieren schadet nicht, gar nicht schon. */
    fun abonniert(kanalId: String) = aboKanaele?.any { it.id == kanalId } == true

    suspend fun bewerten(videoId: String, alt: Bewertung, neu: Bewertung) {
        // Nur dieses Feld und nur bei diesem Video: Bis zur Antwort kann ein anderes laufen
        fun setzen(von: Bewertung, auf: Bewertung) = detailsAendern { if (it.videoId == videoId && it.bewertung == von) it.copy(bewertung = auf) else it }
        setzen(alt, neu)
        try { quelle.bewerten(videoId, neu) } catch (e: Exception) { setzen(neu, alt); throw e }
    }

    suspend fun abonnieren(k: Kanal, an: Boolean) {
        var war = !an
        detailsAendern { if (it.kanalId == k.id) war = it.abonniert; it }
        val eintrag = aboKanaele?.firstOrNull { it.id == k.id }
        fun zeigen(abonniert: Boolean, kanal: Kanal?) {
            detailsAendern { if (it.kanalId == k.id) it.copy(abonniert = abonniert) else it }
            aboKanaele = aboKanaele?.let { l -> l.filter { it.id != k.id } + listOfNotNull(kanal) }
        }
        zeigen(an, if (an) eintrag ?: k else null)
        try { quelle.abonnieren(k.id, an) } catch (e: Exception) { zeigen(war, eintrag); throw e }
        // Erst nach dem Erfolg: Ein verlorener Liebling käme nicht von selbst zurück
        if (!an && einstellungen.istLiebling(k.id)) einstellungen.lieblingUmschalten(k)
    }
}
