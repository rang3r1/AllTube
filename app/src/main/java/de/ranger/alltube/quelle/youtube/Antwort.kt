package de.ranger.alltube.quelle.youtube

import de.ranger.alltube.quelle.Art

/** Ein Suchtreffer; [zusatz] ist YouTubes Unterzeile, etwa Aufrufe und Alter. */
data class Treffer(val videoId: String?, val art: Art?, val titel: String, val dauerMs: Long, val zusatz: String, val live: Boolean, val bildUrl: String?)

/** Ein Format eines Videos; [url] fehlt, wenn YouTube es nur über SABR ausliefert. */
data class Formatangabe(
    val itag: Int, val mime: String, val url: String?, val bitrate: Int, val breite: Int, val hoehe: Int, val fps: Int,
    val lmt: Long, val xtags: String?, val tonspurId: String?, val sprache: String?, val drc: Boolean,
    /** Bytebereiche „von-bis“ für Kopf und Index; ohne sie lässt sich nicht segmentweise laden. */
    val init: String?, val index: String?,
    /** Dateigröße, 0 wenn unbekannt. */
    val bytes: Long = 0,
) {
    val ton get() = mime.startsWith("audio/")
    /** Synchronisierte Fassungen; das Original trägt dieses Merkmal nicht. */
    val synchronisiert get() = xtags?.let { "acont=dubbed" in it || "acont=secondary" in it } == true
}

/** Was YouTube einem Client zu einem Video antwortet. */
data class Antwort(
    val client: String, val status: String?, val spielbar: Boolean, val dauerMs: Long, val live: Boolean,
    val formate: List<Formatangabe>, val hlsUrl: String?, val sabrUrl: String?, val sabrKonfig: String?, val poToken: String?,
    val clientName: String, val clientVersion: String, val userAgent: String,
    val osName: String?, val osVersion: String?, val videoId: String,
)
