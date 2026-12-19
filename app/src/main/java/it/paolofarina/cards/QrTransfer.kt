package it.paolofarina.cards

import java.io.ByteArrayOutputStream
import java.util.UUID
import java.util.zip.CRC32
import java.util.zip.Deflater
import java.util.zip.Inflater

/*
 * Passaggio delle tessere da un telefono all'altro con uno o più QR.
 *
 * Il JSON dell'esportazione è troppo grande per un QR (ce ne stanno circa
 * 13 tessere), quindi qui viaggiano solo nome, codice e formato, compressi.
 * Il risultato è scritto in Base45, l'alfabeto che i QR codificano nel modo
 * più denso. Così in un QR comodo da leggere entrano circa 60 tessere; oltre,
 * il contenuto viene diviso in più QR da leggere in qualsiasi ordine.
 *
 * Ogni QR ha la forma  TSR1:<impronta>:<parte>/<totale>:<dati>
 * L'impronta è uguale per tutte le parti della stessa esportazione: serve a
 * non mescolare parti di esportazioni diverse e a verificare il risultato.
 */

/** Massimo di caratteri di dati per QR: resta leggibile da schermo a schermo. */
const val QR_CHUNK_CHARS = 1500

private const val QR_PREFIX = "TSR1"
private const val MAX_PARTS = 99
private const val MAX_UNPACKED_BYTES = 1_000_000
private const val BASE45 = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ $%*+-./:"

fun base45Encode(bytes: ByteArray): String {
    val out = StringBuilder(bytes.size * 3 / 2 + 2)
    var i = 0
    while (i + 1 < bytes.size) {
        val n = (bytes[i].toInt() and 0xFF) * 256 + (bytes[i + 1].toInt() and 0xFF)
        out.append(BASE45[n % 45]).append(BASE45[n / 45 % 45]).append(BASE45[n / 2025])
        i += 2
    }
    if (i < bytes.size) {
        val n = bytes[i].toInt() and 0xFF
        out.append(BASE45[n % 45]).append(BASE45[n / 45])
    }
    return out.toString()
}

/** Lancia IllegalArgumentException se il testo non è Base45 valido. */
fun base45Decode(text: String): ByteArray {
    require(text.length % 3 != 1) { "Lunghezza Base45 non valida" }
    val out = ByteArrayOutputStream(text.length * 2 / 3)
    var i = 0
    while (i < text.length) {
        val c0 = base45Value(text[i])
        val c1 = base45Value(text[i + 1])
        if (i + 2 < text.length) {
            val n = c0 + c1 * 45 + base45Value(text[i + 2]) * 2025
            require(n <= 0xFFFF) { "Gruppo Base45 fuori intervallo" }
            out.write(n shr 8)
            out.write(n and 0xFF)
            i += 3
        } else {
            val n = c0 + c1 * 45
            require(n <= 0xFF) { "Gruppo Base45 fuori intervallo" }
            out.write(n)
            i += 2
        }
    }
    return out.toByteArray()
}

private fun base45Value(c: Char): Int {
    val value = BASE45.indexOf(c)
    require(value >= 0) { "Carattere non Base45" }
    return value
}

private fun deflate(bytes: ByteArray): ByteArray {
    val deflater = Deflater(Deflater.BEST_COMPRESSION)
    deflater.setInput(bytes)
    deflater.finish()
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(4096)
    while (!deflater.finished()) {
        out.write(buffer, 0, deflater.deflate(buffer))
    }
    deflater.end()
    return out.toByteArray()
}

private fun inflate(bytes: ByteArray): ByteArray {
    val inflater = Inflater()
    inflater.setInput(bytes)
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(4096)
    try {
        while (!inflater.finished()) {
            val count = inflater.inflate(buffer)
            require(count > 0 || inflater.finished()) { "Dati compressi incompleti" }
            out.write(buffer, 0, count)
            require(out.size() <= MAX_UNPACKED_BYTES) { "Dati troppo grandi" }
        }
    } finally {
        inflater.end()
    }
    return out.toByteArray()
}

// Nome e codice possono contenere tabulazioni o a capo (per esempio il testo
// di una tessera QR): li proteggiamo, perché qui fanno da separatori.
private fun escapeField(value: String): String =
    value.replace("\\", "\\\\").replace("\t", "\\t").replace("\n", "\\n").replace("\r", "\\r")

