package com.example.strukpintar.parser

import org.junit.Assert.assertEquals
import org.junit.Test

class ItemParserTest {

    private fun items(text: String) = ReceiptParser.parse(text.trimIndent()).items

    @Test
    fun duaBaris_formatUnggulMart_sumCocokDenganTotal() {
        val text = """
            UNGGUL MART ANTASARI
            JL. P. ANTASARI- TANJUNG REDEB
            Hp 0853 4830 2778
            TRANS : 002-194709001
            KASSA : 002-IRGI 31.10.24 [19:47]
            FINNA ULEG SAMBAL UDANG 10 SX15G/10
            1,00 X @14.500 : 14.500
            FINNA ULEG SAMBAL BAWANG 10 SX20G/10
            1,00 X @14.500 : 14.500
            WALL'S PADLE POP 55ML LEMON TEA/36
            1,00 X @3.000 : 3.000
            WALLS 57ML COOKIES & CREAM/42
            1,00 X @5.000 : 5.000
            Iten : 4 TOTAL :Rp 37.000
            Oty :4 TUNAI :Rp 50.000
            KEMBALI :Rp 13.000
            TERIMA KASIH ATAS KUNJUNGAN ANDA
        """
        val r = ReceiptParser.parse(text.trimIndent())
        assertEquals(37_000L, r.total)
        assertEquals(4, r.items.size)
        assertEquals("Finna Uleg Sambal Udang 10 Sx15g/10", r.items[0].name)
        assertEquals(1.0, r.items[0].quantity, 0.0)
        assertEquals(14_500L, r.items[0].amount)
        assertEquals(3_000L, r.items[2].amount)
        assertEquals(37_000L, r.items.sumOf { it.amount })
    }

    @Test
    fun satuBaris_namaQtyHarga() {
        val list = items(
            """
            INDOMARET
            JL. TEBET RAYA NO 12
            AQUA 600ML 2 7.000
            ROTI TAWAR 1 16.500
            Total Belanja 23.500
            Tunai 50.000
            """
        )
        assertEquals(2, list.size)
        assertEquals("Aqua 600ml", list[0].name)
        assertEquals(2.0, list[0].quantity, 0.0)
        assertEquals(7_000L, list[0].amount)
        assertEquals("Roti Tawar", list[1].name)
        assertEquals(16_500L, list[1].amount)
    }

    @Test
    fun qtyXHargaSatuanSubtotal_dalamSatuBaris() {
        val list = items(
            """
            Warung Makan Bu Sari
            Nasi Ayam Geprek 2 x 18.000 36.000
            Es Teh 2 x 4.500 9.000
            TOTAL : 45.000
            """
        )
        assertEquals(2, list.size)
        assertEquals("Nasi Ayam Geprek", list[0].name)
        assertEquals(2.0, list[0].quantity, 0.0)
        assertEquals(36_000L, list[0].amount)
        assertEquals(9_000L, list[1].amount)
    }

    @Test
    fun qtyXHarga_tanpaSubtotal_dihitungSendiri() {
        val list = items(
            """
            Toko Maju
            Aqua 3 x 3.500
            Total 10.500
            """
        )
        assertEquals(1, list.size)
        assertEquals(3.0, list[0].quantity, 0.0)
        assertEquals(10_500L, list[0].amount)
    }

    @Test
    fun hanyaNamaDanHarga_qtyDianggapSatu() {
        val list = items(
            """
            Kedai Kopi
            Kopi Susu 24.000
            Roti Bakar 18.000
            Subtotal 42.000
            Total 42.000
            """
        )
        assertEquals(2, list.size)
        assertEquals(1.0, list[0].quantity, 0.0)
        assertEquals(24_000L, list[0].amount)
    }

    @Test
    fun headerDanFooterBukanItem() {
        val list = items(
            """
            ALFAMART
            Jl. Kemang Raya 5
            Telp 021 5551234
            Tgl: 2026-11-28 09:10
            TOTAL 31.700
            NPWP 01.234.567.8-901.000
            """
        )
        assertEquals(0, list.size)
    }

    @Test
    fun tanggalDanJamBukanItem() {
        val list = items(
            """
            Toko Berkah
            5 Des 2026 10:15
            Beras 5kg 65.000
            TOTAL 65.000
            """
        )
        assertEquals(1, list.size)
        assertEquals("Beras 5kg", list[0].name)
    }

    @Test
    fun tanpaItem_listKosong() {
        assertEquals(0, items("").size)
    }

