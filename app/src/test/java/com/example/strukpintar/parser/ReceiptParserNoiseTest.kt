package com.example.strukpintar.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Struk dengan salah baca OCR khas thermal: parser harus tetap mengambil total dan tanggal yang benar. */
class ReceiptParserNoiseTest {

    @Test fun totalDenganHurufOdiperbaikiSebelumDiparse() {
        val text = """
            TOKO SINAR
            O5/12/2O26 14:32
            Susu UHT 1 l2.5OO
            Roti 1 5.OOO
            TOTAL 17.5OO
            TUNAI 2O.OOO
            KEMBALI 2.5OO
        """.trimIndent()
        val r = ReceiptParser.parse(text)
        assertEquals(17_500L, r.total)
        assertEquals(java.time.LocalDate.of(2026, 12, 5), r.date)
    }

    @Test fun kualitasLebihTinggiUntukHasilLebihLengkap() {
        val empty = ParsedReceipt(null, null, null)
        val full = ParsedReceipt("Toko", 10_000L, java.time.LocalDate.of(2026, 12, 5), listOf(ParsedItem("A", 1.0, 10_000L)))
        assertTrue(full.quality > empty.quality)
        assertTrue(empty.worthSecondLook)
        assertTrue(!full.worthSecondLook)
    }

    @Test fun itemYangCocokDenganTotalDiberiBonus() {
        val d = java.time.LocalDate.of(2026, 12, 5)
        val match = ParsedReceipt("T", 10_000L, d, listOf(ParsedItem("A", 1.0, 10_000L)))
        val noMatch = ParsedReceipt("T", 10_000L, d, listOf(ParsedItem("A", 1.0, 9_000L)))
        assertTrue(match.quality > noMatch.quality)
    }
}
