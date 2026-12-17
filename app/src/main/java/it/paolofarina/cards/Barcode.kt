package it.paolofarina.cards

import android.graphics.Bitmap
import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter
import com.google.zxing.common.BitMatrix

const val DEFAULT_FORMAT = "CODE_128"

/** Formati selezionabili a mano: identificativo ZXing ed etichetta. */
val FORMATS: List<Pair<String, String>> = listOf(
    "CODE_128" to "Code 128",
    "EAN_13" to "EAN-13",
    "EAN_8" to "EAN-8",
    "UPC_A" to "UPC-A",
    "UPC_E" to "UPC-E",
    "CODE_39" to "Code 39",
    "CODE_93" to "Code 93",
    "ITF" to "ITF",
    "CODABAR" to "Codabar",
    "QR_CODE" to "QR",
    "DATA_MATRIX" to "Data Matrix",
    "PDF_417" to "PDF417",
    "AZTEC" to "Aztec",
)

private val TWO_D = setOf("QR_CODE", "DATA_MATRIX", "PDF_417", "AZTEC")

fun formatLabel(format: String): String =
    FORMATS.firstOrNull { it.first == format }?.second ?: format

/** Restituisce null se il codice non è rappresentabile nel formato dato. */
fun encodeBarcode(code: String, format: String): BitMatrix? =
    try {
        // Larghezza e altezza 0: ZXing restituisce la dimensione naturale,
        // un pixel per modulo. L'ingrandimento lo facciamo noi.
        MultiFormatWriter().encode(code, BarcodeFormat.valueOf(format), 0, 0)
    } catch (e: Exception) {
        null
    }

/**
 * Disegna il codice ingrandito di un fattore intero, così ogni barra ha
 * bordi netti e larghezza esatta: è quello che serve ai lettori di cassa.
 */
fun buildBarcodeBitmap(
    code: String,
    format: String,
    maxWidthPx: Int,
    barHeightPx: Int,
    max2DHeightPx: Int,
): Bitmap? {
    if (maxWidthPx <= 0) return null
    val matrix = encodeBarcode(code, format) ?: return null
    val twoD = format in TWO_D

    var scale = maxWidthPx / matrix.width
    if (twoD) scale = minOf(scale, max2DHeightPx / matrix.height)
    if (scale < 1) scale = 1

    val width = matrix.width * scale
    val height = if (twoD) matrix.height * scale else barHeightPx
    val pixels = IntArray(width * height)
    val black = 0xFF000000.toInt()
    val white = 0xFFFFFFFF.toInt()

    for (y in 0 until height) {
        // I codici lineari hanno una sola riga, ripetuta per tutta l'altezza.
        val sourceY = if (twoD) y / scale else 0
        val offset = y * width
        for (x in 0 until width) {
            pixels[offset + x] = if (matrix.get(x / scale, sourceY)) black else white
        }
    }
    return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
}
