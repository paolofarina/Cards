package it.paolofarina.cards

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import kotlinx.coroutines.delay
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditScreen(
    existing: Card?,
    /** Null se i loghi sono disattivati nelle impostazioni. */
    logoStore: LogoStore?,
    onSave: (Card) -> Unit,
    onDelete: (() -> Unit)?,
    onBack: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(existing?.name ?: "") }
    var code by rememberSaveable { mutableStateOf(existing?.code ?: "") }
    var format by rememberSaveable { mutableStateOf(existing?.format ?: DEFAULT_FORMAT) }
    var site by rememberSaveable { mutableStateOf(existing?.site ?: "") }
    var formatMenuOpen by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val nameFocus = remember { FocusRequester() }
    var nameFocusRequests by remember { mutableStateOf(0) }

    // La scansione compila codice e formato: è il modo più sicuro per
    // ottenere una tessera che in cassa viene letta.
    val scanner = rememberLauncherForActivityResult(ScanContract()) { result ->
        val contents = result.contents
        if (contents != null) {
            code = contents
            format = result.formatName ?: DEFAULT_FORMAT
            // Resta solo il nome da scrivere: portiamo lì il cursore.
            if (name.isBlank()) nameFocusRequests++
        }
    }

    LaunchedEffect(nameFocusRequests) {
        if (nameFocusRequests > 0) {
            runCatching { nameFocus.requestFocus() }
        }
    }

    val cleanCode = code.trim()
    val codeIsValid = remember(cleanCode, format) {
        cleanCode.isNotEmpty() && encodeBarcode(cleanCode, format) != null
    }

    // Catalogo: suggerimenti mentre si scrive e catena riconosciuta dal nome.
    val suggestions = remember(name) { suggestBrands(name) }
    val brand = remember(name) { findBrand(name) }

    val cleanSite = site.trim()
    val siteOptOut = cleanSite.lowercase() in SITE_OPT_OUT
    val siteInvalid = cleanSite.isNotEmpty() && !siteOptOut && cleanDomain(cleanSite) == null
    val logoDomain = remember(name, cleanSite) { logoDomainFor(name, cleanSite) }
    val previewLogo = if (logoStore != null && logoDomain != null) logoStore.logos[logoDomain] else null

    // Breve attesa: mentre si scrive il sito non parte una ricerca a ogni lettera.
    LaunchedEffect(logoDomain, logoStore) {
        if (logoStore != null && logoDomain != null) {
            delay(700)
            logoStore.ensure(logoDomain)
        }
    }

    val canSave = name.isNotBlank() && codeIsValid
    val save = {
        val trimmedName = name.trim()
        onSave(
            // In modifica si conserva il contatore di aperture.
            existing?.copy(name = trimmedName, code = cleanCode, format = format, site = cleanSite)
                ?: Card(
                    id = UUID.randomUUID().toString(),
                    name = trimmedName,
                    code = cleanCode,
                    format = format,
                    site = cleanSite,
                )
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (existing == null) "Nuova tessera" else "Modifica") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Indietro")
                    }
                },
                actions = {
                    if (onDelete != null) {
                        IconButton(onClick = { confirmDelete = true }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Elimina")
                        }
                    }
                    // Salva sta in alto: in basso finirebbe sotto la tastiera.
                    Button(
                        onClick = save,
                        enabled = canSave,
                        modifier = Modifier.padding(start = 4.dp, end = 8.dp),
                    ) {
                        Text("Salva")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Button(
                onClick = {
                    val options = ScanOptions()
                    options.setPrompt("Inquadra il codice della tessera")
                    options.setBeepEnabled(false)
                    options.setOrientationLocked(true)
                    scanner.launch(options)
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Scansiona il codice")
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nome") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(nameFocus),
            )

            if (suggestions.isNotEmpty()) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    suggestions.forEach { suggestion ->
                        SuggestionChip(
                            onClick = { name = suggestion.name },
                            label = { Text(suggestion.name) },
                        )
                    }
                }
            }

            OutlinedTextField(
                value = code,
                onValueChange = { code = it },
                label = { Text("Codice") },
                singleLine = true,
                isError = cleanCode.isNotEmpty() && !codeIsValid,
                supportingText = {
                    if (cleanCode.isNotEmpty() && !codeIsValid) {
                        Text("Codice non valido per il formato ${formatLabel(format)}.")
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )

            Box {
                OutlinedButton(onClick = { formatMenuOpen = true }) {
                    Text("Formato: ${formatLabel(format)}")
                }
                DropdownMenu(
                    expanded = formatMenuOpen,
                    onDismissRequest = { formatMenuOpen = false },
                ) {
                    FORMATS.forEach { (id, label) ->
                        DropdownMenuItem(
                            text = { Text(label) },
                            onClick = {
                                format = id
                                formatMenuOpen = false
                            },
                        )
                    }
                }
            }

            if (logoStore != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedTextField(
                        value = site,
                        onValueChange = { site = it },
                        label = { Text("Sito per il logo (facoltativo)") },
                        placeholder = { Text(brand?.domain ?: "nomenegozio.it") },
                        singleLine = true,
                        isError = siteInvalid,
                        supportingText = {
                            Text(
                                when {
                                    siteInvalid -> "Scrivi solo il sito, per esempio conad.it"
                                    siteOptOut -> "Nessun logo per questa tessera."
                                    cleanSite.isNotEmpty() -> "Il logo viene preso da questo sito."
                                    brand != null -> "Logo preso da ${brand.domain}. Scrivi \"no\" per non mostrarlo."
                                    else -> "Negozio non in catalogo: scrivi qui il suo sito per avere il logo."
                                }
                            )
                        },
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.None,
                            keyboardType = KeyboardType.Uri,
                        ),
                        modifier = Modifier.weight(1f),
                    )
                    if (previewLogo != null) {
                        Image(
                            bitmap = previewLogo,
                            contentDescription = "Logo",
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White)
                                .padding(4.dp),
                        )
                    }
                }
            }

            if (codeIsValid) {
                Surface(
                    color = Color.White,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    BarcodeImage(
                        code = cleanCode,
                        format = format,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 16.dp),
                    )
                }
            }
        }
    }

    if (confirmDelete && onDelete != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Eliminare la tessera?") },
            text = { Text("La tessera \"${existing?.name ?: ""}\" verrà rimossa da questo telefono.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        onDelete()
                    },
                ) {
                    Text("Elimina")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text("Annulla")
                }
            },
        )
    }
}
