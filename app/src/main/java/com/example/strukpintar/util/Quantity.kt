package com.example.strukpintar.util

/** Format jumlah barang: 1.0 -> "1", 2.5 -> "2,5". */
object Quantity {
    fun format(q: Double): String =
        if (q == Math.floor(q) && !q.isInfinite()) q.toLong().toString()
        else q.toString().trimEnd('0').trimEnd('.').replace('.', ',')

    /** Menerima "2", "2,5" atau "2.5"; null bila bukan angka positif. */
    fun parse(text: String): Double? =
        text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 }
}
