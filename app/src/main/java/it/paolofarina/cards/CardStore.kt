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
)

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
