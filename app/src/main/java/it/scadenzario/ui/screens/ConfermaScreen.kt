@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package it.scadenzario.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import it.scadenzario.data.Categoria
import it.scadenzario.data.Periodicita
import it.scadenzario.ui.AppViewModel
import it.scadenzario.ui.Bozza

@Composable
fun ConfermaScreen(viewModel: AppViewModel, onSalvato: () -> Unit, onIndietro: () -> Unit) {
    val b by viewModel.bozza.collectAsState()
    fun aggiorna(f: (Bozza) -> Bozza) = viewModel.aggiornaBozza(f)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (b.filePath != null) "Controlla i dati" else "Nuova scadenza") },
                navigationIcon = {
                    IconButton(onClick = onIndietro) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Indietro")
                    }
                },
            )
        },
    ) { padding ->
        if (b.inAnalisi) {
            Column(
                Modifier.fillMaxSize().padding(padding),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                CircularProgressIndicator()
                Text("Gemini sta leggendo il documento…", Modifier.padding(top = 16.dp))
            }
            return@Scaffold
        }

        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            b.errore?.let {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                    Text(it, Modifier.padding(12.dp))
                }
            }
            if (b.incerti.isNotEmpty()) {
                Text(
                    "I campi segnati \"da verificare\" sono stati letti con poca sicurezza.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }

            Campo("Titolo", b.titolo, incerto = "titolo" in b.incerti) { v -> aggiorna { it.copy(titolo = v) } }

            Text("Categoria", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Categoria.entries.forEach { c ->
                    FilterChip(
                        selected = b.categoria == c,
                        onClick = { aggiorna { it.copy(categoria = c) } },
                        label = { Text(c.etichetta) },
                    )
                }
            }

            Campo("Ente o azienda", b.ente, incerto = "ente" in b.incerti) { v -> aggiorna { it.copy(ente = v) } }
            Campo(
                "Importo (€)", b.importo,
                incerto = "importo_euro" in b.incerti,
                tastiera = KeyboardType.Decimal,
            ) { v -> aggiorna { it.copy(importo = v) } }
            Campo(
                "Scadenza (gg/mm/aaaa)", b.data,
                incerto = "data_scadenza" in b.incerti,
                errore = if (b.data.isNotBlank() && b.dataValida == null) "Formato non valido" else null,
            ) { v -> aggiorna { it.copy(data = v) } }

            Text("Periodicità", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Periodicita.entries.forEach { p ->
                    FilterChip(
                        selected = b.periodicita == p,
                        onClick = { aggiorna { it.copy(periodicita = p) } },
                        label = { Text(p.etichetta) },
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Rinnovo automatico", Modifier.weight(1f))
                Switch(checked = b.rinnovoAutomatico, onCheckedChange = { v -> aggiorna { it.copy(rinnovoAutomatico = v) } })
            }

            Campo(
                "Codice avviso PagoPA", b.codiceAvviso,
                incerto = "codice_avviso_pagopa" in b.incerti,
                tastiera = KeyboardType.Number,
            ) { v -> aggiorna { it.copy(codiceAvviso = v) } }
            Campo("Note", b.note, incerto = "note" in b.incerti) { v -> aggiorna { it.copy(note = v) } }

            Text(
                "Promemoria: 30, 7 e 1 giorno prima e il giorno stesso, alle 9:00.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                onClick = { viewModel.salva(onSalvato) },
                enabled = b.dataValida != null,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Salva") }
        }
    }
}

@Composable
private fun Campo(
    etichetta: String,
    valore: String,
    incerto: Boolean = false,
    errore: String? = null,
    tastiera: KeyboardType = KeyboardType.Text,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = valore,
        onValueChange = onChange,
        label = { Text(etichetta) },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        isError = errore != null,
        keyboardOptions = KeyboardOptions(keyboardType = tastiera),
        supportingText = if (errore != null || incerto) {
            {
                Text(
                    errore ?: "Da verificare",
                    color = if (errore != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary,
                )
            }
        } else null,
    )
}
