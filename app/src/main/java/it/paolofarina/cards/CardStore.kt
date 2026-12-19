package it.paolofarina.cards

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.math.pow

data class Card(
    val id: String,
    val name: String,
    val code: String,
    val format: String,
    /** Quante volte la tessera è stata aperta dall'elenco, in totale. */
    val uses: Int = 0,
    /** Punteggio d'uso al momento di [lastUsed]: cala col passare dei giorni. */
    val score: Double = 0.0,
    /** Ultima apertura dall'elenco, in millisecondi. 0 se mai aperta. */
    val lastUsed: Long = 0L,
    /**
     * Sito da cui prendere il logo, scritto a mano. Vuoto: decide il
     * catalogo in base al nome. Vedi [logoDomainFor].
     */
    val site: String = "",
)

/** Quante tessere al massimo finiscono nella sezione "Più usate". */
const val FREQUENT_COUNT = 4

/** Sotto questa soglia la tessera esce da "Più usate" anche se c'è posto. */
const val MIN_FREQUENT_SCORE = 0.2

private const val DAY_MS = 86_400_000.0

/**
 * Punteggio d'uso a un dato istante. Ogni apertura vale 1 punto e il
 * punteggio si dimezza ogni [halfLifeDays] giorni: conta sia quanto spesso
 * sia quanto di recente. Una tessera usata ogni giorno per un anno e poi
 * abbandonata viene superata in poche settimane, non dopo un altro anno.
 */
fun Card.scoreAt(now: Long, halfLifeDays: Int): Double {
    if (lastUsed <= 0L) return 0.0
    val days = (now - lastUsed).coerceAtLeast(0L) / DAY_MS
    return score * 0.5.pow(days / halfLifeDays)
}

/** La tessera dopo un'apertura avvenuta all'istante [now]. */
fun Card.usedAt(now: Long, halfLifeDays: Int): Card =
    copy(uses = uses + 1, score = scoreAt(now, halfLifeDays) + 1.0, lastUsed = now)

/**
 * Divide l'elenco in due: le più usate di recente (dal punteggio più alto in
 * giù) e tutte le altre in ordine alfabetico. Con poche tessere la divisione
 * non serve e resta solo l'ordine alfabetico.
 */
fun splitByUse(cards: List<Card>, now: Long, halfLifeDays: Int): Pair<List<Card>, List<Card>> {
    val alphabetical = cards.sortedBy { it.name.lowercase() }
    if (alphabetical.size <= FREQUENT_COUNT) return emptyList<Card>() to alphabetical

    // L'ordinamento è stabile: a parità di punteggio vale l'ordine alfabetico.
    val frequent = alphabetical
        .filter { it.scoreAt(now, halfLifeDays) >= MIN_FREQUENT_SCORE }
        .sortedByDescending { it.scoreAt(now, halfLifeDays) }
        .take(FREQUENT_COUNT)
    val frequentIds = frequent.map { it.id }.toSet()
    return frequent to alphabetical.filterNot { it.id in frequentIds }
}

/** Valore del campo "app" che identifica un file prodotto da Tessere. */
const val EXPORT_APP_ID = "it.paolofarina.cards"

/** Formato del file: lo stesso per il salvataggio interno e per l'esportazione. */
fun cardsToJson(cards: List<Card>): String {
    val array = JSONArray()
    for (card in cards) {
        array.put(
            JSONObject()
                .put("id", card.id)
                .put("name", card.name)
                .put("code", card.code)
                .put("format", card.format)
                .put("uses", card.uses)
                .put("score", card.score)
                .put("lastUsed", card.lastUsed)
                .put("site", card.site)
        )
    }
    // "app" in testa: è l'intestazione che l'importazione cerca per
    // riconoscere i file prodotti da questa app.
    return JSONObject()
        .put("app", EXPORT_APP_ID)
        .put("version", 1)
        .put("cards", array)
        .toString(2)
}

/** Contenuto di un file scelto per l'importazione. */
data class ImportFile(
    val cards: List<Card>,
    /** Vero se il file porta l'intestazione di Tessere. */
    val fromApp: Boolean,
)

/**
 * Legge un file da importare. Lancia un'eccezione se non ha la struttura di
 * un file di tessere. Un file con la struttura giusta ma senza intestazione
 * viene letto lo stesso: sarà l'utente, avvisato, a decidere se fidarsi.
 */
fun parseImportFile(text: String): ImportFile {
    val root = JSONObject(text)
    return ImportFile(
        cards = cardsFromJson(root),
        fromApp = root.optString("app") == EXPORT_APP_ID,
    )
}

/** Lancia un'eccezione se il testo non è un file di tessere valido. */
fun cardsFromJson(text: String): List<Card> = cardsFromJson(JSONObject(text))

