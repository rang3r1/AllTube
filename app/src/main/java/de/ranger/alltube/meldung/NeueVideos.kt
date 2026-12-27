package de.ranger.alltube.meldung

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import de.ranger.alltube.AllTubeApp
import de.ranger.alltube.MainActivity
import de.ranger.alltube.R
import de.ranger.alltube.daten.Einstellungen
import de.ranger.alltube.daten.Meldewahl
import de.ranger.alltube.daten.json
import de.ranger.alltube.daten.texte
import de.ranger.alltube.daten.videoAus
import de.ranger.alltube.quelle.Video
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.URL
import java.util.concurrent.TimeUnit

private const val KANAL = "neue"
private const val GRUPPE = "neue"
private const val AUFTRAG = "neue-videos"
private const val SAMMEL = 2
private const val EINZELN = 8
private const val GEMERKT = 1_000

/**
 * [bekannt] ist null beim ersten Lauf; der meldet nichts, sonst käme der ganze Feed auf einmal. Aus demselben Grund schweigen
 * Kanäle, die nicht in [kanaele] stehen, also seit dem letzten Lauf dazugekommen sind; null heißt alle melden.
 */
fun neueVideos(feed: List<Video>, bekannt: Set<String>?, e: Einstellungen, kanaele: Set<String>? = null): List<Video> {
    if (bekannt == null || e.meldungen == Meldewahl.AUS) return emptyList()
    val stumm = e.ausgeblendet.map { it.id }.toSet()
    return feed.filter { v ->
        v.id !in bekannt && (kanaele == null || v.kanalId in kanaele) && !v.geplant && v.kanalId !in stumm && (e.meldeShorts || !v.short) && (e.meldungen == Meldewahl.ALLE || e.istLiebling(v.kanalId))
    }
}

/** Geplantes fehlt darin, damit es sich meldet, sobald es da ist. */
fun gemerkt(feed: List<Video>, bekannt: Set<String>?): List<String> = (feed.filter { !it.geplant }.map { it.id } + bekannt.orEmpty()).distinct().take(GEMERKT)

/** Lieblinge, deren alte Videos erfasst sind. Scheitert der erste Abruf eines neuen, zählt er noch nicht; sonst gälten seine alten Videos später als neu. */
fun erfassteKanaele(feed: List<Video>, lieblinge: Set<String>, bisher: Set<String>): Set<String> =
    lieblinge intersect (bisher + feed.mapNotNull { it.kanalId })

/** Fragt stündlich den Abo-Feed ab, eine Anfrage für alle Kanäle. */
class NeueVideos(context: Context, werte: WorkerParameters) : CoroutineWorker(context, werte) {
    override suspend fun doWork(): Result {
        val app = applicationContext as AllTubeApp
        if (app.einstellungen.meldungen == Meldewahl.AUS) return Result.success()
        val lieblinge = app.einstellungen.lieblinge.map { it.id }.toSet()
        var konto = false
        // Ein einzelner Liebling liefert mehr als 15 Videos; alte gälten sonst als neu
        val feed = try { konto = app.quelle.angemeldet(); if (konto) app.quelle.abos().videos else app.quelle.neuesVon(app.einstellungen.lieblinge).videos.take(15 * lieblinge.size) } catch (e: CancellationException) { throw e } catch (e: Exception) { return Result.retry() }
        if (feed.isEmpty()) return Result.success()
        val prefs = app.getSharedPreferences("meldungen", Context.MODE_PRIVATE)
        val bekannt = prefs.getString("bekannt", null)?.let { JSONArray(it).texte().toSet() }
        val gleicheQuelle = prefs.getBoolean("konto", konto) == konto
        val erfasst = prefs.getStringSet("kanaele", null).orEmpty().takeIf { gleicheQuelle }.orEmpty()
        val neu = neueVideos(feed, bekannt.takeIf { gleicheQuelle }, app.einstellungen, if (konto) null else erfasst)
        // Erst merken: Lieber eine Meldung verpassen als dieselbe stündlich wiederholen
        prefs.edit().putString("bekannt", JSONArray(gemerkt(feed, bekannt)).toString()).putBoolean("konto", konto).putStringSet("kanaele", erfassteKanaele(feed, lieblinge, erfasst)).commit()
        melden(app, neu)
        return Result.success()
    }

