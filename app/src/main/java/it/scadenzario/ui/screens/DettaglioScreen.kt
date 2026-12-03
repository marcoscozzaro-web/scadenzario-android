@file:OptIn(ExperimentalMaterial3Api::class)

package it.scadenzario.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import it.scadenzario.data.Categoria
import it.scadenzario.data.Stato
import it.scadenzario.ui.AppViewModel
import it.scadenzario.ui.FORMATO_DATA
import java.io.File

@Composable
fun DettaglioScreen(viewModel: AppViewModel, id: Long, onIndietro: () -> Unit) {
    val scadenza by remember(id) { viewModel.osserva(id) }.collectAsState(initial = null)
    val lettera by viewModel.lettera.collectAsState()
    val letteraInCorso by viewModel.letteraInCorso.collectAsState()
    var confermaElimina by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val appunti = LocalClipboardManager.current

    DisposableEffect(id) { onDispose { viewModel.chiudiLettera() } }

    val s = scadenza
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(s?.titolo ?: "") },
                navigationIcon = {
                    IconButton(onClick = onIndietro) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Indietro")
                    }
                },
                actions = {
                    IconButton(onClick = { confermaElimina = true }) {
                        Icon(Icons.Default.Delete, contentDescription = "Elimina")
                    }
                },
            )
        },
    ) { padding ->
        if (s == null) return@Scaffold
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Info("Scadenza", "${s.dataScadenza.format(FORMATO_DATA)} (${dataLeggibile(s.dataScadenza)})")
                    s.importoCentesimi?.let { Info("Importo", euro(it)) }
                    Info("Categoria", s.categoria.etichetta)
                    s.ente?.let { Info("Ente", it) }
                    Info("Periodicità", s.periodicita.etichetta + if (s.rinnovoAutomatico) " · rinnovo automatico" else "")
                    s.codiceAvvisoPagoPa?.let { Info("Codice avviso PagoPA", it) }
                    s.note?.let { Info("Note", it) }
                    Info("Stato", if (s.stato == Stato.FATTO) "Fatto" else "Da fare")
                }
            }

            if (s.stato == Stato.DA_FARE) {
                Button(onClick = { viewModel.segnaFatto(s) }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (s.categoria == Categoria.GARANZIA) "Archivia" else "Segna come fatto")
                }
            }
            s.filePath?.let { path ->
                OutlinedButton(onClick = {
                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", File(path))
                    val intent = Intent(Intent.ACTION_VIEW)
                        .setDataAndType(uri, s.mimeType)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    try {
                        context.startActivity(intent)
                    } catch (e: ActivityNotFoundException) {
                        Toast.makeText(context, "Nessuna app per aprire il file", Toast.LENGTH_SHORT).show()
                    }
                }, modifier = Modifier.fillMaxWidth()) { Text("Apri documento originale") }
            }
            if (s.rinnovoAutomatico || s.categoria in setOf(Categoria.ABBONAMENTO, Categoria.ASSICURAZIONE, Categoria.BOLLETTA)) {
                OutlinedButton(
                    onClick = { viewModel.generaDisdetta(s) },
                    enabled = !letteraInCorso,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Prepara lettera di disdetta") }
            }

            if (letteraInCorso) {
                Row(Modifier.padding(8.dp)) {
                    CircularProgressIndicator()
                    Text("Sto scrivendo la lettera…", Modifier.padding(start = 16.dp))
                }
            }
            lettera?.let { testo ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Bozza da verificare prima dell'invio", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.tertiary)
                        SelectionContainer { Text(testo, Modifier.padding(vertical = 8.dp)) }
                        Row {
                            TextButton(onClick = {
                                appunti.setText(AnnotatedString(testo))
                                Toast.makeText(context, "Copiata negli appunti", Toast.LENGTH_SHORT).show()
                            }) { Text("Copia") }
                            TextButton(onClick = {
                                val invia = Intent(Intent.ACTION_SEND).setType("text/plain")
                                    .putExtra(Intent.EXTRA_SUBJECT, "Disdetta ${s.titolo}")
                                    .putExtra(Intent.EXTRA_TEXT, testo)
                                context.startActivity(Intent.createChooser(invia, "Invia con…"))
                            }) { Text("Invia") }
                        }
                    }
                }
            }
        }
    }

    if (confermaElimina && s != null) {
        AlertDialog(
            onDismissRequest = { confermaElimina = false },
            title = { Text("Eliminare \"${s.titolo}\"?") },
            text = { Text("Verranno cancellati anche il documento e i promemoria.") },
            confirmButton = {
                TextButton(onClick = { confermaElimina = false; viewModel.elimina(s, onIndietro) }) { Text("Elimina") }
            },
            dismissButton = { TextButton(onClick = { confermaElimina = false }) { Text("Annulla") } },
        )
    }
}

@Composable
private fun Info(etichetta: String, valore: String) {
    Column {
        Text(etichetta, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(valore, style = MaterialTheme.typography.bodyLarge)
    }
}
