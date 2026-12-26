package de.ranger.alltube.daten

import de.ranger.alltube.quelle.Kanal

/** Was sich in der Hilfe üben lässt. */
enum class Geste { DOPPELT, HALTEN, HOCH, RUNTER, SPULEN }

enum class TippArt { LIEBLING, GESTEN, THEMA }

/** Hinweis auf der Startseite. Jeder steht da, bis er beantwortet ist, danach nie wieder; der nächste kommt frühestens am Folgetag. */
sealed class Tipp(val art: TippArt) {
    data class Liebling(val kanal: Kanal) : Tipp(TippArt.LIEBLING)
    data object Gesten : Tipp(TippArt.GESTEN)
    data object Thema : Tipp(TippArt.THEMA)
}

/** [heute] zählt Tage, egal ab wann. */
fun tipp(e: Einstellungen, gesehen: Collection<Gesehen>, heute: Int): Tipp? {
    if (heute <= e.tippTag) return null
    val oft = gesehen.map { it.video }.filter { it.kanalId != null && !it.kanal.isNullOrBlank() && !e.istLiebling(it.kanalId) }
        .groupBy { it.kanalId!! }.maxByOrNull { it.value.size }?.takeIf { it.value.size >= 3 }
    return listOfNotNull(
        oft?.let { (id, l) -> Tipp.Liebling(Kanal(id, l.first().kanal!!)) },
        Tipp.Gesten.takeIf { gesehen.size >= 5 },
        Tipp.Thema.takeIf { gesehen.size >= 10 && e.themen.none { it is Startthema.Benannt } },
    ).firstOrNull { it.art !in e.tippsWeg }
}
