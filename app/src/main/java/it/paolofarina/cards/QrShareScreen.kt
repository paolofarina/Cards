package it.paolofarina.cards

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/**
 * Mostra le tessere come QR da inquadrare con un altro telefono. Con molte
 * tessere i QR sono più d'uno e si sfogliano con Avanti e Indietro.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QrShareScreen(
    cards: List<Card>,
    onBack: () -> Unit,
) {
    MaxBrightness()

    val chunks = remember(cards) {
        runCatching { cardsToQrChunks(cards) }.getOrDefault(emptyList())
    }
    var page by rememberSaveable { mutableStateOf(0) }
    val current = page.coerceIn(0, (chunks.size - 1).coerceAtLeast(0))

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Condividi con QR") },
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
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (chunks.isEmpty()) {
                Text("Non ci sono tessere da condividere.")
            } else {
                Text(
                    text = "Sull'altro telefono apri Tessere, poi Impostazioni e " +
                        "\"Importa da QR\", e inquadra questo codice.",
                    style = MaterialTheme.typography.bodyMedium,
                )

                // Fondo bianco e margine: servono alla fotocamera per leggere.
                Surface(
                    color = Color.White,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    BarcodeImage(
                        code = chunks[current],
                        format = "QR_CODE",
                        modifier = Modifier.padding(12.dp),
                        max2DHeight = 600.dp,
                    )
                }

                if (chunks.size == 1) {
                    Text(
                        text = "${cards.size} tessere in un solo QR.",
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                    )
                } else {
                    Text(
                        text = "QR ${current + 1} di ${chunks.size}",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = "Le ${cards.size} tessere non entrano in un solo QR: " +
                            "leggili tutti, in qualsiasi ordine.",
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedButton(
                            onClick = { page = current - 1 },
                            enabled = current > 0,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Indietro")
                        }
                        Button(
                            onClick = { page = current + 1 },
                            enabled = current < chunks.size - 1,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Avanti")
                        }
                    }
                }
            }
        }
    }
}
