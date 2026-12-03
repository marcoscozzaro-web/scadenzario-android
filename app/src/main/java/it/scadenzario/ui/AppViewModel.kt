package it.scadenzario.ui

import android.app.Application
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import it.scadenzario.ScadenzarioApp
import it.scadenzario.ai.DatiEstratti
import it.scadenzario.data.Categoria
import it.scadenzario.data.Periodicita
import it.scadenzario.data.Scadenza
import it.scadenzario.data.Stato
import it.scadenzario.reminders.Promemoria
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.UUID
import kotlin.math.roundToLong

val FORMATO_DATA: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")

/** Stato della schermata di conferma: campi come testo, modificabili dall'utente. */
data class Bozza(
    val inAnalisi: Boolean = false,
    val errore: String? = null,
    val filePath: String? = null,
    val mimeType: String? = null,
    val titolo: String = "",
    val categoria: Categoria = Categoria.ALTRO,
    val ente: String = "",
    val importo: String = "",
    val data: String = "",
    val periodicita: Periodicita = Periodicita.UNA_TANTUM,
    val rinnovoAutomatico: Boolean = false,
    val codiceAvviso: String = "",
    val note: String = "",
    val testo: String? = null,
    val incerti: Set<String> = emptySet(),
) {
    val dataValida: LocalDate?
        get() = runCatching { LocalDate.parse(data.trim(), FORMATO_DATA) }.getOrNull()
    val importoCentesimi: Long?
        get() = importo.trim()
            .let { if (',' in it) it.replace(".", "").replace(",", ".") else it }
            .toDoubleOrNull()
            ?.let { (it * 100).roundToLong() }
}

class AppViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as ScadenzarioApp
    private val dao = app.database.scadenzaDao()

    val ricerca = MutableStateFlow("")

    val scadenze: StateFlow<List<Scadenza>> =
        combine(dao.osservaTutte(), ricerca) { lista, q ->
            if (q.isBlank()) lista else {
                val parole = q.lowercase().split(" ").filter { it.isNotBlank() }
                lista.filter { s ->
                    val testo = listOfNotNull(s.titolo, s.ente, s.note, s.testoEstratto, s.categoria.etichetta)
                        .joinToString(" ").lowercase()
                    parole.all { it in testo }
                }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _bozza = MutableStateFlow(Bozza())
    val bozza: StateFlow<Bozza> = _bozza.asStateFlow()

    private val _lettera = MutableStateFlow<String?>(null)
    val lettera: StateFlow<String?> = _lettera.asStateFlow()
    val letteraInCorso = MutableStateFlow(false)

    /** Eventi di navigazione verso una rotta (es. dopo un "Condividi" da un'altra app). */
    private val _naviga = Channel<String>(Channel.BUFFERED)
    val naviga: Flow<String> = _naviga.receiveAsFlow()

    fun osserva(id: Long): Flow<Scadenza?> = dao.osserva(id)

    fun aggiornaBozza(modifica: (Bozza) -> Bozza) {
        _bozza.value = modifica(_bozza.value)
    }

    fun apriDettaglio(id: Long) {
        _naviga.trySend(Rotte.dettaglio(id))
    }

    fun nuovaManuale() {
        _bozza.value = Bozza()
        _naviga.trySend(Rotte.CONFERMA)
    }

    /** Copia il documento nella memoria privata e lo fa analizzare a Gemini. */
    fun importa(uri: Uri) {
        _bozza.value = Bozza(inAnalisi = true)
        _naviga.trySend(Rotte.CONFERMA)
        viewModelScope.launch {
            try {
                val (file, mime) = withContext(Dispatchers.IO) { copiaInArchivio(uri) }
                _bozza.value = _bozza.value.copy(filePath = file.absolutePath, mimeType = mime)
                val bytes = withContext(Dispatchers.IO) { file.readBytes() }
                val dati = app.extractor.estrai(bytes, mime)
                _bozza.value = daDatiEstratti(dati, file.absolutePath, mime)
            } catch (e: Exception) {
                _bozza.value = _bozza.value.copy(
                    inAnalisi = false,
                    errore = "Non sono riuscito a leggere il documento: compila i campi a mano. (${e.message})",
                )
            }
        }
    }

    fun salva(onFatto: () -> Unit) {
        val b = _bozza.value
        val data = b.dataValida ?: return
        viewModelScope.launch {
            val nuova = Scadenza(
                titolo = b.titolo.ifBlank { b.categoria.etichetta },
                categoria = b.categoria,
                ente = b.ente.ifBlank { null },
                importoCentesimi = b.importoCentesimi,
                dataScadenza = data,
                periodicita = b.periodicita,
                rinnovoAutomatico = b.rinnovoAutomatico,
                codiceAvvisoPagoPa = b.codiceAvviso.ifBlank { null },
                note = b.note.ifBlank { null },
                filePath = b.filePath,
                mimeType = b.mimeType,
                testoEstratto = b.testo,
            )
            val id = dao.inserisci(nuova)
            Promemoria.pianifica(app, nuova.copy(id = id))
            _bozza.value = Bozza()
            onFatto()
        }
    }

    /** Segna come fatta; se è ricorrente crea la scadenza successiva. */
    fun segnaFatto(scadenza: Scadenza) {
        viewModelScope.launch {
            val fatta = scadenza.copy(stato = Stato.FATTO)
            dao.aggiorna(fatta)
            Promemoria.cancella(app, scadenza.id)
            prossimaData(scadenza)?.let { data ->
                val prossima = scadenza.copy(id = 0, dataScadenza = data, stato = Stato.DA_FARE, importoCentesimi = null)
                val id = dao.inserisci(prossima)
                Promemoria.pianifica(app, prossima.copy(id = id))
            }
        }
    }

    fun elimina(scadenza: Scadenza, onFatto: () -> Unit) {
        viewModelScope.launch {
            Promemoria.cancella(app, scadenza.id)
            dao.elimina(scadenza)
            scadenza.filePath?.let { File(it).delete() }
            onFatto()
        }
    }

    fun generaDisdetta(scadenza: Scadenza) {
        _lettera.value = null
        letteraInCorso.value = true
        viewModelScope.launch {
            val descrizione = buildString {
                append("Titolo: ${scadenza.titolo}. Categoria: ${scadenza.categoria.etichetta}.")
                scadenza.ente?.let { append(" Fornitore: $it.") }
                append(" Scadenza: ${scadenza.dataScadenza.format(FORMATO_DATA)}.")
                append(" Periodicità: ${scadenza.periodicita.etichetta}.")
                scadenza.note?.let { append(" Note: $it.") }
            }
            _lettera.value = runCatching { app.letterWriter.scriviDisdetta(descrizione) }
                .getOrElse { "Errore nella generazione: ${it.message}" }
            letteraInCorso.value = false
        }
    }

    fun chiudiLettera() {
        _lettera.value = null
    }

    private fun prossimaData(s: Scadenza): LocalDate? = when (s.periodicita) {
        Periodicita.UNA_TANTUM -> null
        Periodicita.MENSILE -> s.dataScadenza.plusMonths(1)
        Periodicita.BIMESTRALE -> s.dataScadenza.plusMonths(2)
        Periodicita.TRIMESTRALE -> s.dataScadenza.plusMonths(3)
        Periodicita.SEMESTRALE -> s.dataScadenza.plusMonths(6)
        Periodicita.ANNUALE -> s.dataScadenza.plusYears(1)
    }

    private fun copiaInArchivio(uri: Uri): Pair<File, String> {
        val resolver = app.contentResolver
        val mime = resolver.getType(uri) ?: "image/jpeg"
        val estensione = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime) ?: "bin"
        val cartella = File(app.filesDir, "documenti").apply { mkdirs() }
        val file = File(cartella, "${UUID.randomUUID()}.$estensione")
        resolver.openInputStream(uri).use { input ->
            requireNotNull(input) { "File non leggibile" }
            file.outputStream().use { input.copyTo(it) }
        }
        return file to mime
    }

    private fun daDatiEstratti(d: DatiEstratti, filePath: String, mime: String) = Bozza(
        filePath = filePath,
        mimeType = mime,
        titolo = d.titolo.orEmpty(),
        categoria = d.categoria,
        ente = d.ente.orEmpty(),
        importo = d.importoEuro?.let { "%.2f".format(it).replace(".", ",") }.orEmpty(),
        data = d.dataScadenza?.format(FORMATO_DATA).orEmpty(),
        periodicita = d.periodicita,
        rinnovoAutomatico = d.rinnovoAutomatico,
        codiceAvviso = d.codiceAvvisoPagoPa.orEmpty(),
        note = d.note.orEmpty(),
        testo = d.testo,
        incerti = d.campiIncerti,
    )
}
