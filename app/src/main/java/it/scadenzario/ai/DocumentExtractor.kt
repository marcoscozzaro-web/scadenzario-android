package it.scadenzario.ai

import it.scadenzario.data.Categoria
import it.scadenzario.data.Periodicita
import java.time.LocalDate

/** Dati che il modello riesce a leggere da un documento. Tutto è facoltativo: l'utente conferma. */
data class DatiEstratti(
    val titolo: String? = null,
    val categoria: Categoria = Categoria.ALTRO,
    val ente: String? = null,
    val importoEuro: Double? = null,
    val dataScadenza: LocalDate? = null,
    val periodicita: Periodicita = Periodicita.UNA_TANTUM,
    val rinnovoAutomatico: Boolean = false,
    val codiceAvvisoPagoPa: String? = null,
    val note: String? = null,
    val testo: String? = null,
    /** Nomi dei campi su cui il modello non è sicuro: la UI li evidenzia. */
    val campiIncerti: Set<String> = emptySet(),
)

/**
 * Estrae i dati strutturati da un documento (PDF o immagine).
 * Oggi c'è solo l'implementazione cloud; una con Gemini Nano sul dispositivo
 * può implementare la stessa interfaccia (vedi README, "Prossimi passi").
 */
interface DocumentExtractor {
    suspend fun estrai(bytes: ByteArray, mimeType: String, oggi: LocalDate = LocalDate.now()): DatiEstratti
}

/** Scrive lettere (disdette, reclami) a partire da una scadenza. */
interface LetterWriter {
    suspend fun scriviDisdetta(descrizione: String): String
}