    @Test
    fun alamatDenganNomorTeleponDanFooterHargaJual_bukanItem() {
        val r = ReceiptParser.parse(
            """
            INDOMARET
            TLOGOMAS 44 MALANG 8.113.336.422
            POP MIE AYAM 75G 4.900
            POP MIE PD.DWR AYM75 5.400
            Harga Jual 10.300
            Disc 0
            Total 10.300
            """.trimIndent()
        )
        assertEquals(2, r.items.size)
        assertEquals(10_300L, r.items.sumOf { it.amount })
    }

    @Test
    fun itemLebihMahalDariTotal_dibuang() {
        val r = ReceiptParser.parse(
            """
            Toko Maju
            Beras 5kg 65.000
            Gula 14.000
            Sesuatu Aneh 900.000
            Total 79.000
            """.trimIndent()
        )
        assertEquals(listOf("Beras 5kg", "Gula"), r.items.map { it.name })
    }

    @Test
    fun namaFileBukanNamaToko() {
        val r = ReceiptParser.parse("foto struk 7.jpg\nTOKO SINAR\nTotal 10.000")
        assertEquals("Toko Sinar", r.storeName)
    }

    @Test
    fun namaFileDenganTitikSalahBacaBukanNamaToko() {
        // Foto uji nyata: OCR membaca "foto struk 7.jpg" sebagai "foto struk 7Jpg".
        val r = ReceiptParser.parse("foto struk 7Jpg\nTOKO SINAR\nTotal 10.000")
        assertEquals("Toko Sinar", r.storeName)
        assertEquals(null, ReceiptParser.parse("IMG_2041\nTotal 10.000").storeName)
    }

    @Test
    fun tokoFotocopyTetapDikenali() {
        assertEquals("Fotocopy Jaya", ReceiptParser.parse("FOTOCOPY JAYA\nTotal 10.000").storeName)
    }

    @Test
    fun strukNyata_nomorHpAlamatDanDiskon() {
        // Teks persis dari foto struk uji (urutan baris seperti hasil RowGrouper).
        val r = ReceiptParser.parse(
            """
            TLOGOMAS 44 MALANG 08113336422
            JLN RAYA TLOGOMAS NO. 44 RT. 001 RW. 004,
            65144
            21.01.22-18:27/2.2.1/F4UB 354501/SELVI/01
            POP MIE AYAM 75G 1 4900 4,900
            POP MIE PD.DWR AYM75 1 5400 5,400
            NESTLE PURE LIFE 600 2 3600 7,200
            LE MINERALE 600ML 2 3500 7,000
            ULTRA KCNG HIJAU 250 1 4900 4,900
            NUTRIJEL PWD.STRW.15 2 6600 13,200
            KNZLER SNGLES KJU 65 1 8700 8,700
            KNZLER SNGLES HOT 65 1 8700 8,700
            KANZLR BAKSO ORI 48G 2 8700 17,400
            HARGA JUAL : 77,400
            VC NUTRIJEL KONNYAKU/FORISA NU : (2,000)
            TOTAL : 75,400
            TUNAI : 100,500
            KEMBALI : 25,100
            ANDA HEMAT : 2,000
            PPN : DPP= 70,364 PPN= 7,036
            """.trimIndent()
        )
        assertEquals("Tlogomas 44 Malang", r.storeName)
        assertEquals(75_400L, r.total)
        assertEquals(java.time.LocalDate.of(2022, 1, 21), r.date)
        // 9 produk + 1 potongan; nomor HP, alamat, dan "Harga Jual" tidak ikut.
        assertEquals(10, r.items.size)
        assertEquals("POP MIE Ayam 75G", r.items[0].name)
        assertEquals(2.0, r.items[2].quantity, 0.0)
        assertEquals(7_200L, r.items[2].amount)
        assertEquals(-2_000L, r.items.last().amount)
        assertEquals(true, r.items.last().name.startsWith("Potongan"))
        // Jumlah item (77.400 - 2.000) cocok dengan total struk.
        assertEquals(75_400L, r.items.sumOf { it.amount })
    }

    @Test
    fun nomorHpDiBarisToko_dibuangDariNamaToko() {
        val r = ReceiptParser.parse("TLOGOMAS 44 MALANG 08113336422\nBeras 5kg 65.000\nTotal 65.000")
        assertEquals("Tlogomas 44 Malang", r.storeName)
        assertEquals(1, r.items.size)
    }
}
