package com.example.strukpintar.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class DateUtilsTest {
    @Test
    fun rentangBulan_bersambungTanpaCelah() {
        val des = DateUtils.monthRange(YearMonth.of(2026, 12))
        val jan = DateUtils.monthRange(YearMonth.of(2027, 1))
        assertEquals(des.second, jan.first) // akhir Desember = awal Januari
        assertTrue(des.first < des.second)
    }

    @Test
    fun tanggalTerakhirBulan_masukRentangBulanItu() {
        val range = DateUtils.monthRange(YearMonth.of(2026, 2))
        val last = DateUtils.toMillis(LocalDate.of(2026, 2, 28))
        val next = DateUtils.toMillis(LocalDate.of(2026, 3, 1))
        assertTrue(last >= range.first && last < range.second)
        assertTrue(next >= range.second)
    }

    @Test
    fun labelBulan_bahasaIndonesia() {
        assertEquals("Desember 2026", DateUtils.formatMonth(YearMonth.of(2026, 12)))
    }
}