    companion object {
        fun planen(context: Context, e: Einstellungen) {
            val w = WorkManager.getInstance(context)
            if (e.meldungen == Meldewahl.AUS) { w.cancelUniqueWork(AUFTRAG); return }
            val auftrag = PeriodicWorkRequestBuilder<NeueVideos>(1, TimeUnit.HOURS).setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build()
            w.enqueueUniquePeriodicWork(AUFTRAG, ExistingPeriodicWorkPolicy.KEEP, auftrag)
        }
    }
}

private suspend fun melden(app: AllTubeApp, neu: List<Video>) {
    if (neu.isEmpty() || Build.VERSION.SDK_INT >= 33 && app.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
    val m = app.getSystemService(NotificationManager::class.java)
    m.createNotificationChannel(NotificationChannel(KANAL, app.getString(R.string.kanal_neue), NotificationManager.IMPORTANCE_DEFAULT))
    fun bau() = Notification.Builder(app, KANAL).setSmallIcon(R.drawable.ic_neu).setGroup(GRUPPE).setAutoCancel(true)
    neu.take(EINZELN).forEach { v ->
        val bild = bild(v.bildUrl)
        val auf = PendingIntent.getActivity(app, v.id.hashCode(), Intent(Intent.ACTION_VIEW, Uri.parse("https://youtu.be/${v.id}"), app, MainActivity::class.java).putExtra("titel", v.titel), PendingIntent.FLAG_IMMUTABLE)
        val laden = PendingIntent.getBroadcast(app, v.id.hashCode(), Intent(app, OfflineEmpfaenger::class.java).setData(Uri.parse("alltube:${v.id}")).putExtra("video", v.json().toString()), PendingIntent.FLAG_IMMUTABLE)
        val b = bau().setContentTitle(v.kanal ?: app.getString(R.string.neues_video)).setContentText(v.titel).setContentIntent(auf)
            .setStyle(if (bild != null) Notification.BigPictureStyle().bigPicture(bild).setSummaryText(v.titel) else Notification.BigTextStyle().bigText(v.titel))
        if (bild != null) b.setLargeIcon(bild)
        if (!v.live) b.addAction(Notification.Action.Builder(null as Icon?, app.getString(R.string.offline_speichern), laden).build())
        m.notify(v.id, SAMMEL, b.build())
    }
    val zeilen = Notification.InboxStyle().also { s -> neu.take(EINZELN).forEach { s.addLine("${it.kanal.orEmpty()}  ${it.titel}") } }
    val alle = PendingIntent.getActivity(app, 0, Intent(app, MainActivity::class.java).putExtra("seite", "ABOS"), PendingIntent.FLAG_IMMUTABLE)
    m.notify(SAMMEL, bau().setGroupSummary(true).setContentTitle(app.resources.getQuantityString(R.plurals.neue_videos, neu.size, neu.size)).setStyle(zeilen).setContentIntent(alle).build())
}

private suspend fun bild(url: String?): Bitmap? = withContext(Dispatchers.IO) { runCatching { URL(url).openStream().use(BitmapFactory::decodeStream) }.getOrNull() }

/** „Offline speichern“ direkt in der Benachrichtigung. */
class OfflineEmpfaenger : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as AllTubeApp
        val v = intent.getStringExtra("video")?.let { runCatching { videoAus(JSONObject(it)) }.getOrNull() } ?: return
        app.getSystemService(NotificationManager::class.java).cancel(v.id, SAMMEL)
        app.scope.launch { app.offline.speichern(v, app.einstellungen.stufe) }
    }
}
