package it.paolofarina.cards

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class Card(
    val id: String,
    val name: String,
    val code: String,
    val format: String,
    /** Quante volte la tessera è stata aperta dall'elenco. */
    val uses: Int = 0,
)

/** Quante tessere al massimo finiscono nella sezione "Più usate". */
const val FREQUENT_COUNT = 4

/**
 * Divide l'elenco in due: le più aperte (dalla più usata in giù) e tutte le
 * altre in ordine alfabetico. Con poche tessere la divisione non serve e
 * resta solo l'ordine alfabetico.
 */
fun splitByUse(cards: List<Card>): Pair<List<Card>, List<Card>> {
    val alphabetical = cards.sortedBy { it.name.lowercase() }
    if (alphabetical.size <= FREQUENT_COUNT) return emptyList<Card>() to alphabetical

    // L'ordinamento è stabile: a parità di aperture vale l'ordine alfabetico.
    val frequent = alphabetical
        .filter { it.uses > 0 }
        .sortedByDescending { it.uses }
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
        val card = cards[index]
        cards[index] = card.copy(uses = card.uses + 1)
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
