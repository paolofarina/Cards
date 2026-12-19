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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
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
    onShareQr: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var message by rememberSaveable { mutableStateOf("") }
    var updateMessage by rememberSaveable { mutableStateOf("") }
    var logoMessage by rememberSaveable { mutableStateOf("") }

    // File senza intestazione di Tessere, in attesa della scelta dell'utente.
    var pendingImport by remember { mutableStateOf<ImportFile?>(null) }

    // Parti già lette di un'importazione da QR divisa su più codici.
    var qrParts by rememberSaveable { mutableStateOf(listOf<String>()) }

    val hasCards = store.cards.isNotEmpty()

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
                    "Salvate $count tessere."
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    "Salvataggio non riuscito."
                }
            }
        }
    }

    val importer = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val file = withContext(Dispatchers.IO) {
                        parseImportFile(readTextFromUri(context, uri))
                    }
                    when {
                        file.cards.isEmpty() -> message = "Il file non contiene tessere."
                        // File prodotto da Tessere e scelto a mano: si importa subito.
                        file.fromApp -> message = importSummary(store.importCards(file.cards))
                        // Altrimenti si avvisa e si lascia decidere.
                        else -> pendingImport = file
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    message = "File non valido: nessuna tessera importata."
                }
            }
        }
    }

    val qrScanner = rememberLauncherForActivityResult(ScanContract()) { result ->
        val contents = result.contents
        if (contents != null) {
            when (val step = acceptQrPart(qrParts, contents)) {
                is QrStep.Invalid -> {
                    message = "Questo QR non contiene tessere."
                }

                is QrStep.NeedMore -> {
                    qrParts = step.parts
                    message = "Letti ${step.have} QR su ${step.total}: " +
                        "passa al successivo sull'altro telefono e tocca \"Leggi il QR successivo\"."
                }

                is QrStep.Complete -> {
                    qrParts = emptyList()
                    message = importSummary(store.importCards(step.cards))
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
            SectionTitle("Condividi le tessere")
            Text(
                text = "Per passarle a un altro telefono o tenerne una copia. " +
                    "Con \"Condividi\" scegli tu dove mandare il file: Drive, posta, WhatsApp.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Button(
                onClick = {
                    if (!shareCardsFile(context, store.exportJson())) {
                        message = "Condivisione non riuscita."
                    }
                },
                enabled = hasCards,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Condividi")
            }
            OutlinedButton(
                onClick = onShareQr,
                enabled = hasCards,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Condividi con QR")
            }
            OutlinedButton(
                onClick = { exporter.launch("tessere-${LocalDate.now()}.json") },
                enabled = hasCards,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Salva su file")
            }

            HorizontalDivider(Modifier.padding(vertical = 8.dp))

            SectionTitle("Importa")
            Text(
                text = "Aggiunge le tessere che mancano e non tocca quelle già presenti.",
                style = MaterialTheme.typography.bodyMedium,
            )
            OutlinedButton(
                onClick = {
                    // Alcune app di file non riconoscono il tipo JSON:
                    // accettiamo qualsiasi file e lo controlliamo noi.
                    importer.launch(arrayOf("*/*"))
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Importa da file")
            }
            OutlinedButton(
                onClick = {
                    val options = ScanOptions()
                    options.setDesiredBarcodeFormats("QR_CODE")
                    options.setPrompt("Inquadra il QR mostrato dall'altro telefono")
                    options.setBeepEnabled(false)
                    options.setOrientationLocked(true)
                    qrScanner.launch(options)
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (qrParts.isEmpty()) "Importa da QR" else "Leggi il QR successivo")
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

            SectionTitle("Loghi")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(
                        value = settings.logosEnabled,
                        role = Role.Switch,
                        onValueChange = { settings.updateLogosEnabled(it) },
                    )
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(text = "Mostra i loghi dei negozi", modifier = Modifier.weight(1f))
                Switch(checked = settings.logosEnabled, onCheckedChange = null)
            }
            Text(
                text = "Per le catene in catalogo, o per il sito scritto nella tessera, " +
                    "il logo viene scaricato una volta e conservato sul telefono.",
                style = MaterialTheme.typography.bodyMedium,
            )
            if (settings.logosEnabled) {
                OutlinedButton(
                    onClick = {
                        LogoStore.shared(context).forgetMisses()
                        logoMessage = "Riprovo alla prossima apertura dell'elenco."
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Riprova i loghi mancanti")
                }
                if (logoMessage.isNotEmpty()) {
                    Text(
                        text = logoMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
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

            pendingImport?.let { file ->
                ImportConfirmDialog(
                    file = file,
                    onConfirm = {
                        message = importSummary(store.importCards(file.cards))
                        pendingImport = null
                    },
                    onDismiss = { pendingImport = null },
                )
            }

            Text(
                text = "Tessere, versione $version",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * Conferma prima di importare un file. Se il file non porta l'intestazione
 * di Tessere, avvisa che non è stato prodotto dall'app.
 */
@Composable
fun ImportConfirmDialog(
    file: ImportFile,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val count = file.cards.size
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (file.fromApp) "Importare le tessere?" else "File non creato da Tessere")
        },
        text = {
            Text(
                if (file.fromApp) {
                    "Il file contiene $count tessere. Quelle che hai già non vengono toccate."
                } else {
                    "Questo file non è stato prodotto dall'app Tessere: potrebbe " +
                        "contenere dati inutili o sbagliati.\n\n" +
                        "Contiene $count voci. Vuoi importarle comunque?"
                }
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(if (file.fromApp) "Importa" else "Importa comunque")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annulla")
            }
        },
    )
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
