package de.ranger.alltube.quelle

import java.net.URLDecoder

/** Was ein geteilter oder angetippter YouTube-Link meint. */
sealed interface Link {
    data class Zuvideo(val id: String, val abMs: Long? = null) : Link
    data class Zukanal(val id: String) : Link
    data class Zuplaylist(val id: String) : Link
}

private val ADRESSE = Regex("""https?://(?:www\.|m\.|music\.)?(youtube\.com|youtu\.be|youtube-nocookie\.com)(/[^?#\s]*)?(?:\?([^#\s]*))?""", RegexOption.IGNORE_CASE)
private val VIDEO_ID = Regex("[A-Za-z0-9_-]{11}")

/** Findet den ersten YouTube-Link in [text]; null, wenn keiner da ist oder er auf nichts Darstellbares zeigt. */
fun linkAus(text: String): Link? {
    val (host, pfad, frage) = ADRESSE.find(text)?.destructured ?: return null
    val teile = pfad.split('/').filter { it.isNotEmpty() }
    val werte = frage.split('&').mapNotNull { p -> p.split('=', limit = 2).takeIf { it.size == 2 }?.let { it[0] to it[1] } }.toMap()
    fun video(id: String?) = id?.takeIf { VIDEO_ID.matches(it) }?.let { Link.Zuvideo(it, zeit(werte["t"] ?: werte["start"])) }
    if (host.equals("youtu.be", true)) return video(teile.firstOrNull())
    val erster = teile.firstOrNull().orEmpty()
    return when {
        erster == "watch" -> video(werte["v"])
        erster in setOf("shorts", "live", "embed", "v") -> video(teile.getOrNull(1))
        erster == "playlist" -> werte["list"]?.let { Link.Zuplaylist(it) }
        erster == "channel" -> teile.getOrNull(1)?.let { Link.Zukanal(it) }
        erster.startsWith("@") -> Link.Zukanal(runCatching { URLDecoder.decode(erster, "UTF-8") }.getOrDefault(erster))
        else -> null
    }
}

/** „90“, „90s“ oder „1h2m3s“. */
private fun zeit(t: String?): Long? {
    if (t.isNullOrEmpty()) return null
    t.toLongOrNull()?.let { return it * 1000 }
    val (h, m, s) = Regex("(?:(\\d+)h)?(?:(\\d+)m)?(?:(\\d+)s)?").matchEntire(t)?.destructured ?: return null
    return ((h.toLongOrNull() ?: 0) * 3600 + (m.toLongOrNull() ?: 0) * 60 + (s.toLongOrNull() ?: 0)) * 1000
}
