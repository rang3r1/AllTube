package de.ranger.alltube.ui

import java.util.Locale

fun dauer(ms: Long): String {
    val s = ms / 1000
    return if (s >= 3600) String.format(Locale.ROOT, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60) else String.format(Locale.ROOT, "%d:%02d", s / 60, s % 60)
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
