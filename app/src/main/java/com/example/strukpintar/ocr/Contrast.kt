package com.example.strukpintar.ocr

/**
 * Hitungan kontras murni (tanpa Android) untuk [ImageEnhancer], supaya bisa diuji dengan JUnit.
 *
 * Struk thermal yang memudar menghasilkan foto pucat: huruf abu-abu muda di atas kertas putih keabuan. Peregangan
 * histogram (auto-levels) membuat huruf lebih gelap dan kertas lebih putih sebelum dibaca ulang oleh OCR.
 */
object Contrast {

    /** Kecerahan 0..255 dari komponen RGB (bobot ITU-R BT.601). */
    fun luminance(r: Int, g: Int, b: Int): Int = (r * 299 + g * 587 + b * 114) / 1000

    /**
     * Mencari batas gelap dan terang dari [histogram] (256 kotak) dengan memotong [clip] bagian ekstrem di
     * kedua ujung, agar satu titik debu atau pantulan blitz tidak menentukan skala.
     */
    fun levels(histogram: IntArray, clip: Double = 0.01): Pair<Int, Int> {
        require(histogram.size == 256)
        val total = histogram.sum().toLong()
        if (total == 0L) return 0 to 255
        val cut = (total * clip).toLong()

        var low = 0
        var seen = 0L
        while (low < 255) {
            seen += histogram[low]
            if (seen > cut) break
            low++
        }
        var high = 255
        seen = 0L
        while (high > 0) {
            seen += histogram[high]
            if (seen > cut) break
            high--
        }
        return low to high
    }

    /** Tabel pemetaan 256 nilai: [low] menjadi 0, [high] menjadi 255, di antaranya linear. */
    fun table(low: Int, high: Int): IntArray {
        // Rentang terlalu sempit = gambar hampir rata (mis. foto kosong); jangan diperbesar jadi noise.
        if (high - low < MIN_SPAN) return IntArray(256) { it }
        val span = (high - low).toFloat()
        return IntArray(256) { v -> (((v - low) / span) * 255f).toInt().coerceIn(0, 255) }
    }

    /** Rentang kecerahan di bawah ini dianggap tidak layak diregangkan. */
    const val MIN_SPAN = 24
}
