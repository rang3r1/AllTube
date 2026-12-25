package de.ranger.alltube.ui

import java.util.Locale

fun dauer(ms: Long): String {
    val s = ms / 1000
    return if (s >= 3600) String.format(Locale.ROOT, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60) else String.format(Locale.ROOT, "%d:%02d", s / 60, s % 60)
}

/** Ohne das Wort davor; die Beschreibung zeigt die Angabe ganz. */
fun nurDatum(t: String) = t.removePrefix("Veröffentlicht am ").removePrefix("Published on ")

private val GRUPPEN = Regex("\\d{1,3}(?:[.,\\s\u00a0\u202f]\\d{3})+|\\d+")
private val KUERZEL = Regex("(\\d+(?:[.,]\\d+)?)\\s?([KMB])")

/** „576.061“ und „5,2K“ werden „576 Tsd.“ und „5,2 Tsd.“, abgerundet wie bei YouTube. Was keine Zahl ist, bleibt. */
fun kurzzahl(t: String, sprache: Locale = Locale.getDefault()): String {
    val n = if (GRUPPEN.matches(t)) t.filter(Char::isDigit).toLongOrNull() else KUERZEL.matchEntire(t)?.destructured?.let { (z, k) ->
        (z.replace(',', '.').toBigDecimal() * (when (k) { "K" -> 1_000; "M" -> 1_000_000; else -> 1_000_000_000 }).toBigDecimal()).toLong()
    }
    if (n == null) return t
    val deutsch = sprache.language == "de"
    val (teiler, name) = when {
        n < 1_000 -> return "$n"
        n < 1_000_000 -> 1_000L to if (deutsch) " Tsd." else "K"
        n < 1_000_000_000 -> 1_000_000L to if (deutsch) " Mio." else "M"
        else -> 1_000_000_000L to if (deutsch) " Mrd." else "B"
    }
    val zehntel = n * 10 / teiler
    val komma = if (zehntel < 100 && zehntel % 10 > 0) "${if (deutsch) "," else "."}${zehntel % 10}" else ""
    return "${zehntel / 10}$komma$name"
}

/** Antippbare Stelle einer Beschreibung: Zeitmarke ([abMs]) oder Link ([url]). */
data class Marke(val von: Int, val bis: Int, val abMs: Long? = null, val url: String? = null)

private val LINK = Regex("https?://[^\\s<>\"]+")
private val ZEIT = Regex("(?<![\\d:.])(?:(\\d{1,2}):)?([0-5]?\\d):([0-5]\\d)(?![\\d:])")

fun marken(text: String): List<Marke> {
    val links = LINK.findAll(text).map { m -> m.value.trimEnd('.', ',', ')', '!', '?').let { Marke(m.range.first, m.range.first + it.length, url = it) } }.toList()
    val zeiten = ZEIT.findAll(text).filter { m -> links.none { m.range.first in it.von until it.bis } }.map { m ->
        val (h, min, s) = m.destructured
        Marke(m.range.first, m.range.last + 1, abMs = ((h.toLongOrNull() ?: 0) * 3600 + min.toLong() * 60 + s.toLong()) * 1000)
    }
    return (links + zeiten).sortedBy { it.von }
}
