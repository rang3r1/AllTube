package de.ranger.alltube.quelle.youtube

/** Ein Format eines Videos; [url] fehlt, wenn YouTube es nur über SABR ausliefert. */
data class Formatangabe(
    val itag: Int, val mime: String, val url: String?, val bitrate: Int, val breite: Int, val hoehe: Int, val fps: Int,
    val lmt: Long, val xtags: String?, val tonspurId: String?, val sprache: String?, val drc: Boolean,
    /** Bytebereiche „von-bis“ für Kopf und Index; ohne sie lässt sich nicht segmentweise laden. */
    val init: String?, val index: String?,
    /** Dateigröße, 0 wenn unbekannt. */
    val bytes: Long = 0,
) {
    /** Danach benennt YouTube die Qualität: „1080p“ ist hochkant 1080 breit und 1920 hoch. */
    val kurzeSeite get() = if (breite > 0) minOf(breite, hoehe) else hoehe
    val ton get() = mime.startsWith("audio/")
    /** Synchronisierte Fassungen; das Original trägt dieses Merkmal nicht. */
    val synchronisiert get() = xtags?.let { "acont=dubbed" in it || "acont=secondary" in it } == true
}

/** [automatisch]: von YouTube mitgeschrieben. [uebersetzt]: aus einer anderen Spur maschinell übersetzt. */
data class Untertitel(val url: String, val sprache: String, val name: String, val automatisch: Boolean, val uebersetzt: Boolean)

/** Was YouTube einem Client zu einem Video antwortet. */
data class Antwort(
    val client: String, val status: String?, val spielbar: Boolean, val dauerMs: Long, val live: Boolean,
    val formate: List<Formatangabe>, val hlsUrl: String?, val sabrUrl: String?, val sabrKonfig: String?, val poToken: String?,
    val clientName: String, val clientVersion: String, val userAgent: String,
    val osName: String?, val osVersion: String?, val videoId: String,
    val untertitel: List<Untertitel> = emptyList(),
    /** Titel, wie ihn der Kanal geschrieben hat; YouTube übersetzt ihn sonst nach der Gerätesprache. */
    val originaltitel: String? = null,
    /** YouTubes Bauplan der Vorschaubilder für die Zeitleiste. */
    val bildtafel: String? = null,
)