private fun cardsFromJson(root: JSONObject): List<Card> {
    val array = root.getJSONArray("cards")
    return (0 until array.length()).map { i ->
        val item = array.getJSONObject(i)
        Card(
            id = item.getString("id"),
            name = item.getString("name"),
            code = item.getString("code"),
            format = item.optString("format", DEFAULT_FORMAT),
            uses = item.optInt("uses", 0),
            score = item.optDouble("score", 0.0),
            lastUsed = item.optLong("lastUsed", 0L),
            site = item.optString("site", ""),
        )
    }
}

data class ImportResult(val added: Int, val skipped: Int)

/** Esito dell'importazione, in una frase per l'utente. */
fun importSummary(result: ImportResult): String = when {
    result.added == 0 && result.skipped == 0 -> "Nessuna tessera trovata."
    result.added == 0 -> "Nessuna tessera nuova: quelle trovate c'erano già."
    result.skipped == 0 -> "Importate ${result.added} tessere."
    else -> "Importate ${result.added} tessere, ${result.skipped} già presenti."
}

/**
 * Unisce le tessere importate a quelle presenti. Una tessera è "già
 * presente" se ha lo stesso identificativo oppure lo stesso codice nello
 * stesso formato: in quel caso resta quella locale.
 *
 * Le statistiche d'uso si conservano solo se l'elenco locale è vuoto, cioè
 * quando si ripristina un backup. Se invece si aggiungono tessere a un
 * elenco esistente (per esempio quelle di un familiare), le sue abitudini
 * non devono decidere l'ordine su questo telefono.
 */
fun mergeImported(existing: List<Card>, imported: List<Card>): Pair<List<Card>, ImportResult> {
    val keepStats = existing.isEmpty()
    val result = existing.toMutableList()
    var skipped = 0
    for (card in imported) {
        val duplicate = result.any {
            it.id == card.id || (it.code == card.code && it.format == card.format)
        }
        if (duplicate || card.name.isBlank() || card.code.isBlank()) {
            skipped++
        } else {
            result.add(if (keepStats) card else card.copy(uses = 0, score = 0.0, lastUsed = 0L))
        }
    }
    return result to ImportResult(added = result.size - existing.size, skipped = skipped)
}

/**
 * Tessere salvate in un solo file JSON nella memoria privata dell'app.
 * Nessun database: sono poche decine di righe.
 */
class CardStore private constructor(context: Context) {

    companion object {
        @Volatile
        private var instance: CardStore? = null

        /**
         * Un solo elenco per tutta l'app. Aprendo un file di tessere da
         * un'altra app, Android può creare una seconda schermata: se ognuna
         * avesse il suo elenco in memoria, l'ultima a salvare cancellerebbe
         * le modifiche dell'altra.
         */
        fun shared(context: Context): CardStore =
            instance ?: synchronized(this) {
                instance ?: CardStore(context.applicationContext).also { instance = it }
            }
    }

    private val file = File(context.filesDir, "cards.json")

    val cards = mutableStateListOf<Card>()

    init {
        cards.addAll(load())
    }

    fun get(id: String): Card? = cards.firstOrNull { it.id == id }

    fun save(card: Card) {
        val index = cards.indexOfFirst { it.id == card.id }
        if (index >= 0) cards[index] = card else cards.add(card)
        persist()
    }

    /** Conta un'apertura: serve a portare in cima le tessere più usate. */
    fun markUsed(id: String, halfLifeDays: Int) {
        val index = cards.indexOfFirst { it.id == id }
        if (index < 0) return
        cards[index] = cards[index].usedAt(System.currentTimeMillis(), halfLifeDays)
        persist()
    }

    fun delete(id: String) {
        cards.removeAll { it.id == id }
        persist()
    }

    fun exportJson(): String = cardsToJson(cards.toList())

    /** Aggiunge le tessere che mancano; quelle già presenti restano come sono. */
    fun importCards(imported: List<Card>): ImportResult {
        val (merged, result) = mergeImported(cards.toList(), imported)
        if (result.added > 0) {
            cards.clear()
            cards.addAll(merged)
            persist()
        }
        return result
    }

    private fun persist() {
        val text = cardsToJson(cards.toList())

        // Scrittura su file temporaneo e rinomina: se l'app viene chiusa a
        // metà, il file buono resta intatto.
        val temp = File(file.parentFile, file.name + ".tmp")
        temp.writeText(text)
        if (!temp.renameTo(file)) {
            file.writeText(text)
            temp.delete()
        }
    }

    private fun load(): List<Card> {
        if (!file.exists()) return emptyList()
        return try {
            cardsFromJson(file.readText())
        } catch (e: Exception) {
            // File illeggibile: lo mettiamo da parte invece di sovrascriverlo.
            runCatching {
                file.copyTo(File(file.parentFile, "cards.json.bak"), overwrite = true)
            }
            emptyList()
        }
    }
}
