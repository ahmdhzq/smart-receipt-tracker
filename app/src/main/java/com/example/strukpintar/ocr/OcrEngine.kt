package com.example.strukpintar.ocr

import android.graphics.Bitmap
import android.util.Log
import com.example.strukpintar.parser.OcrLine
import com.example.strukpintar.parser.RowGrouper
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Pembungkus ML Kit Text Recognition (model bundled: berjalan di perangkat, tanpa API key, tanpa internet).
 * API ML Kit berbasis callback, jadi dibungkus menjadi fungsi suspend agar rapi dipakai di coroutine.
 */
object OcrEngine {
    private val recognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    private const val TAG = "StrukPintar/OCR"

    /**
     * Mengembalikan teks yang sudah disusun per baris visual (lihat [RowGrouper]), karena urutan
     * bawaan ML Kit sering memisahkan label dan angkanya pada struk berkolom.
     */
    suspend fun recognize(bitmap: Bitmap): String = suspendCancellableCoroutine { cont ->
        val image = InputImage.fromBitmap(bitmap, 0)
        recognizer.process(image)
            .addOnSuccessListener { result ->
                Log.d(TAG, "Teks asli ML Kit (urutan blok):\n${result.text}")
                val lines = result.textBlocks.flatMap { it.lines }.mapNotNull { toOcrLine(it) }
                val text = if (lines.isEmpty()) result.text else RowGrouper.toText(lines)
                if (cont.isActive) cont.resume(text)
            }
            .addOnFailureListener { error -> if (cont.isActive) cont.resumeWithException(error) }
    }

    private fun toOcrLine(line: Text.Line): OcrLine? {
        val p = line.cornerPoints
        if (p != null && p.size == 4) {
            // p[0]=kiri-atas, p[1]=kanan-atas, p[3]=kiri-bawah
            val dx = (p[1].x - p[0].x).toFloat()
            val slope = if (abs(dx) > 1f) (p[1].y - p[0].y) / dx else 0f
            val height = hypot((p[3].x - p[0].x).toDouble(), (p[3].y - p[0].y).toDouble()).toFloat()
            return OcrLine(
                text = line.text,
                centerX = p.map { it.x }.average().toFloat(),
                centerY = p.map { it.y }.average().toFloat(),
                left = p.minOf { it.x }.toFloat(),
                height = height.coerceAtLeast(1f),
                slope = if (dx > 2f * height) slope else 0f // kemiringan hanya dari baris yang cukup panjang
            )
        }
        val box = line.boundingBox ?: return null
        return OcrLine(line.text, box.exactCenterX(), box.exactCenterY(), box.left.toFloat(), box.height().toFloat().coerceAtLeast(1f))
    }
}
