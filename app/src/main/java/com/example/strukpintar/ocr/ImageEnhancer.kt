package com.example.strukpintar.ocr

import android.graphics.Bitmap
import android.graphics.Color
import android.util.Log
import androidx.core.graphics.createBitmap

/**
 * Menyiapkan salinan foto yang lebih mudah dibaca OCR: skala abu-abu + peregangan kontras ([Contrast]).
 * Dipakai hanya sebagai percobaan kedua bila bacaan pertama lemah (lihat ScanViewModel), jadi tidak
 * mengubah hasil untuk foto yang sudah bagus.
 *
 * Diproses per potongan baris agar tidak menyalin seluruh foto ke satu IntArray besar (hemat memori).
 */
object ImageEnhancer {
    private const val TAG = "StrukPintar/OCR"
    private const val CHUNK_ROWS = 64

    /** @return salinan yang sudah ditingkatkan, atau null bila tidak ada manfaatnya / memori tidak cukup. */
    fun enhance(source: Bitmap): Bitmap? = try {
        val width = source.width
        val height = source.height
        val buffer = IntArray(width * CHUNK_ROWS)

        // Lintasan 1: histogram kecerahan.
        val histogram = IntArray(256)
        forEachChunk(source, buffer) { count ->
            for (i in 0 until count) histogram[luma(buffer[i])]++
        }
        val (low, high) = Contrast.levels(histogram)
        Log.d(TAG, "Peregangan kontras: gelap=$low terang=$high")
        if (high - low < Contrast.MIN_SPAN) {
            null // foto sudah rata/kosong; tidak ada yang bisa diperbaiki
        } else {
            val table = Contrast.table(low, high)
            val out = createBitmap(width, height)
            // Lintasan 2: tulis hasil per potongan.
            var row = 0
            while (row < height) {
                val rows = minOf(CHUNK_ROWS, height - row)
                source.getPixels(buffer, 0, width, 0, row, width, rows)
                for (i in 0 until width * rows) {
                    val v = table[luma(buffer[i])]
                    buffer[i] = Color.rgb(v, v, v)
                }
                out.setPixels(buffer, 0, width, 0, row, width, rows)
                row += rows
            }
            out
        }
    } catch (e: OutOfMemoryError) {
        Log.w(TAG, "Memori tidak cukup untuk meningkatkan kontras", e)
        null
    }

    private inline fun forEachChunk(source: Bitmap, buffer: IntArray, action: (count: Int) -> Unit) {
        var row = 0
        while (row < source.height) {
            val rows = minOf(CHUNK_ROWS, source.height - row)
            source.getPixels(buffer, 0, source.width, 0, row, source.width, rows)
            action(source.width * rows)
            row += rows
        }
    }

    private fun luma(argb: Int): Int = Contrast.luminance(Color.red(argb), Color.green(argb), Color.blue(argb))
}