private fun unescapeField(value: String): String {
    val out = StringBuilder(value.length)
    var i = 0
    while (i < value.length) {
        val c = value[i]
        if (c == '\\' && i + 1 < value.length) {
            when (value[i + 1]) {
                't' -> out.append('\t')
                'n' -> out.append('\n')
                'r' -> out.append('\r')
                else -> out.append(value[i + 1])
            }
            i += 2
        } else {
            out.append(c)
            i++
        }
    }
    return out.toString()
}

private fun fingerprint(packed: String): String {
    val crc = CRC32()
    crc.update(packed.toByteArray(Charsets.US_ASCII))
    return "%08X".format(crc.value)
}

/** Il contenuto dei QR da mostrare, in ordine. Lista vuota se non ci sono tessere. */
fun cardsToQrChunks(cards: List<Card>, chunkChars: Int = QR_CHUNK_CHARS): List<String> {
    if (cards.isEmpty()) return emptyList()
    val text = cards.joinToString("\n") {
        escapeField(it.name) + "\t" + escapeField(it.code) + "\t" + it.format
    }
    val packed = base45Encode(deflate(text.toByteArray(Charsets.UTF_8)))
    val id = fingerprint(packed)
    val pieces = packed.chunked(chunkChars)
    require(pieces.size <= MAX_PARTS) { "Troppe tessere per i QR" }
    return pieces.mapIndexed { index, piece -> "$QR_PREFIX:$id:${index + 1}/${pieces.size}:$piece" }
}

private data class QrPart(
    val id: String,
    val index: Int,
    val total: Int,
    val data: String,
    val raw: String,
)

private fun parseQrPart(raw: String): QrPart? {
    val fields = raw.trim().split(":", limit = 4)
    if (fields.size != 4 || fields[0] != QR_PREFIX) return null
    val position = fields[2].split("/")
    if (position.size != 2) return null
    val index = position[0].toIntOrNull() ?: return null
    val total = position[1].toIntOrNull() ?: return null
    if (total !in 1..MAX_PARTS || index !in 1..total || fields[3].isEmpty()) return null
    return QrPart(id = fields[1], index = index, total = total, data = fields[3], raw = raw.trim())
}

sealed interface QrStep {
    /** Il QR letto non contiene tessere di questa app, oppure è rovinato. */
    data object Invalid : QrStep

    /** Parte letta; ne mancano altre. [parts] va ripassato alla lettura successiva. */
    data class NeedMore(val parts: List<String>, val have: Int, val total: Int) : QrStep

    /** Tutte le parti lette: ecco le tessere. */
    data class Complete(val cards: List<Card>) : QrStep
}

/**
 * Aggiunge un QR appena letto a quelli già raccolti. Le parti di
 * un'esportazione diversa da quella appena letta vengono scartate.
 */
fun acceptQrPart(collected: List<String>, scanned: String): QrStep {
    val latest = parseQrPart(scanned) ?: return QrStep.Invalid

    val parts = sortedMapOf<Int, QrPart>()
    for (raw in collected) {
        val part = parseQrPart(raw) ?: continue
        if (part.id == latest.id && part.total == latest.total) parts[part.index] = part
    }
    parts[latest.index] = latest

    if (parts.size < latest.total) {
        return QrStep.NeedMore(
            parts = parts.values.map { it.raw },
            have = parts.size,
            total = latest.total,
        )
    }

    return try {
        val packed = parts.values.joinToString("") { it.data }
        require(fingerprint(packed) == latest.id) { "Impronta non corrispondente" }
        val text = inflate(base45Decode(packed)).toString(Charsets.UTF_8)
        val cards = text.split("\n").filter { it.isNotEmpty() }.map { line ->
            val fields = line.split("\t")
            // Almeno tre campi: quelli in più, di versioni future, si ignorano.
            require(fields.size >= 3) { "Riga non valida" }
            Card(
                id = UUID.randomUUID().toString(),
                name = unescapeField(fields[0]),
                code = unescapeField(fields[1]),
                format = fields[2],
            )
        }
        QrStep.Complete(cards)
    } catch (e: Exception) {
        QrStep.Invalid
    }
}
