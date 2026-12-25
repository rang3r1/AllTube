package de.ranger.alltube.quelle

import java.time.OffsetDateTime

/** Kanalname und Erscheinungszeiten aus YouTubes öffentlichem RSS-Feed; die Kanalseite nennt nur „vor 3 Tagen“. */
class Kanalfeed(val kanal: String?, val zeiten: Map<String, Long>)

private val EINTRAG = Regex("<entry>.*?<yt:videoId>([^<]+)<.*?<published>([^<]+)<", RegexOption.DOT_MATCHES_ALL)
private val NAME = Regex("<name>([^<]+)<")

fun kanalfeedAus(xml: String) = Kanalfeed(
    NAME.find(xml)?.groupValues?.get(1)?.replace("&lt;", "<")?.replace("&gt;", ">")?.replace("&quot;", "\"")?.replace("&#39;", "'")?.replace("&amp;", "&"),
    EINTRAG.findAll(xml).mapNotNull { m -> runCatching { m.groupValues[1] to OffsetDateTime.parse(m.groupValues[2]).toEpochSecond() }.getOrNull() }.toMap(),
)

/** Alle Kanäle zusammen, Neuestes zuerst; ohne Zeit ans Ende. */
fun nachZeit(kanaele: List<Pair<List<Video>, Kanalfeed?>>): List<Video> = kanaele
    .flatMap { (videos, feed) -> videos.map { it.copy(kanal = it.kanal ?: feed?.kanal) to (feed?.zeiten?.get(it.id) ?: 0L) } }
    .sortedByDescending { it.second }.map { it.first }.distinctBy { it.id }
