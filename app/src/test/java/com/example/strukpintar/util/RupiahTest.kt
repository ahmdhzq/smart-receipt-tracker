package com.example.strukpintar.util

import org.junit.Assert.assertEquals
import org.junit.Test

class RupiahTest {
    @Test
    fun format_pemisahRibuanTitik() {
        assertEquals("Rp 0", Rupiah.format(0))
        assertEquals("Rp 500", Rupiah.format(500))
        assertEquals("Rp 12.500", Rupiah.format(12_500))
        assertEquals("Rp 1.250.000", Rupiah.format(1_250_000))
        assertEquals("-Rp 5.000", Rupiah.format(-5_000))
    }

    @Test
    fun reportFormatter_menyusunTeksLaporan() {
        val text = ReportFormatter.build(
            "Desember 2026", 100_000,
            listOf("Belanja" to 75_000L, "Makanan & Minuman" to 25_000L)
        )
        assertEquals(
            "Laporan Pengeluaran - Desember 2026\n" +
                "Total: Rp 100.000\n\n" +
                "- Belanja: Rp 75.000 (75%)\n" +
                "- Makanan & Minuman: Rp 25.000 (25%)\n\n" +
                "Dicatat dengan StrukPintar",
            text
        )
    }

    @Test
    fun reportFormatter_kosong() {
        val text = ReportFormatter.build("Desember 2026", 0, emptyList())
        assertEquals(true, text.contains("Belum ada pengeluaran"))
        assertEquals(0, ReportFormatter.percent(10, 0))
    }
}
