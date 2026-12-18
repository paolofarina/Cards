package it.paolofarina.cards

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.time.LocalDate

/**
 * Apre il menu "Condividi" di Android con il file delle tessere: Drive,
 * posta, WhatsApp, Quick Share... Il file viene scritto nella cache privata
 * dell'app e prestato all'altra app solo in lettura.
 */
fun shareCardsFile(context: Context, json: String): Boolean {
    return try {
        val folder = File(context.cacheDir, "share")
        folder.mkdirs()
        // Un solo file alla volta: i precedenti non servono più.
        folder.listFiles()?.forEach { it.delete() }
        val file = File(folder, "tessere-${LocalDate.now()}.json")
        file.writeText(json)

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val send = Intent(Intent.ACTION_SEND)
            .setType("application/json")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_SUBJECT, "Tessere")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = ClipData.newRawUri("Tessere", uri)

        context.startActivity(
            Intent.createChooser(send, "Condividi tessere").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        true
    } catch (e: Exception) {
        // Nessuna app adatta, oppure file non scrivibile.
        false
    }
}

/** Legge un file aperto con "Apri con Tessere" o scelto dall'utente. */
fun readTextFromUri(context: Context, uri: Uri): String {
    val stream = context.contentResolver.openInputStream(uri) ?: error("File non leggibile")
    return stream.use { it.readBytes().toString(Charsets.UTF_8) }
}
