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
)

/** Quante tessere al massimo finiscono nella sezione "Più usate". */
const val FREQUENT_COUNT = 4

/** Ogni apertura vale 1 punto; il punteggio si dimezza ogni tot giorni. */
const val HALF_LIFE_DAYS = 14.0

/** Sotto questa soglia la tessera esce da "Più usate" anche se c'è posto. */
const val MIN_FREQUENT_SCORE = 0.2

private const val DAY_MS = 86_400_000.0

/**
 * Punteggio d'uso a un dato istante. Conta sia quanto spesso sia quanto di
 * recente: una tessera usata ogni giorno per un anno e poi abbandonata perde
 * metà del punteggio ogni [HALF_LIFE_DAYS] giorni, quindi una nuova abitudine
 * la supera in un paio di settimane invece che in un anno.
 */
fun Card.scoreAt(now: Long): Double {
    if (lastUsed <= 0L) return 0.0
    val days = (now - lastUsed).coerceAtLeast(0L) / DAY_MS
    return score * 0.5.pow(days / HALF_LIFE_DAYS)
}

/** La tessera dopo un'apertura avvenuta all'istante [now]. */
fun Card.usedAt(now: Long): Card =
    copy(uses = uses + 1, score = scoreAt(now) + 1.0, lastUsed = now)

/**
 * Divide l'elenco in due: le più usate di recente (dal punteggio più alto in
 * giù) e tutte le altre in ordine alfabetico. Con poche tessere la divisione
 * non serve e resta solo l'ordine alfabetico.
 */
fun splitByUse(cards: List<Card>, now: Long): Pair<List<Card>, List<Card>> {
    val alphabetical = cards.sortedBy { it.name.lowercase() }
    if (alphabetical.size <= FREQUENT_COUNT) return emptyList<Card>() to alphabetical

    // L'ordinamento è stabile: a parità di punteggio vale l'ordine alfabetico.
    val frequent = alphabetical
        .filter { it.scoreAt(now) >= MIN_FREQUENT_SCORE }
        .sortedByDescending { it.scoreAt(now) }
        .take(FREQUENT_COUNT)
    val frequentIds = frequent.map { it.id }.toSet()
    return frequent to alphabetical.filterNot { it.id in frequentIds }
}

/**
 * Tessere salvate in un solo file JSON nella memoria privata dell'app.
 * Nessun database: sono poche decine di righe.
 */
class CardStore(context: Context) {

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
    fun markUsed(id: String) {
        val index = cards.indexOfFirst { it.id == id }
        if (index < 0) return
        cards[index] = cards[index].usedAt(System.currentTimeMillis())
        persist()
    }

    fun delete(id: String) {
        cards.removeAll { it.id == id }
        persist()
    }

    private fun persist() {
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
            )
        }
        val text = JSONObject().put("version", 1).put("cards", array).toString()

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
            val array = JSONObject(file.readText()).getJSONArray("cards")
            (0 until array.length()).map { i ->
                val item = array.getJSONObject(i)
                Card(
                    id = item.getString("id"),
                    name = item.getString("name"),
                    code = item.getString("code"),
                    format = item.optString("format", DEFAULT_FORMAT),
                    uses = item.optInt("uses", 0),
                    score = item.optDouble("score", 0.0),
                    lastUsed = item.optLong("lastUsed", 0L),
                )
            }
        } catch (e: Exception) {
            // File illeggibile: lo mettiamo da parte invece di sovrascriverlo.
            runCatching {
                file.copyTo(File(file.parentFile, "cards.json.bak"), overwrite = true)
            }
            emptyList()
        }
    }
}
