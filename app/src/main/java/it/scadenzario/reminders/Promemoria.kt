package it.scadenzario.reminders

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import it.scadenzario.ScadenzarioApp
import it.scadenzario.data.Stato
import it.scadenzario.data.Scadenza
import it.scadenzario.ui.MainActivity
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit

/**
 * Pianifica un promemoria per ogni giorno di preavviso, alle 9:00.
 * WorkManager basta per il prototipo; per le scadenze critiche il documento
 * di progetto prevede AlarmManager con allarmi esatti.
 */
object Promemoria {

    private val ORA_AVVISO: LocalTime = LocalTime.of(9, 0)

    fun pianifica(context: Context, scadenza: Scadenza) {
        val wm = WorkManager.getInstance(context)
        cancella(context, scadenza.id)
        if (scadenza.stato == Stato.FATTO) return

        val adesso = LocalDateTime.now()
        for (giorni in scadenza.preavvisi + 0) {
            val quando = scadenza.dataScadenza.minusDays(giorni.toLong()).atTime(ORA_AVVISO)
            if (!quando.isAfter(adesso)) continue
            val ritardo = Duration.between(adesso, quando)
            val richiesta = OneTimeWorkRequestBuilder<PromemoriaWorker>()
                .setInitialDelay(ritardo)
                .setInputData(workDataOf(KEY_ID to scadenza.id, KEY_GIORNI to giorni))
                .addTag(tag(scadenza.id))
                .build()
            wm.enqueueUniqueWork("${tag(scadenza.id)}-$giorni", ExistingWorkPolicy.REPLACE, richiesta)
        }
    }

    fun cancella(context: Context, id: Long) {
        WorkManager.getInstance(context).cancelAllWorkByTag(tag(id))
    }

    private fun tag(id: Long) = "scadenza-$id"

    internal const val KEY_ID = "id"
    internal const val KEY_GIORNI = "giorni"
}

class PromemoriaWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val id = inputData.getLong(Promemoria.KEY_ID, -1)
        val app = applicationContext as ScadenzarioApp
        val scadenza = app.database.scadenzaDao().trova(id) ?: return Result.success()
        if (scadenza.stato == Stato.FATTO) return Result.success()

        val giorni = ChronoUnit.DAYS.between(java.time.LocalDate.now(), scadenza.dataScadenza)
        val quando = when {
            giorni <= 0L -> "scade oggi"
            giorni == 1L -> "scade domani"
            else -> "scade tra $giorni giorni"
        }
        val importo = scadenza.importoCentesimi?.let { " · %.2f €".format(it / 100.0) } ?: ""

        val apri = PendingIntent.getActivity(
            applicationContext,
            id.toInt(),
            Intent(applicationContext, MainActivity::class.java)
                .putExtra(MainActivity.EXTRA_SCADENZA_ID, id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notifica = NotificationCompat.Builder(applicationContext, ScadenzarioApp.CHANNEL_SCADENZE)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(scadenza.titolo)
            .setContentText("$quando$importo")
            .setContentIntent(apri)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        mostra(id.toInt(), notifica)
        return Result.success()
    }

    // Sotto Android 13 il permesso non esiste: conta solo se le notifiche sono attive.
    @SuppressLint("MissingPermission")
    private fun mostra(id: Int, notifica: android.app.Notification) {
        val manager = NotificationManagerCompat.from(applicationContext)
        val permesso = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (permesso && manager.areNotificationsEnabled()) manager.notify(id, notifica)
    }
}
