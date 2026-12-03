package it.scadenzario.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.LocalDate

enum class Categoria(val etichetta: String) {
    BOLLETTA("Bolletta"),
    ABBONAMENTO("Abbonamento"),
    GARANZIA("Garanzia"),
    AUTO("Auto"),
    TASSE("Tasse e PagoPA"),
    SALUTE("Salute"),
    ASSICURAZIONE("Assicurazione"),
    ALTRO("Altro"),
}

enum class Periodicita(val etichetta: String) {
    UNA_TANTUM("Una tantum"),
    MENSILE("Mensile"),
    BIMESTRALE("Bimestrale"),
    TRIMESTRALE("Trimestrale"),
    SEMESTRALE("Semestrale"),
    ANNUALE("Annuale"),
}

enum class Stato { DA_FARE, FATTO }

@Entity(tableName = "scadenze")
data class Scadenza(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val titolo: String,
    val categoria: Categoria,
    val ente: String? = null,
    /** Importo in centesimi, per evitare errori di arrotondamento. */
    val importoCentesimi: Long? = null,
    val dataScadenza: LocalDate,
    val periodicita: Periodicita = Periodicita.UNA_TANTUM,
    val rinnovoAutomatico: Boolean = false,
    val codiceAvvisoPagoPa: String? = null,
    val note: String? = null,
    /** Percorso del documento originale nella memoria privata dell'app. */
    val filePath: String? = null,
    val mimeType: String? = null,
    /** Testo letto dal documento: serve per la ricerca nell'archivio. */
    val testoEstratto: String? = null,
    val stato: Stato = Stato.DA_FARE,
    /** Giorni di preavviso separati da virgola, es. "30,7,1". */
    val giorniPreavviso: String = "30,7,1",
) {
    val preavvisi: List<Int>
        get() = giorniPreavviso.split(",").mapNotNull { it.trim().toIntOrNull() }
}
