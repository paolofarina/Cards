package it.paolofarina.cards

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Ogni quanto l'app controlla da sola se c'è una versione nuova. */
const val UPDATE_CHECK_INTERVAL_MS = 2L * 24 * 60 * 60 * 1000

/**
 * Ultima release stabile del repository. Le build di prova sono pubblicate
 * come "prerelease" e GitHub non le restituisce qui: i telefoni vedono solo
 * le versioni uscite da main.
 */
private const val LATEST_RELEASE_URL =
    "https://api.github.com/repos/paolofarina/Cards/releases/latest"

/** Accettiamo solo indirizzi di download che puntano a questo repository. */
private const val DOWNLOAD_PREFIX = "https://github.com/paolofarina/Cards/"

data class UpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val url: String,
)

/**
 * Il numero di build è l'ultima parte del tag: "v0.1.7" -> 7. È lo stesso
 * numero usato come versionCode dell'APK, quindi basta confrontarli.
 */
fun versionCodeFromTag(tag: String): Int? = tag.substringAfterLast('.').toIntOrNull()

@Suppress("DEPRECATION")
fun installedVersionCode(context: Context): Int {
    val info = context.packageManager.getPackageInfo(context.packageName, 0)
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        info.longVersionCode.toInt()
    } else {
        info.versionCode
    }
}

/**
 * Legge l'ultima release stabile. Restituisce null se non ce n'è nessuna;
 * lancia un'eccezione se la rete non risponde. Va chiamata fuori dal thread
 * principale.
 */
fun fetchLatestRelease(): UpdateInfo? {
    val connection = URL(LATEST_RELEASE_URL).openConnection() as HttpURLConnection
    try {
        connection.connectTimeout = 10_000
        connection.readTimeout = 10_000
        connection.setRequestProperty("Accept", "application/vnd.github+json")
        connection.setRequestProperty("User-Agent", "Tessere-Android")

        val status = connection.responseCode
        if (status == HttpURLConnection.HTTP_NOT_FOUND) return null
        if (status != HttpURLConnection.HTTP_OK) throw IOException("HTTP $status")

        val json = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
        val tag = json.getString("tag_name")
        val code = versionCodeFromTag(tag) ?: return null

        // Preferiamo il link diretto all'APK; in mancanza, la pagina della release.
        var url = json.optString("html_url")
        val assets = json.optJSONArray("assets")
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.getJSONObject(i)
                if (asset.optString("name").endsWith(".apk")) {
                    url = asset.optString("browser_download_url")
                }
            }
        }
        if (!url.startsWith(DOWNLOAD_PREFIX)) return null

        return UpdateInfo(versionCode = code, versionName = tag.removePrefix("v"), url = url)
    } finally {
        connection.disconnect()
    }
}

/**
 * Controlla e ricorda l'esito. Restituisce la versione più recente di quella
 * installata, oppure null se l'app è aggiornata. Se la rete non risponde
 * lancia un'eccezione e non registra il controllo, così si riprova al
 * prossimo avvio.
 */
suspend fun checkForUpdate(context: Context, settings: Settings): UpdateInfo? {
    val latest = withContext(Dispatchers.IO) { fetchLatestRelease() }
    val update = latest?.takeIf { it.versionCode > installedVersionCode(context) }
    settings.saveUpdateCheck(System.currentTimeMillis(), update)
    return update
}

/** Apre il download nel browser: l'installazione la conferma l'utente. */
fun openUrl(context: Context, url: String) {
    try {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    } catch (e: ActivityNotFoundException) {
        // Nessun browser installato: non c'è nulla da aprire.
    }
}
