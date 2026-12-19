package com.example.strukpintar.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Contoh struk meniru keluaran ML Kit: satu baris teks per baris struk. */
class ReceiptParserTest {

    @Test
    fun struk1_indomaret_totalBelanja_bukanTunaiAtauKembali() {
        val text = """
            INDOMARET
            JL. TEBET RAYA NO 12
            JAKARTA SELATAN
            05/12/2026 14:32 KASIR 02
            AQUA 600ML 2 7.000
            ROTI TAWAR 1 16.500
            Total Item 3
            Total Belanja 23.500
            Tunai 50.000
            Kembali 26.500
        """.trimIndent()
        val r = ReceiptParser.parse(text)
        assertEquals("Indomaret", r.storeName)
        assertEquals(23_500L, r.total)
        assertEquals(LocalDate.of(2026, 12, 5), r.date)
    }

    @Test
    fun struk2_alfamart_subtotalDiabaikan_tanggalISO() {
        val text = """
            ALFAMART
            PT SUMBER ALFARIA TRIJAYA
            Jl. Kemang Raya 5
            Tgl: 2026-11-28 09:10
            TELUR 1KG 28.500
            MIE INSTAN 3.200
            SUBTOTAL 31.700
            TOTAL 31.700
            BAYAR TUNAI 100.000
            KEMBALI 68.300
        """.trimIndent()
        val r = ReceiptParser.parse(text)
        assertEquals("Alfamart", r.storeName)
        assertEquals(31_700L, r.total)
        assertEquals(LocalDate.of(2026, 11, 28), r.date)
    }

    @Test
    fun struk3_warung_formatTitikDua() {
        val text = """
            Warung Makan Bu Sari
            Jl. Melati No. 7
            12-11-2026
            Nasi Ayam Geprek 2 x 18.000 36.000
            Es Teh 2 x 4.500 9.000
            TOTAL : 45.000
        """.trimIndent()
        val r = ReceiptParser.parse(text)
        assertEquals("Warung Makan Bu Sari", r.storeName)
        assertEquals(45_000L, r.total)
        assertEquals(LocalDate.of(2026, 11, 12), r.date)
    }

    @Test
    fun struk4_restoran_grandTotal_denganPajakDanService() {
        val text = """
            STARBUCKS COFFEE
            Plaza Indonesia
            2026/12/01 19:45
            Caffe Latte Rp 55.000
            Sub Total Rp 55.000
            Service 5% Rp 2.750
            PPN 10% Rp 5.775
            Grand Total Rp 63.525
            Debit BCA Rp 63.525
        """.trimIndent()
        val r = ReceiptParser.parse(text)
        assertEquals("Starbucks Coffee", r.storeName)
        assertEquals(63_525L, r.total)
        assertEquals(LocalDate.of(2026, 12, 1), r.date)
    }

    @Test
    fun struk5_formatKomaRibuanDanDesimal_bulanTeks() {
        val text = """
            KOPI KENANGAN
            5 Des 2026 10:15
            Kopi Susu Aren 1 24,500.00
            Total 24,500.00
            Cash 50,000.00
            Change 25,500.00
        """.trimIndent()
        val r = ReceiptParser.parse(text)
        assertEquals("Kopi Kenangan", r.storeName)
        assertEquals(24_500L, r.total)
        assertEquals(LocalDate.of(2026, 12, 5), r.date)
    }

    @Test
    fun struk6_labelTotalDanAngkaDiBarisBerbeda() {
        val text = """
            Toko Berkah Jaya
            Jl. Pasar Baru 21
            22.11.2026
            Beras 5kg 65.000
            Minyak 2L 38.000
            TOTAL
            103.000
            TUNAI
            110.000
            KEMBALI
            7.000
        """.trimIndent()
        val r = ReceiptParser.parse(text)
        assertEquals("Toko Berkah Jaya", r.storeName)
        assertEquals(103_000L, r.total)
        assertEquals(LocalDate.of(2026, 11, 22), r.date)
    }

