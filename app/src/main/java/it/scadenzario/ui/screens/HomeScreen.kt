@file:OptIn(ExperimentalMaterial3Api::class)

package it.scadenzario.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import it.scadenzario.data.Scadenza
import it.scadenzario.data.Stato
import it.scadenzario.ui.AppViewModel
import java.time.LocalDate

@Composable
fun HomeScreen(viewModel: AppViewModel, onAggiungi: () -> Unit, onApri: (Long) -> Unit) {
    val scadenze by viewModel.scadenze.collectAsState()
    val ricerca by viewModel.ricerca.collectAsState()
    val oggi = LocalDate.now()

    val daFare = scadenze.filter { it.stato == Stato.DA_FARE }
    val gruppi = listOf(
        "Scadute" to daFare.filter { it.dataScadenza.isBefore(oggi) },
        "Questa settimana" to daFare.filter { !it.dataScadenza.isBefore(oggi) && it.dataScadenza.isBefore(oggi.plusDays(7)) },
        "Questo mese" to daFare.filter { !it.dataScadenza.isBefore(oggi.plusDays(7)) && it.dataScadenza.isBefore(oggi.plusDays(30)) },
        "Più avanti" to daFare.filter { !it.dataScadenza.isBefore(oggi.plusDays(30)) },
        "Fatte" to scadenze.filter { it.stato == Stato.FATTO },
    ).filter { it.second.isNotEmpty() }

    val totale30 = daFare
        .filter { it.dataScadenza.isBefore(oggi.plusDays(30)) }
        .sumOf { it.importoCentesimi ?: 0L }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Scadenzario") }) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAggiungi,
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Aggiungi") },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 96.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                OutlinedTextField(
                    value = ricerca,
                    onValueChange = { viewModel.ricerca.value = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Cerca: \"scontrino frigo\", \"luce 2026\"…") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                )
            }
            if (ricerca.isBlank()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    ) {
                        Column(Modifier.padding(16.dp)) {
                            Text("Da pagare nei prossimi 30 giorni", style = MaterialTheme.typography.labelLarge)
                            Text(euro(totale30), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
            if (scadenze.isEmpty()) {
                item {
                    Text(
                        if (ricerca.isBlank()) "Nessuna scadenza. Tocca \"Aggiungi\" e fotografa una bolletta o uno scontrino."
                        else "Nessun risultato.",
                        modifier = Modifier.padding(vertical = 32.dp),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            gruppi.forEach { (titolo, elementi) ->
                item(key = "h-$titolo") {
                    Text(
                        titolo,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (titolo == "Scadute") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
                    )
                }
                items(elementi, key = { it.id }) { s -> RigaScadenza(s, onClick = { onApri(s.id) }) }
            }
        }
    }
}

@Composable
private fun RigaScadenza(s: Scadenza, onClick: () -> Unit) {
    val fatta = s.stato == Stato.FATTO
    Card(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    s.titolo,
                    style = MaterialTheme.typography.titleMedium,
                    textDecoration = if (fatta) TextDecoration.LineThrough else null,
                )
                Text(
                    listOfNotNull(s.categoria.etichetta, s.ente).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(dataLeggibile(s.dataScadenza), style = MaterialTheme.typography.bodyMedium)
            }
            Column(horizontalAlignment = Alignment.End) {
                s.importoCentesimi?.let {
                    Text(euro(it), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
                if (s.rinnovoAutomatico) {
                    Icon(Icons.Default.Autorenew, contentDescription = "Rinnovo automatico", tint = MaterialTheme.colorScheme.tertiary)
                }
            }
        }
    }
}
