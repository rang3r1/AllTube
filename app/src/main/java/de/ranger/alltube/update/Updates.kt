package de.ranger.alltube.update

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.util.Log
import androidx.core.content.IntentCompat
import de.ranger.alltube.AllTubeApp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

private const val NEUESTE = "https://api.github.com/repos/rang3r1/AllTube/releases/latest"

data class Update(val version: String, val code: Int, val hinweise: String, val apk: String, val groesse: Long)

/** [prozent] null = lädt nicht; [fehler] = letzter Versuch gescheitert. */
data class UpdateStand(val update: Update, val prozent: Int? = null, val fehler: Boolean = false)

/** Wie in app/build.gradle.kts; null bei anderen Tags, etwa denen des früheren Forks („v1.11.0+st32.93“). */
fun versionscode(tag: String): Int? = Regex("v(\\d+)\\.(\\d+)\\.(\\d+)").matchEntire(tag)?.destructured?.let { (x, y, z) -> x.toInt() * 10_000 + y.toInt() * 100 + z.toInt() }

/** Neuestes Release aus der GitHub-Antwort; null: nicht neuer als [aktuell] oder unbrauchbar. */
fun updateAus(json: String, aktuell: Int): Update? = runCatching {
    val r = JSONObject(json)
    val tag = r.getString("tag_name")
    val code = versionscode(tag)?.takeIf { it > aktuell } ?: return null
    val dateien = r.getJSONArray("assets")
    val apk = List(dateien.length()) { dateien.getJSONObject(it) }.first { it.getString("name").endsWith(".apk") }
    Update(tag.drop(1), code, r.optString("body").replace("\r\n", "\n").trim(), apk.getString("browser_download_url"), apk.getLong("size"))
}.getOrNull()

/** Verfügbares Update und sein Ladestand. Android prüft beim Installieren Paketname und Signatur und lässt bestätigen. */
class Updates(private val context: Context, private val aktuell: Int, private val scope: CoroutineScope, private val adresse: String = NEUESTE) {
    private val _stand = MutableStateFlow<UpdateStand?>(null)
    val stand: StateFlow<UpdateStand?> = _stand

    /** Falsch, wenn GitHub nicht geantwortet hat; dann bleibt der alte Stand stehen. Wirft nie. */
    suspend fun pruefen(): Boolean = withContext(Dispatchers.IO) {
        val json = runCatching { URL(adresse).openStream().bufferedReader().use { it.readText() } }.getOrNull() ?: return@withContext false
        val neu = updateAus(json, aktuell)
        _stand.update { alt -> if (alt?.prozent != null || alt?.update == neu) alt else neu?.let { UpdateStand(it) } }
        true
    }

    fun laden() {
        val u = _stand.value?.takeIf { it.prozent == null }?.update ?: return
        _stand.value = UpdateStand(u, prozent = 0)
        scope.launch {
            val ok = try { installieren(u); true } catch (e: CancellationException) { throw e } catch (e: Exception) { Log.w("AllTube", "Update: ${e.message}"); false }
            _stand.update { it?.copy(prozent = null, fehler = it.fehler || !ok) }
        }
    }

    /** Android hat die Installation abgelehnt. */
    fun gescheitert() = _stand.update { it?.copy(prozent = null, fehler = true) }

    private suspend fun installieren(u: Update) = withContext(Dispatchers.IO) {
        val installer = context.packageManager.packageInstaller
        // Reste abgebrochener Versuche belegen sonst Platz
        installer.mySessions.forEach { runCatching { installer.abandonSession(it.sessionId) } }
        val id = installer.createSession(PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply { setAppPackageName(context.packageName); setSize(u.groesse) })
        try {
            installer.openSession(id).use { sitzung ->
                val c = URL(u.apk).openConnection() as HttpURLConnection
                if (c.responseCode != 200) throw IOException("HTTP ${c.responseCode}")
                c.inputStream.use { ein ->
                    sitzung.openWrite("alltube.apk", 0, u.groesse).use { aus ->
                        val puffer = ByteArray(64 * 1024)
                        var geladen = 0L
                        while (true) {
                            val n = ein.read(puffer)
                            if (n < 0) break
                            aus.write(puffer, 0, n)
                            geladen += n
                            _stand.update { it?.copy(prozent = (geladen * 100 / u.groesse).toInt().coerceAtMost(100)) }
                        }
                        sitzung.fsync(aus)
                    }
                }
                // MUTABLE: Android legt Status und Bestätigungsdialog in dieses Intent
                sitzung.commit(PendingIntent.getBroadcast(context, id, Intent(context, InstallEmpfaenger::class.java), PendingIntent.FLAG_MUTABLE).intentSender)
            }
        } catch (e: Throwable) {
            runCatching { installer.abandonSession(id) }
            throw e
        }
    }
}

/** Antworten des PackageInstallers: öffnet den Bestätigungsdialog, meldet Fehler; Abbruch durch den Nutzer ist keiner. */
class InstallEmpfaenger : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION ->
                IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)?.let { context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            PackageInstaller.STATUS_SUCCESS, PackageInstaller.STATUS_FAILURE_ABORTED -> {}
            else -> (context.applicationContext as AllTubeApp).updates.gescheitert()
        }
    }
}
