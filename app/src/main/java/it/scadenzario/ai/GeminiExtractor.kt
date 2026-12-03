package it.scadenzario.ai

import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import it.scadenzario.BuildConfig
import it.scadenzario.data.Categoria
import it.scadenzario.data.Periodicita
import org.json.JSONObject
import java.time.LocalDate

/** Estrazione con Gemini nel cloud, tramite Firebase AI Logic e output JSON vincolato da uno schema. */
class GeminiExtractor : DocumentExtractor {

    private val schema = Schema.obj(
        properties = mapOf(
            "titolo" to Schema.string("Titolo breve, es. 'Bolletta luce Enel' o 'Garanzia lavatrice'"),
            "categoria" to Schema.enumeration(Categoria.entries.map { it.name }),
            "ente" to Schema.string("Azienda o ente che ha emesso il documento"),
            "importo_euro" to Schema.double("Importo da pagare in euro"),
            "data_scadenza" to Schema.string("Scadenza in formato AAAA-MM-GG"),
            "periodicita" to Schema.enumeration(Periodicita.entries.map { it.name }),
            "rinnovo_automatico" to Schema.boolean("true se il contratto si rinnova da solo"),
            "codice_avviso_pagopa" to Schema.string("Codice avviso PagoPA di 18 cifre, se presente"),
            "note" to Schema.string("Informazioni utili in una riga, es. numero cliente o targa"),
            "testo" to Schema.string("Trascrizione sintetica del documento, massimo 1000 caratteri"),
            "campi_incerti" to Schema.array(Schema.string(), "Nomi dei campi letti con poca sicurezza"),
        ),
        optionalProperties = listOf(
            "ente", "importo_euro", "data_scadenza", "codice_avviso_pagopa", "note", "testo",
        ),
    )

    private val model by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = BuildConfig.GEMINI_MODEL,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
                temperature = 0f
            },
        )
    }

    override suspend fun estrai(bytes: ByteArray, mimeType: String, oggi: LocalDate): DatiEstratti {
        val prompt = """
            Sei un assistente che archivia documenti domestici italiani: bollette, scontrini,
            contratti, avvisi PagoPA, polizze, documenti dell'auto, ricette.
            Oggi è $oggi. Estrai i dati del documento allegato.

            Regole:
            - data_scadenza è la data entro cui l'utente deve agire (pagare, disdire, rinnovare).
            - Per uno scontrino di un bene di consumo usa categoria GARANZIA e come scadenza
              la data di acquisto più 24 mesi (garanzia legale).
            - Per un contratto con rinnovo automatico, la scadenza è l'ultimo giorno utile per disdire,
              se il preavviso è indicato.
            - Non inventare: se un dato manca, omettilo. Se lo deduci o lo leggi male, mettilo in campi_incerti.
        """.trimIndent()

        val risposta = model.generateContent(
            content {
                inlineData(bytes, mimeType)
                text(prompt)
            },
        )
        val json = risposta.text ?: error("Risposta vuota dal modello")
        return parse(json)
    }

    internal fun parse(json: String): DatiEstratti {
        val o = JSONObject(json)
        val incerti = o.optJSONArray("campi_incerti")
            ?.let { arr -> (0 until arr.length()).map { arr.getString(it) }.toSet() }
            ?: emptySet()
        return DatiEstratti(
            titolo = o.optStringOrNull("titolo"),
            categoria = o.optStringOrNull("categoria")
                ?.let { runCatching { Categoria.valueOf(it) }.getOrNull() } ?: Categoria.ALTRO,
            ente = o.optStringOrNull("ente"),
            importoEuro = if (o.has("importo_euro")) o.optDouble("importo_euro").takeUnless { it.isNaN() } else null,
            dataScadenza = o.optStringOrNull("data_scadenza")
                ?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
            periodicita = o.optStringOrNull("periodicita")
                ?.let { runCatching { Periodicita.valueOf(it) }.getOrNull() } ?: Periodicita.UNA_TANTUM,
            rinnovoAutomatico = o.optBoolean("rinnovo_automatico", false),
            codiceAvvisoPagoPa = o.optStringOrNull("codice_avviso_pagopa"),
            note = o.optStringOrNull("note"),
            testo = o.optStringOrNull("testo"),
            campiIncerti = incerti,
        )
    }

    private fun JSONObject.optStringOrNull(key: String): String? =
        if (has(key) && !isNull(key)) optString(key).takeIf { it.isNotBlank() } else null
}

class GeminiLetterWriter : LetterWriter {

    private val model by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI())
            .generativeModel(modelName = BuildConfig.GEMINI_MODEL)
    }

    override suspend fun scriviDisdetta(descrizione: String): String {
        val prompt = """
            Scrivi in italiano una lettera formale di disdetta per questo contratto o abbonamento:
            $descrizione

            - Intestazione con mittente e destinatario; usa segnaposto tra parentesi quadre
              per i dati mancanti, es. [Nome e cognome], [Indirizzo], [Codice cliente].
            - Oggetto chiaro, richiesta di disdetta e di conferma scritta.
            - Se pertinente, cita il diritto di recesso senza penali (art. 1, c. 3, D.L. 7/2007).
            - Chiusura con luogo, data e firma. Solo il testo della lettera, niente commenti.
        """.trimIndent()
        return model.generateContent(prompt).text?.trim() ?: error("Risposta vuota dal modello")
    }
}
