package com.example.strukpintar.util

/** Format angka ke Rupiah: 12500 -> "Rp 12.500". Kotlin murni agar hasilnya sama di semua perangkat. */
object Rupiah {
    fun format(amount: Long): String {
        val negative = amount < 0
        val digits = Math.abs(amount).toString()
        val grouped = digits.reversed().chunked(3).joinToString(".").reversed()
        return (if (negative) "-Rp " else "Rp ") + grouped
    }
}
