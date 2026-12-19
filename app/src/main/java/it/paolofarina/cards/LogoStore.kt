package it.paolofarina.cards

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Sotto questo lato un'icona è troppo piccola per fare da logo. */
private const val MIN_LOGO_PX = 48

/** I loghi salvati non superano questo lato: bastano per un distintivo. */
private const val MAX_LOGO_PX = 192

private const val MAX_LOGO_BYTES = 1_500_000

/** Se un sito non ha un logo utilizzabile, si riprova dopo tre giorni. */
private const val RETRY_AFTER_MS = 3L * 24 * 60 * 60 * 1000

/**
 * Dove cercare il logo di un sito, in ordine. Prima l'icona ad alta
 * risoluzione che quasi tutti i siti espongono per le schermate Home dei
 * telefoni; poi due servizi pubblici che restituiscono l'icona di un sito.
 */
private fun logoSources(domain: String): List<String> = listOf(
    "https://$domain/apple-touch-icon.png",
    "https://www.google.com/s2/favicons?domain=$domain&sz=128",
    "https://icons.duckduckgo.com/ip3/$domain.ico",
)

private sealed interface FetchResult {
    data class Found(val bitmap: Bitmap) : FetchResult

    /** Il server ha risposto, ma senza un'immagine utilizzabile. */
    data object NotFound : FetchResult

    /** Nessuna risposta: rete assente o server irraggiungibile. */
    data object Unreachable : FetchResult
}

private fun fetchLogo(address: String): FetchResult {
    val connection = try {
        URL(address).openConnection() as HttpURLConnection
    } catch (e: Exception) {
        return FetchResult.NotFound
    }
    return try {
        connection.connectTimeout = 8_000
        connection.readTimeout = 8_000
        connection.instanceFollowRedirects = true
        // Alcuni siti rifiutano le richieste senza un browser dichiarato.
        connection.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android) Tessere")
        connection.setRequestProperty("Accept", "image/*")

        if (connection.responseCode != HttpURLConnection.HTTP_OK) return FetchResult.NotFound

        val bytes = connection.inputStream.use { input ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                out.write(buffer, 0, count)
                if (out.size() > MAX_LOGO_BYTES) return FetchResult.NotFound
            }
            out.toByteArray()
        }

        // Prima solo le dimensioni: una pagina di errore al posto
        // dell'immagine non ne ha, e un'immagine enorme va letta ridotta
        // per non esaurire la memoria.
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth < MIN_LOGO_PX || bounds.outHeight < MIN_LOGO_PX) {
            return FetchResult.NotFound
        }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > MAX_LOGO_PX * 4) {
            sample *= 2
        }
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
            ?: return FetchResult.NotFound

        val longest = maxOf(bitmap.width, bitmap.height)
        if (longest <= MAX_LOGO_PX) {
            FetchResult.Found(bitmap)
        } else {
            val scale = MAX_LOGO_PX.toFloat() / longest
            FetchResult.Found(
                Bitmap.createScaledBitmap(
                    bitmap,
                    (bitmap.width * scale).toInt().coerceAtLeast(1),
                    (bitmap.height * scale).toInt().coerceAtLeast(1),
                    true,
                )
            )
        }
    } catch (e: IOException) {
        FetchResult.Unreachable
    } catch (e: Exception) {
        FetchResult.NotFound
    } finally {
        connection.disconnect()
    }
}

/**
 * Loghi dei negozi, uno per sito. Ogni logo viene scaricato una volta sola
 * e salvato nella memoria privata dell'app; da lì in poi non serve la rete.
 */
class LogoStore private constructor(context: Context) {

    companion object {
        @Volatile
        private var instance: LogoStore? = null

        fun shared(context: Context): LogoStore =
            instance ?: synchronized(this) {
                instance ?: LogoStore(context.applicationContext).also { instance = it }
            }
    }

    private val folder = File(context.filesDir, "logos")
    private val misses = context.getSharedPreferences("logo_misses", Context.MODE_PRIVATE)

    /** Loghi pronti da disegnare, per sito. Chi li legge si aggiorna da solo. */
    val logos = mutableStateMapOf<String, ImageBitmap>()

    /** Aumenta quando si chiede di riprovare: fa ripartire le ricerche. */
    var generation by mutableIntStateOf(0)
        private set

    // Usati solo dal thread principale.
    private val busy = mutableSetOf<String>()
    private val triedThisSession = mutableSetOf<String>()

    /**
     * Fa in modo che il logo del sito sia in [logos], caricandolo dal
     * telefono o scaricandolo. Non fa nulla se c'è già, se è in corso o se
     * in questa sessione si è già provato senza successo.
     */
    suspend fun ensure(domain: String) {
        if (logos.containsKey(domain) || domain in triedThisSession || !busy.add(domain)) return
        try {
            val bitmap = withContext(Dispatchers.IO) { loadOrDownload(domain) }
            if (bitmap != null) logos[domain] = bitmap.asImageBitmap()
            triedThisSession.add(domain)
        } finally {
            busy.remove(domain)
        }
    }

    /** Dimentica i tentativi falliti: serve al pulsante "Riprova". */
    fun forgetMisses() {
        triedThisSession.clear()
        misses.edit().clear().apply()
        generation++
    }

    private fun loadOrDownload(domain: String): Bitmap? {
        val file = File(folder, "$domain.png")
        if (file.exists()) {
            BitmapFactory.decodeFile(file.path)?.let { return it }
            file.delete()
        }

        val lastMiss = misses.getLong(domain, 0L)
        if (System.currentTimeMillis() - lastMiss < RETRY_AFTER_MS) return null

        var someoneAnswered = false
        for (address in logoSources(domain)) {
            when (val result = fetchLogo(address)) {
                is FetchResult.Found -> {
                    runCatching {
                        folder.mkdirs()
                        FileOutputStream(file).use {
                            result.bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
                        }
                    }
                    return result.bitmap
                }

                is FetchResult.NotFound -> someoneAnswered = true
                is FetchResult.Unreachable -> Unit
            }
        }

        // Senza rete non segniamo nulla: si riprova al prossimo avvio.
        if (someoneAnswered) {
            misses.edit().putLong(domain, System.currentTimeMillis()).apply()
        }
        return null
    }
}
