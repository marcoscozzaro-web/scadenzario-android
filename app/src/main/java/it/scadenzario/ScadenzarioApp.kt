package it.scadenzario

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import it.scadenzario.ai.DocumentExtractor
import it.scadenzario.ai.GeminiExtractor
import it.scadenzario.ai.GeminiLetterWriter
import it.scadenzario.ai.LetterWriter
import it.scadenzario.data.AppDatabase

/** Contenitore delle dipendenze (DI manuale: per un prototipo basta). */
class ScadenzarioApp : Application() {

    val database: AppDatabase by lazy { AppDatabase.create(this) }
    val extractor: DocumentExtractor by lazy { GeminiExtractor() }
    val letterWriter: LetterWriter by lazy { GeminiLetterWriter() }

    override fun onCreate() {
        super.onCreate()
        val channel = NotificationChannel(
            CHANNEL_SCADENZE,
            "Scadenze",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply { description = "Promemoria delle scadenze in arrivo" }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    companion object {
        const val CHANNEL_SCADENZE = "scadenze"
    }
}
