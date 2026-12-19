package com.example.strukpintar.util

import kotlin.math.roundToInt

/** Menyusun teks laporan untuk dibagikan lewat ACTION_SEND. Kotlin murni. */
object ReportFormatter {

    fun percent(part: Long, total: Long): Int =
        if (total <= 0) 0 else (part * 100.0 / total).roundToInt()

    /** [rows] berisi pasangan (label kategori, total), sudah terurut dari terbesar. */
    fun build(monthLabel: String, total: Long, rows: List<Pair<String, Long>>): String {
        val sb = StringBuilder()
        sb.append("Laporan Pengeluaran - ").append(monthLabel).append('\n')
        sb.append("Total: ").append(Rupiah.format(total)).append("\n\n")
        if (rows.isEmpty()) {
            sb.append("Belum ada pengeluaran bulan ini.\n")
        } else {
            for ((label, amount) in rows) {
                sb.append("- ").append(label).append(": ").append(Rupiah.format(amount))
                    .append(" (").append(percent(amount, total)).append("%)\n")
            }
        }
        sb.append("\nDicatat dengan StrukPintar")
        return sb.toString()
    }
}
