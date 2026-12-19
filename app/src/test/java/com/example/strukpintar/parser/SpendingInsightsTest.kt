package com.example.strukpintar.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class SpendingInsightsTest {
    private val today = LocalDate.of(2026, 12, 18)
    private val dec = YearMonth.of(2026, 12)
    private fun e(y: Int, m: Int, d: Int, amount: Long, c: Category = Category.BELANJA) =
        InsightExpense(LocalDate.of(y, m, d), amount, c)

    @Test fun bulanKosong_tidakAdaInsight() {
        assertTrue(SpendingInsights.build(dec, emptyList(), listOf(e(2026, 11, 3, 1000)), today).isEmpty())
    }

    @Test fun bulanBerjalan_dibandingkanSampaiTanggalSama() {
        // November: 100rb (tgl 5) + 900rb (tgl 25). Sampai tgl 18 hanya 100rb dihitung.
        val prev = listOf(e(2026, 11, 5, 100_000), e(2026, 11, 25, 900_000))
        val cur = listOf(e(2026, 12, 2, 150_000))
        val r = SpendingInsights.build(dec, cur, prev, today)
        assertEquals(Trend.UP, r[0].trend)
        assertEquals("Naik 50% dari periode yang sama bulan lalu (Rp 100.000).", r[0].text)
    }

    @Test fun bulanLalu_dibandingkanPenuh_dan_turun() {
        val nov = YearMonth.of(2026, 11)
        val prev = listOf(e(2026, 10, 3, 200_000))
        val cur = listOf(e(2026, 11, 3, 100_000))
        val r = SpendingInsights.build(nov, cur, prev, today)
        assertEquals(Trend.DOWN, r[0].trend)
        assertEquals("Turun 50% dari Oktober 2026 (Rp 200.000).", r[0].text)
    }

    @Test fun selisihKecil_dianggapSama() {
        val prev = listOf(e(2026, 11, 3, 100_000))
        val cur = listOf(e(2026, 12, 3, 103_000))
        val r = SpendingInsights.build(dec, cur, prev, today)
        assertEquals(Trend.FLAT, r[0].trend)
    }

    @Test fun tanpaDataBulanLalu_hanyaKategoriTerbesar() {
        val cur = listOf(e(2026, 12, 3, 30_000, Category.MAKANAN), e(2026, 12, 4, 70_000, Category.BELANJA))
        val r = SpendingInsights.build(dec, cur, emptyList(), today)
        assertEquals(1, r.size)
        assertEquals(Trend.TOP_CATEGORY, r[0].trend)
        assertEquals("Terbesar: Belanja, 70% dari total.", r[0].text)
    }

    @Test fun kategoriTerbesarDijumlahkanPerKategori() {
        val cur = listOf(
            e(2026, 12, 1, 40_000, Category.MAKANAN), e(2026, 12, 2, 40_000, Category.MAKANAN),
            e(2026, 12, 3, 60_000, Category.BELANJA)
        )
        val top = SpendingInsights.build(dec, cur, emptyList(), today).single()
        assertEquals("Terbesar: Makanan & Minuman, 57% dari total.", top.text)
    }

    @Test fun maksimalDuaInsight() {
        val r = SpendingInsights.build(dec, listOf(e(2026, 12, 1, 10_000)), listOf(e(2026, 11, 1, 20_000)), today)
        assertEquals(2, r.size)
    }
}
