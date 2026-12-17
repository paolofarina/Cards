package it.paolofarina.cards

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    store: CardStore,
    settings: Settings,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var message by rememberSaveable { mutableStateOf("") }
    var updateMessage by rememberSaveable { mutableStateOf("") }

    // Il file lo sceglie l'utente (Download, Drive...): non servono permessi.
    val exporter = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            val text = store.exportJson()
            val count = store.cards.size
            scope.launch {
                message = try {
                    withContext(Dispatchers.IO) { writeText(context, uri, text) }
                    "Esportate $count tessere."
                } catch (e: Exception) {
                    "Esportazione non riuscita."
                }
            }
        }
    }

    val importer = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                message = try {
                    val text = withContext(Dispatchers.IO) { readText(context, uri) }
                    val result = store.importJson(text)
                    when {
                        result.added == 0 && result.skipped == 0 -> "Il file non contiene tessere."
                        result.skipped == 0 -> "Importate ${result.added} tessere."
                        else -> "Importate ${result.added} tessere, ${result.skipped} già presenti."
                    }
                } catch (e: Exception) {
                    "File non valido: nessuna tessera importata."
                }
            }
        }
    }

    val version = remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "?"
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Impostazioni") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Indietro")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionTitle("Backup")
            Text(
                text = "Il file contiene tutte le tessere. Serve per cambiare telefono " +
                    "o per passarle a un familiare: l'importazione aggiunge quelle " +
                    "che mancano e non tocca quelle già presenti.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Button(
                onClick = { exporter.launch("tessere-${LocalDate.now()}.json") },
                enabled = store.cards.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Esporta tessere")
            }
            OutlinedButton(
                onClick = {
                    // Alcune app di file non riconoscono il tipo JSON:
                    // accettiamo qualsiasi file e lo controlliamo noi.
                    importer.launch(arrayOf("*/*"))
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Importa tessere")
            }
            if (message.isNotEmpty()) {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            HorizontalDivider(Modifier.padding(vertical = 8.dp))

            SectionTitle("Più usate")
            Text(
                text = "Quanto a lungo una tessera resta in cima dopo che smetti di usarla.",
                style = MaterialTheme.typography.bodyMedium,
            )
            HALF_LIFE_OPTIONS.forEach { (days, label) ->
                val selected = settings.halfLifeDays == days
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectable(
                            selected = selected,
                            role = Role.RadioButton,
                            onClick = { settings.updateHalfLife(days) },
                        )
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = selected, onClick = null)
                    Text(text = label, modifier = Modifier.padding(start = 12.dp))
                }
            }

            HorizontalDivider(Modifier.padding(vertical = 8.dp))

            SectionTitle("Aggiornamenti")
            Text(
                text = "L'app controlla da sola ogni due giorni e ti avvisa nell'elenco.",
                style = MaterialTheme.typography.bodyMedium,
            )
            OutlinedButton(
                onClick = {
                    scope.launch {
                        updateMessage = "Controllo in corso…"
                        updateMessage = try {
                            val found = checkForUpdate(context, settings)
                            if (found == null) {
                                "Hai già l'ultima versione."
                            } else {
                                "Disponibile la versione ${found.versionName}."
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            "Controllo non riuscito: serve la connessione."
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Controlla aggiornamenti")
            }
            if (updateMessage.isNotEmpty()) {
                Text(
                    text = updateMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            val update = settings.availableUpdate
            if (update != null) {
                Button(
                    onClick = { openUrl(context, update.url) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Scarica la versione ${update.versionName}")
                }
            }

            HorizontalDivider(Modifier.padding(vertical = 8.dp))

            Text(
                text = "Tessere, versione $version",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text = text, style = MaterialTheme.typography.titleMedium)
}

private fun writeText(context: Context, uri: Uri, text: String) {
    val stream = context.contentResolver.openOutputStream(uri)
        ?: error("File non scrivibile")
    stream.use { it.write(text.toByteArray(Charsets.UTF_8)) }
}

private fun readText(context: Context, uri: Uri): String {
    val stream = context.contentResolver.openInputStream(uri)
        ?: error("File non leggibile")
    return stream.use { it.readBytes().toString(Charsets.UTF_8) }
}
