package it.paolofarina.cards

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    /** Aumenta a ogni ritorno in primo piano: fa ripartire il controllo aggiornamenti. */
    private var resumeCount by mutableIntStateOf(0)

    /** File di tessere ricevuto con "Apri con Tessere", ancora da importare. */
    private var incomingFile by mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val store = CardStore.shared(this)
        val settings = Settings.shared(this)

        // Solo al primo avvio della schermata: dopo una rotazione il file
        // è già stato importato.
        if (savedInstanceState == null && intent?.action == Intent.ACTION_VIEW) {
            incomingFile = intent?.data
        }

        setContent {
            CardsTheme {
                CardsApp(
                    store = store,
                    settings = settings,
                    resumeCount = resumeCount,
                    incomingFile = incomingFile,
                    onIncomingFileHandled = { incomingFile = null },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        resumeCount++
    }
}

@Composable
fun CardsTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val context = LocalContext.current
    val colors = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> darkColorScheme()
        else -> lightColorScheme()
    }
    MaterialTheme(colorScheme = colors, content = content)
}

/**
 * Navigazione minima, senza librerie: la schermata corrente è una stringa
 * ("list", "new", "settings", "qr", "view:ID", "edit:ID") che sopravvive
 * alla rotazione.
 */
@Composable
fun CardsApp(
    store: CardStore,
    settings: Settings,
    resumeCount: Int,
    incomingFile: Uri?,
    onIncomingFileHandled: () -> Unit,
) {
    var route by rememberSaveable { mutableStateOf("list") }
    var importNotice by rememberSaveable { mutableStateOf("") }
    var pendingImport by remember { mutableStateOf<ImportFile?>(null) }
    val context = LocalContext.current
    // Null quando i loghi sono disattivati: nessuna schermata li cerca.
    val logoStore = if (settings.logosEnabled) LogoStore.shared(context) else null

    // Controllo aggiornamenti in sottofondo, al massimo ogni due giorni, a
    // ogni ritorno in primo piano. Senza rete non succede nulla: si riprova
    // la volta successiva.
    LaunchedEffect(resumeCount) {
        settings.dropUpdateIfInstalled(installedVersionCode(context))
        val elapsed = System.currentTimeMillis() - settings.lastUpdateCheck
        if (elapsed >= UPDATE_CHECK_INTERVAL_MS) {
            try {
                checkForUpdate(context, settings)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Rete assente o GitHub non raggiungibile.
            }
        }
    }

    // File aperto da un'altra app: prima di importare si chiede conferma,
    // con un avviso in più se il file non porta l'intestazione di Tessere.
    LaunchedEffect(incomingFile) {
        val uri = incomingFile ?: return@LaunchedEffect
        try {
            val file = withContext(Dispatchers.IO) {
                parseImportFile(readTextFromUri(context, uri))
            }
            if (file.cards.isEmpty()) {
                importNotice = "Il file non contiene tessere."
            } else {
                pendingImport = file
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            importNotice = "Il file non è un file di tessere."
        }
        route = "list"
        onIncomingFileHandled()
    }

    val id = route.substringAfter(':', "")
    val card = if (id.isEmpty()) null else store.get(id)
    val screen = when {
        route == "new" -> "new"
        route == "settings" -> "settings"
        route == "qr" -> "qr"
        route.startsWith("view:") && card != null -> "view"
        route.startsWith("edit:") && card != null -> "edit"
        else -> "list"
    }

    BackHandler(enabled = screen != "list") {
        route = when (screen) {
            "edit" -> "view:$id"
            "qr" -> "settings"
            else -> "list"
        }
    }

    when (screen) {
        "new" -> key(route) {
            EditScreen(
                existing = null,
                logoStore = logoStore,
                onSave = { saved ->
                    store.save(saved)
                    route = "view:${saved.id}"
                },
                onDelete = null,
                onBack = { route = "list" },
            )
        }

        "edit" -> key(route) {
            EditScreen(
                existing = card,
                logoStore = logoStore,
                onSave = { saved ->
                    store.save(saved)
                    route = "view:$id"
                },
                onDelete = {
                    store.delete(id)
                    route = "list"
                },
                onBack = { route = "view:$id" },
            )
        }

        "view" -> if (card != null) {
            ViewScreen(
                card = card,
                onBack = { route = "list" },
                onEdit = { route = "edit:$id" },
            )
        }

        "settings" -> SettingsScreen(
            store = store,
            settings = settings,
            onShareQr = { route = "qr" },
            onBack = { route = "list" },
        )

        "qr" -> QrShareScreen(
            cards = store.cards.toList(),
            onBack = { route = "settings" },
        )

        else -> ListScreen(
            cards = store.cards.toList(),
            halfLifeDays = settings.halfLifeDays,
            logoStore = logoStore,
            update = settings.availableUpdate,
            onDownloadUpdate = { settings.availableUpdate?.let { openUrl(context, it.url) } },
            onOpen = { opened ->
                store.markUsed(opened.id, settings.halfLifeDays)
                route = "view:${opened.id}"
            },
            onAdd = { route = "new" },
            onSettings = { route = "settings" },
        )
    }

    pendingImport?.let { file ->
        ImportConfirmDialog(
            file = file,
            onConfirm = {
                importNotice = importSummary(store.importCards(file.cards))
                pendingImport = null
            },
            onDismiss = { pendingImport = null },
        )
    }

    if (importNotice.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { importNotice = "" },
            title = { Text("Importazione") },
            text = { Text(importNotice) },
            confirmButton = {
                TextButton(onClick = { importNotice = "" }) {
                    Text("OK")
                }
            },
        )
    }
}
