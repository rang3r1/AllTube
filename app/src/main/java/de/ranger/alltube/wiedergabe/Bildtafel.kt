package de.ranger.alltube.wiedergabe

/** Kachel [spalte]/[zeile] auf dem Bogen [url], der [spalten] mal [zeilen] Bilder zeigt. */
data class Kachel(val url: String, val spalte: Int, val zeile: Int, val spalten: Int, val zeilen: Int, val breite: Int, val hoehe: Int)

/** Vorschaubilder der Zeitleiste. Bauplan: „url|stufe|stufe…“, jede Stufe „breite#höhe#anzahl#spalten#zeilen#msJeBild#name#sigh“. */
class Bildtafel private constructor(private val url: String, private val stufe: Int, private val w: List<String>, private val dauerMs: Long) {
    private val anzahl = w[2].toInt()
    private val spalten = w[3].toInt()
    private val zeilen = w[4].toInt()
    // Kurze Videos nennen 0 ms je Bild; dann verteilen sich die Bilder über die ganze Länge
    private val jeBild = w[5].toLong().takeIf { it > 0 } ?: (dauerMs / anzahl).coerceAtLeast(1)

    fun bei(ms: Long): Kachel {
        val n = (ms / jeBild).toInt().coerceIn(0, anzahl - 1)
        val jeBogen = spalten * zeilen
        val adresse = url.replace("\$L", "$stufe").replace("\$N", w[6]).replace("\$M", "${n / jeBogen}")
        val mitSigh = if ("sigh=" in adresse) adresse else "$adresse${if ('?' in adresse) "&" else "?"}sigh=${w[7]}"
        return Kachel(mitSigh, n % jeBogen % spalten, n % jeBogen / spalten, spalten, zeilen, w[0].toInt(), w[1].toInt())
    }

    companion object {
        /** Null, wenn YouTube keinen oder einen unbekannten Bauplan schickt. */
        fun aus(plan: String?, dauerMs: Long): Bildtafel? = runCatching {
            val teile = plan!!.split('|')
            val stufe = teile.lastIndex - 1
            val w = teile.last().split('#')
            require(stufe >= 0 && w.size >= 8 && w.take(5).all { it.toInt() > 0 })
            Bildtafel(teile.first(), stufe, w, dauerMs)
        }.getOrNull()
    }
}
