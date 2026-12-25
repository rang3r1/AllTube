package de.ranger.alltube.offline

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import de.ranger.alltube.AllTubeApp
import de.ranger.alltube.MainActivity
import de.ranger.alltube.R
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val KANAL = "offline"
private const val MELDUNG = 1

/** Hält die App am Leben, solange etwas lädt, und zeigt den Fortschritt. */
class OfflineDienst : Service() {
    private val scope = MainScope()
    private var lauf: Job? = null
    private var letzterStart = 0
    private val offline get() = (application as AllTubeApp).offline

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        letzterStart = startId
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(KANAL, getString(R.string.kanal_offline), NotificationManager.IMPORTANCE_LOW))
        if (Build.VERSION.SDK_INT >= 29) startForeground(MELDUNG, meldung(), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC) else startForeground(MELDUNG, meldung())
        if (lauf?.isActive != true) lauf = scope.launch {
            val anzeige = launch {
                while (true) { delay(1_000); getSystemService(NotificationManager::class.java).notify(MELDUNG, meldung()) }
            }
            offline.abarbeiten()
            anzeige.cancel()
            // Kam inzwischen ein neuer Auftrag, gilt dessen Nummer; stopSelf mit alter Nummer ließe ihn liegen
            stopSelf(letzterStart)
        }
        return START_NOT_STICKY
    }

    /** Android 15 begrenzt Datendienste auf sechs Stunden am Tag; der Rest lädt beim nächsten Öffnen weiter. */
    override fun onTimeout(startId: Int, fgsType: Int) = stopSelf()

    override fun onDestroy() = scope.cancel()

    private fun meldung(): Notification {
        val offen = offline.videos.value.values.filter { it.stand == Ladestand.LAEDT || it.stand == Ladestand.WARTET }
        val v = offen.firstOrNull { it.stand == Ladestand.LAEDT } ?: offen.firstOrNull()
        return Notification.Builder(this, KANAL).setSmallIcon(R.drawable.ic_meldung).setOngoing(true).setOnlyAlertOnce(true)
            .setContentTitle(v?.video?.titel ?: getString(R.string.meldung_laedt))
            .setContentText(if (offen.size > 1) "${getString(R.string.meldung_laedt)} (1/${offen.size})" else getString(R.string.meldung_laedt))
            .setProgress(100, ((v?.anteil ?: 0f) * 100).toInt(), v?.stand != Ladestand.LAEDT)
            .setContentIntent(PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)).build()
    }

    companion object {
        /** Aus dem Hintergrund verbietet Android den Start; dann lädt es beim nächsten Öffnen der App weiter. */
        fun starten(context: Context) {
            runCatching { context.startForegroundService(Intent(context, OfflineDienst::class.java)) }.onFailure { Log.w("AllTube", "Dienst nicht gestartet", it) }
        }
    }
}
