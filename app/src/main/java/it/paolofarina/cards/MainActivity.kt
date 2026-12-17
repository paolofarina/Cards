package it.paolofarina.cards

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val store = CardStore(applicationContext)
        val settings = Settings(applicationContext)
        setContent {
            CardsTheme {
                CardsApp(store, settings)
            }
        }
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
 * ("list", "new", "settings", "view:ID", "edit:ID") che sopravvive alla
 * rotazione.
 */
@Composable
fun CardsApp(store: CardStore, settings: Settings) {
    var route by rememberSaveable { mutableStateOf("list") }

    val id = route.substringAfter(':', "")
    val card = if (id.isEmpty()) null else store.get(id)
    val screen = when {
        route == "new" -> "new"
        route == "settings" -> "settings"
        route.startsWith("view:") && card != null -> "view"
        route.startsWith("edit:") && card != null -> "edit"
        else -> "list"
    }

    BackHandler(enabled = screen != "list") {
        route = if (screen == "edit") "view:$id" else "list"
    }

    when (screen) {
        "new" -> key(route) {
            EditScreen(
                existing = null,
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
            onBack = { route = "list" },
        )

        else -> ListScreen(
            cards = store.cards.toList(),
            halfLifeDays = settings.halfLifeDays,
            onOpen = { opened ->
                store.markUsed(opened.id, settings.halfLifeDays)
                route = "view:${opened.id}"
            },
            onAdd = { route = "new" },
            onSettings = { route = "settings" },
        )
    }
}