    @Test
    fun struk7_totalTidakTerbaca_hasilNull() {
        val text = """
            INDOMARET
            Struk tidak jelas
            05/12/2026
            BARANG A 12.000
        """.trimIndent()
        val r = ReceiptParser.parse(text)
        assertEquals("Indomaret", r.storeName)
        assertNull(r.total)
        assertEquals(LocalDate.of(2026, 12, 5), r.date)
    }

    @Test
    fun struk8_totalItemDiabaikan_rpTanpaSpasi() {
        val text = """
            ALFAMIDI
            TOTAL ITEM 2
            Total Belanja Rp12.500
            Tunai Rp 20.000
            Kembali Rp 7.500
        """.trimIndent()
        val r = ReceiptParser.parse(text)
        assertEquals(12_500L, r.total)
    }

    @Test
    fun struk9_spbu_tanpaTanggal() {
        val text = """
            PERTAMINA SPBU 34.12345
            Jl. Raya Bogor Km 12
            PERTALITE
            Volume 10,50 L
            Harga/L Rp 10.000
            TOTAL Rp 105.000
            TUNAI 110.000
        """.trimIndent()
        val r = ReceiptParser.parse(text)
        assertNotNull(r.storeName)
        assertTrue(r.storeName!!.startsWith("Pertamina"))
        assertEquals(105_000L, r.total)
        assertNull(r.date)
    }

    @Test
    fun struk10_tahunDuaDigit_totalTagihan() {
        val text = """
            PLN PREPAID TOKEN LISTRIK
            17/08/26
            Total Tagihan : Rp 100.000
        """.trimIndent()
        val r = ReceiptParser.parse(text)
        assertEquals("PLN Prepaid Token Listrik", r.storeName)
        assertEquals(100_000L, r.total)
        assertEquals(LocalDate.of(2026, 8, 17), r.date)
    }

    @Test
    fun struk11_jumlahBarisItemTidakDisangkaTotal() {
        val text = """
            Apotek Sehat Sentosa
            03 Jan 2026
            Paracetamol 2 x 5.000 10.000
            Vitamin C 1 25.000
            TOTAL 3 ITEM 35.000
            DISKON 0
            TUNAI 50.000
        """.trimIndent()
        val r = ReceiptParser.parse(text)
        assertEquals("Apotek Sehat Sentosa", r.storeName)
        assertEquals(35_000L, r.total)
        assertEquals(LocalDate.of(2026, 1, 3), r.date)
    }

    @Test
    fun teksKosong_semuaNull() {
        val r = ReceiptParser.parse("")
        assertNull(r.storeName)
        assertNull(r.total)
        assertNull(r.date)
    }

    // ----- parseAmount: format angka Rupiah -----

    @Test
    fun parseAmount_berbagaiFormat() {
        assertEquals(12_500L, ReceiptParser.parseAmount("12.500"))
        assertEquals(12_500L, ReceiptParser.parseAmount("12,500"))
        assertEquals(45_000L, ReceiptParser.parseAmount("45000"))
        assertEquals(1_250_000L, ReceiptParser.parseAmount("1.250.000"))
        assertEquals(12_500L, ReceiptParser.parseAmount("12.500,00"))
        assertEquals(12_500L, ReceiptParser.parseAmount("12,500.00"))
    }

    @Test
    fun parseAmount_tanggalBukanNominal() {
        assertNull(ReceiptParser.parseAmount("12.05.2024"))
    }

    @Test
    fun amountsIn_kataRpDanAngkaKecilDiabaikan() {
        assertEquals(listOf(12_500L), ReceiptParser.amountsIn("Rp 12.500"))
        assertEquals(listOf(45_000L), ReceiptParser.amountsIn("TOTAL 3 ITEM 45.000"))
        assertEquals(emptyList<Long>(), ReceiptParser.amountsIn("Kasir 02"))
    }
}
