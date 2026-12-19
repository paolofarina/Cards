package it.paolofarina.cards

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListScreen(
    cards: List<Card>,
    halfLifeDays: Int,
    /** Null se i loghi sono disattivati nelle impostazioni. */
    logoStore: LogoStore?,
    update: UpdateInfo?,
    onOpen: (Card) -> Unit,
    onAdd: () -> Unit,
    onSettings: () -> Unit,
    onDownloadUpdate: () -> Unit,
) {
    // Ricalcolato a ogni ingresso nell'elenco e a ogni modifica delle tessere.
    val (frequent, others) = remember(cards, halfLifeDays) {
        splitByUse(cards, System.currentTimeMillis(), halfLifeDays)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Tessere") },
                actions = {
                    // In alto, così resta raggiungibile con una mano sola e
                    // non copre l'ultima riga dell'elenco.
                    FilledTonalIconButton(
                        onClick = onAdd,
                        modifier = Modifier.padding(end = 8.dp),
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Aggiungi tessera")
                    }
                },
            )
        },
        floatingActionButton = {
            SmallFloatingActionButton(onClick = onSettings) {
                Icon(Icons.Filled.Settings, contentDescription = "Impostazioni")
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            if (update != null) {
                UpdateBanner(update = update, onDownload = onDownloadUpdate)
            }
            if (cards.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Nessuna tessera.\nTocca + in alto per aggiungere la prima.",
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                CardGrid(
                    frequent = frequent,
                    others = others,
                    logoStore = logoStore,
                    onOpen = onOpen,
                )
            }
        }
    }
}

@Composable
private fun UpdateBanner(update: UpdateInfo, onDownload: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, top = 8.dp, end = 12.dp),
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 8.dp, end = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Aggiornamento disponibile: ${update.versionName}",
                modifier = Modifier.weight(1f),
            )
            Button(onClick = onDownload) {
                Text("Scarica")
            }
        }
    }
}

@Composable
private fun CardGrid(
    frequent: List<Card>,
    others: List<Card>,
    logoStore: LogoStore?,
    onOpen: (Card) -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 150.dp),
        modifier = Modifier.fillMaxSize(),
        // Spazio in fondo perché l'ingranaggio non copra l'ultima riga.
        contentPadding = PaddingValues(start = 12.dp, top = 12.dp, end = 12.dp, bottom = 80.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (frequent.isNotEmpty()) {
            item(key = "header-frequent", span = { GridItemSpan(maxLineSpan) }) {
                SectionLabel("Più usate")
            }
            items(frequent, key = { it.id }) { card ->
                CardTile(card = card, logoStore = logoStore, onClick = { onOpen(card) })
            }
            if (others.isNotEmpty()) {
                item(key = "header-others", span = { GridItemSpan(maxLineSpan) }) {
                    SectionLabel("Tutte le altre")
                }
            }
        }
        items(others, key = { it.id }) { card ->
            CardTile(card = card, logoStore = logoStore, onClick = { onOpen(card) })
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 4.dp),
    )
}

@Composable
private fun CardTile(card: Card, logoStore: LogoStore?, onClick: () -> Unit) {
    // Catena riconosciuta dal nome: dà il colore del riquadro e, salvo un
    // sito scritto a mano nella tessera, anche il logo.
    val brand = remember(card.name) { findBrand(card.name) }
    val logoDomain = remember(card.name, card.site) { logoDomainFor(card.name, card.site) }
    val logo = if (logoStore != null && logoDomain != null) logoStore.logos[logoDomain] else null

    // Il logo si carica dal telefono o, la prima volta, dalla rete.
    LaunchedEffect(logoDomain, logoStore, logoStore?.generation) {
        if (logoStore != null && logoDomain != null) logoStore.ensure(logoDomain)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1.586f) // proporzioni di una tessera vera
            .clip(RoundedCornerShape(14.dp))
            .background(brand?.let { Color(it.color) } ?: tileColor(card.name))
            .clickable(onClick = onClick)
            .padding(12.dp),
    ) {
        if (logo != null) {
            // Fondo bianco: molti loghi hanno lo sfondo trasparente.
            Image(
                bitmap = logo,
                contentDescription = null,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White)
                    .padding(4.dp),
            )
        } else {
            Text(
                text = initials(card.name),
                color = Color.White.copy(alpha = 0.28f),
                fontSize = 40.sp,
                fontWeight = FontWeight.Black,
                modifier = Modifier.align(Alignment.TopEnd),
            )
        }
        Text(
            text = card.name,
            color = Color.White,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.BottomStart),
        )
    }
}

private val TILE_COLORS = listOf(
    Color(0xFF1E5AA8),
    Color(0xFFB3261E),
    Color(0xFF1B7F5C),
    Color(0xFF8E3B9E),
    Color(0xFFC25E00),
    Color(0xFF00707F),
    Color(0xFF5B5F97),
    Color(0xFF9C2F5A),
    Color(0xFF3F6B1F),
    Color(0xFF37474F),
)

/** Stesso nome, stesso colore: la tessera si riconosce a colpo d'occhio. */
private fun tileColor(name: String): Color =
    TILE_COLORS[Math.floorMod(name.trim().lowercase().hashCode(), TILE_COLORS.size)]

private fun initials(name: String): String =
    name.trim()
        .split(Regex("\\s+"))
        .filter { it.isNotEmpty() }
        .take(2)
        .joinToString("") { it.take(1).uppercase() }
