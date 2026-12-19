package com.example.strukpintar.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CsvExporterTest {
    private val date = LocalDate.of(2026, 12, 17)

    private fun lines(csv: String) = csv.trimEnd().split("\r\n")

    @Test
    fun kosong_hanyaHeader() {
        assertEquals("Tanggal,Toko,Kategori,Item,Jumlah,Harga Item,Total Transaksi", lines(CsvExporter.build(emptyList())).single())
    }

    @Test
    fun transaksiTanpaItem_satuBaris() {
        val csv = CsvExporter.build(listOf(CsvExpense(date, "Warung Bu Tini", "Makanan & Minuman", 25_000, emptyList())))
        assertEquals("2026-12-17,Warung Bu Tini,Makanan & Minuman,,,,25000", lines(csv)[1])
    }

    @Test
    fun totalHanyaDiBarisPertama_supayaSumTidakDobel() {
        val csv = CsvExporter.build(
            listOf(
                CsvExpense(
                    date, "Tlogomas 44 Malang", "Belanja", 75_400,
                    listOf(CsvItem("Pop Mie Ayam 75G", 1.0, 4_900), CsvItem("Nestle Pure Life 600", 2.0, 7_200), CsvItem("Potongan Voucher", 1.0, -2_000))
                )
            )
        )
        val l = lines(csv)
        assertEquals(4, l.size)
        assertEquals("2026-12-17,Tlogomas 44 Malang,Belanja,Pop Mie Ayam 75G,1,4900,75400", l[1])
        assertEquals("2026-12-17,Tlogomas 44 Malang,Belanja,Nestle Pure Life 600,2,7200,", l[2])
        assertEquals("2026-12-17,Tlogomas 44 Malang,Belanja,Potongan Voucher,1,-2000,", l[3]) // potongan tetap angka, bukan teks
    }

    @Test
    fun koma_kutip_dan_barisBaru_diberiKutip() {
        val csv = CsvExporter.build(listOf(CsvExpense(date, "Toko \"Maju\", Jaya", "Belanja", 1_000, listOf(CsvItem("Kopi\nSusu", 1.5, 1_000)))))
        val body = csv.substringAfter("\r\n")
        assertEquals("2026-12-17,\"Toko \"\"Maju\"\", Jaya\",Belanja,\"Kopi\nSusu\",1.5,1000,1000\r\n", body)
    }

    @Test
    fun awalanRumus_dinetralkan() {
        assertEquals("'=HYPERLINK(\"x\")", CsvExporter.text("=HYPERLINK(\"x\")"))
        assertEquals("'+62 811", CsvExporter.text("+62 811"))
        assertEquals("'@sum", CsvExporter.text("@sum"))
        assertEquals("'-Diskon", CsvExporter.text("-Diskon"))
        assertEquals("Indomaret", CsvExporter.text("  Indomaret "))
        val csv = CsvExporter.build(listOf(CsvExpense(date, "=1+1", "Lainnya", 5_000, emptyList())))
        assertTrue(lines(csv)[1].startsWith("2026-12-17,'=1+1,"))
    }

    @Test
    fun formatJumlah() {
        assertEquals("2", CsvExporter.number(2.0))
        assertEquals("1.5", CsvExporter.number(1.5))
        assertEquals("0.25", CsvExporter.number(0.25))
    }

    @Test
    fun barisDiakhiriCrLf() {
        val csv = CsvExporter.build(listOf(CsvExpense(date, "A", "Lainnya", 1_000, emptyList())))
        assertTrue(csv.endsWith("\r\n"))
        assertEquals(2, csv.split("\r\n").filter { it.isNotEmpty() }.size)
    }
}
