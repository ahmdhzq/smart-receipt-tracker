package com.example.strukpintar.util

import java.math.BigDecimal
import java.time.LocalDate

data class CsvItem(val name: String, val quantity: Double, val amount: Long)

data class CsvExpense(
    val date: LocalDate,
    val store: String,
    val category: String,
    val total: Long,
    val items: List<CsvItem>
)

/**
 * Menyusun file CSV (RFC 4180) dari daftar transaksi. Kotlin murni agar mudah diuji.
 *
 * Satu baris per item belanja. "Total Transaksi" hanya diisi pada baris pertama tiap transaksi,
 * sehingga menjumlahkan kolom itu di Excel/Sheets tidak menghitung dobel.
 * Transaksi tanpa item tetap muncul sebagai satu baris dengan kolom item kosong.
 */
object CsvExporter {
    /** BOM UTF-8 supaya Excel membaca karakter non-ASCII dengan benar. */
    const val BOM = "\uFEFF"
    private const val EOL = "\r\n"

    val HEADER = listOf("Tanggal", "Toko", "Kategori", "Item", "Jumlah", "Harga Item", "Total Transaksi")

    fun build(expenses: List<CsvExpense>): String {
        val sb = StringBuilder()
        sb.append(row(HEADER))
        for (e in expenses) {
            if (e.items.isEmpty()) {
                sb.append(row(listOf(e.date.toString(), text(e.store), text(e.category), "", "", "", e.total.toString())))
            } else {
                e.items.forEachIndexed { i, item ->
                    sb.append(
                        row(
                            listOf(
                                e.date.toString(), text(e.store), text(e.category),
                                text(item.name), number(item.quantity), item.amount.toString(),
                                if (i == 0) e.total.toString() else ""
                            )
                        )
                    )
                }
            }
        }
        return sb.toString()
    }

    private fun row(cells: List<String>): String = cells.joinToString(",") { quote(it) } + EOL

    /** Kolom teks berasal dari OCR/pengguna; awalan = + - @ bisa dijalankan sebagai rumus oleh Excel, jadi dinetralkan. */
    internal fun text(value: String): String {
        val v = value.trim()
        return if (v.isNotEmpty() && v[0] in FORMULA_PREFIXES) "'$v" else v
    }

    private val FORMULA_PREFIXES = charArrayOf('=', '+', '-', '@', '\t', '\r')

    private fun quote(cell: String): String =
        if (cell.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"" + cell.replace("\"", "\"\"") + "\"" else cell

    /** 2.0 -> "2", 1.5 -> "1.5" (titik desimal agar dibaca sebagai angka oleh Sheets). */
    internal fun number(q: Double): String = BigDecimal.valueOf(q).stripTrailingZeros().toPlainString()
}
