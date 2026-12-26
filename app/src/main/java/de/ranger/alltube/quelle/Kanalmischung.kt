package de.ranger.alltube.quelle

private const val TAG = 86400L
// \s kennt unter Java kein geschütztes Leerzeichen
private val ALTER = Regex("""vor[\s\u00A0]+(\d+)[\s\u00A0]+(\p{L}+)|(\d+)[\s\u00A0]+(\p{L}+)[\s\u00A0]+ago""", RegexOption.IGNORE_CASE)
private val EINHEITEN = listOf(
    "sek" to 1L, "sec" to 1L, "min" to 60L, "stunde" to 3600L, "hour" to 3600L, "tag" to TAG, "day" to TAG,
    "woche" to 7 * TAG, "week" to 7 * TAG, "monat" to 30 * TAG, "month" to 30 * TAG, "jahr" to 365 * TAG, "year" to 365 * TAG,
)

/** Aus „935.999 Aufrufe • vor 4 Tagen“ oder „4 days ago“. shortcut: nur Deutsch und Englisch, bei weiteren App-Sprachen ergänzen. */
fun alterInSekunden(zusatz: String): Long? {
    val (zahlDe, einheitDe, zahlEn, einheitEn) = ALTER.findAll(zusatz).lastOrNull()?.destructured ?: return null
    val einheit = (einheitDe + einheitEn).lowercase()
    val sekunden = EINHEITEN.firstOrNull { einheit.startsWith(it.first) }?.second ?: return null
    return (zahlDe + zahlEn).toLongOrNull()?.times(sekunden)
}

/** Alle Kanäle zusammen, Neuestes zuerst. Je Kanal kommen die Videos schon sortiert an; ohne Angabe gilt das Alter des Vorgängers. */
fun nachAlter(kanaele: List<Pair<Kanal, List<Video>>>): List<Video> = kanaele.flatMap { (k, videos) ->
    var alter = Long.MAX_VALUE
    videos.map { v ->
        alter = if (v.live) 0 else alterInSekunden(v.zusatz) ?: alter
        v.copy(kanal = k.name, kanalId = k.id, zusatz = if (k.name in v.zusatz) v.zusatz else "${k.name} • ${v.zusatz}") to alter
    }
}.sortedBy { it.second }.map { it.first }.distinctBy { it.id }
