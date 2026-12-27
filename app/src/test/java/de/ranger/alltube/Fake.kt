package de.ranger.alltube

import android.content.SharedPreferences
import de.ranger.alltube.quelle.*
import de.ranger.alltube.quelle.youtube.Antwort
import de.ranger.alltube.quelle.youtube.Formatangabe
import kotlinx.coroutines.flow.emptyFlow

fun format(itag: Int, mime: String, url: String?, hoehe: Int = 0, bytes: Long = 0, lmt: Long = 1) =
    Formatangabe(itag, mime, url, 1000, hoehe * 16 / 9, hoehe, 30, lmt, null, null, null, false, "0-1", "2-3", bytes)

fun antwort(formate: List<Formatangabe> = emptyList(), status: String? = null, sabr: String? = null, live: Boolean = false, hls: String? = null) =
    Antwort("X", status, status == null, 60_000, live, formate, hls, sabr, sabr, null, "X", "1", "agent", null, null, "id")

/** Nur [laden] und das Gesetzte antworten; alles andere ist leer. Aufrufe mit Wirkung stehen in [getan]. */
open class FakeQuelle(var konto: Boolean = true, val antworten: (String) -> Antwort? = { null }) : Videoquelle {
    val gefragt = mutableListOf<String>()
    val getan = mutableListOf<String>()
    var feed = Liste(emptyList())
    override suspend fun bereich(b: Bereich) = Liste(emptyList())
    override suspend fun themen() = emptyList<Reiter>()
    override suspend fun suche(text: String, filter: Suchfilter) = Liste(emptyList())
    override suspend fun weiter(l: Liste) = Liste(emptyList())
    override suspend fun suchvorschlaege(text: String) = emptyList<String>()
    override suspend fun details(id: String): Details? = null
    override suspend fun laden(client: String, id: String): Antwort? { gefragt += client; return antworten(client) }
    override suspend fun abos() = feed
    override suspend fun neuesVon(kanaele: List<de.ranger.alltube.quelle.Kanal>) = feed
    override suspend fun kanaele() = emptyList<Kanal>()
    override suspend fun verlauf() = Liste(emptyList())
    override suspend fun playlists() = emptyList<Playlist>()
    override suspend fun playlist(id: String) = Liste(emptyList())
    override suspend fun kanal(id: String) = emptyList<Reiter>()
    override suspend fun kanalVon(handle: String): String? = null
    override suspend fun kanalangaben(id: String): Kanalangaben? = null
    override suspend fun kanalVideos(id: String, sortierung: Kanalsortierung) = Liste(emptyList())
    override suspend fun kanalsuche(id: String, text: String) = Liste(emptyList())
    override suspend fun kommentare(schluessel: String) = Kommentare(emptyList(), null)
    override fun chat(schluessel: String) = emptyFlow<Chatzeile>()
    override suspend fun abschnitte(id: String, arten: Set<Abschnittsart>) = emptyList<Abschnitt>()
    override suspend fun dislikes(id: String): String? = null
    override suspend fun sachtitel(id: String): String? = null
    override suspend fun originaltitel(id: String): String? = null
    override suspend fun bewerten(id: String, b: Bewertung) { getan += "$b $id" }
    override suspend fun abonnieren(kanalId: String, an: Boolean) { getan += "abo $kanalId $an" }
    override suspend fun glocke(g: Glocke) { getan += "glocke ${g.titel}" }
    override suspend fun position(id: String, sekunden: Float) { getan += "position $id" }
    override suspend fun keinInteresse(schluessel: String) { getan += "nein $schluessel" }
    override suspend fun verlaufLeeren() { getan += "leeren" }
    override suspend fun playlistwahl(videoId: String) = emptyList<Playlistwahl>()
    override suspend fun inPlaylist(playlistId: String, videoId: String, drin: Boolean) { getan += "$playlistId $videoId $drin" }
    override suspend fun playlistAnlegen(name: String, videoId: String?) { getan += "neu $name" }
    override suspend fun playlistUmbenennen(id: String, name: String) { getan += "name $id $name" }
    override suspend fun playlistLoeschen(id: String) { getan += "weg $id" }
    override suspend fun angemeldet() = konto
    override suspend fun konten() = emptyList<Konto>()
    override suspend fun kontoWaehlen(id: Int) {}
    override suspend fun kontoEntfernen(id: Int) {}
    override fun anmelden() = emptyFlow<String>()
}

/** SharedPreferences im Speicher; nur Texte, mehr nutzt die App nicht. */
class FakePrefs(val werte: MutableMap<String, String> = mutableMapOf()) : SharedPreferences {
    override fun getString(key: String, defValue: String?) = werte[key] ?: defValue
    override fun getAll() = werte
    override fun contains(key: String) = key in werte
    override fun getStringSet(key: String, d: MutableSet<String>?) = d
    override fun getInt(key: String, d: Int) = d
    override fun getLong(key: String, d: Long) = d
    override fun getFloat(key: String, d: Float) = d
    override fun getBoolean(key: String, d: Boolean) = d
    override fun registerOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) {}
    override fun unregisterOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) {}
    override fun edit() = object : SharedPreferences.Editor {
        override fun putString(key: String, value: String?) = apply { if (value == null) werte -= key else werte[key] = value }
        override fun remove(key: String) = apply { werte -= key }
        override fun clear() = apply { werte.clear() }
        override fun putStringSet(key: String, v: MutableSet<String>?) = this
        override fun putInt(key: String, v: Int) = this
        override fun putLong(key: String, v: Long) = this
        override fun putFloat(key: String, v: Float) = this
        override fun putBoolean(key: String, v: Boolean) = this
        override fun commit() = true
        override fun apply() {}
    }
}
