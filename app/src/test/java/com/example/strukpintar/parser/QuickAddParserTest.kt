package com.example.strukpintar.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class QuickAddParserTest {
    private val today = LocalDate.of(2026, 12, 18)
    private fun parse(s: String) = QuickAddParser.parse(s, today)

    @Test fun kopi_25rb_kemarin() {
        val r = parse("kopi 25rb kemarin")
        assertEquals("Kopi", r.title); assertEquals(25_000L, r.amount); assertEquals(today.minusDays(1), r.date)
    }

    @Test fun satuanNominal_variasi() {
        assertEquals(25_000L, parse("kopi 25 ribu").amount)
        assertEquals(25_000L, parse("kopi 25k").amount)
        assertEquals(25_000L, parse("kopi 25RB").amount)
        assertEquals(1_000_000L, parse("laptop servis 1 juta").amount)
        assertEquals(2_500_000L, parse("sewa 2,5jt").amount)
        assertEquals(2_500_000L, parse("sewa 2.5 juta").amount)
        assertEquals(1_500L, parse("parkir 1,5rb").amount)
    }

    @Test fun nominalPolos_dan_Rp() {
        assertEquals(25_000L, parse("kopi 25000").amount)
        assertEquals(25_000L, parse("kopi 25.000").amount)
        assertEquals(150_000L, parse("bayar listrik Rp 150.000").amount)
        assertEquals(150_000L, parse("bayar listrik Rp150.000").amount)
    }

    @Test fun nominalDiutamakanYangBerawalanRp_bukanJumlahBarang() {
        val r = parse("beli 2 kopi Rp 50.000")
        assertEquals(50_000L, r.amount); assertEquals("2 kopi", r.title) // jumlah barang tetap berguna di judul
    }

    @Test fun angkaKecilBukanNominal() {
        val r = parse("kopi 2 gelas")
        assertNull(r.amount); assertEquals("Kopi 2 gelas", r.title)
    }

    @Test fun tanggal_relatif() {
        assertEquals(today, parse("kopi 25rb hari ini").date)
        assertEquals(today, parse("kopi 25rb tadi pagi").date)
        assertEquals(today.minusDays(1), parse("kopi 25rb kemarin").date)
        assertEquals(today.minusDays(2), parse("kopi 25rb kemarin lusa").date)
        assertEquals(today.minusDays(3), parse("kopi 25rb 3 hari lalu").date)
        assertEquals(today.minusDays(7), parse("kopi 25rb minggu lalu").date)
        assertEquals(today, parse("kopi 25rb").date) // tidak disebut = hari ini
    }

    @Test fun tanggal_teks_dan_angka() {
        assertEquals(LocalDate.of(2026, 12, 5), parse("makan siang 45rb 5 des").date)
        assertEquals(LocalDate.of(2026, 11, 20), parse("makan 45rb 20 november 2026").date)
        assertEquals(LocalDate.of(2026, 12, 5), parse("makan 45rb 5/12").date)
        assertEquals(LocalDate.of(2026, 12, 5), parse("makan 45rb 05-12-2026").date)
    }

    @Test fun tanggalTanpaTahunDiMasaDepan_jatuhKeTahunLalu() {
        assertEquals(LocalDate.of(2025, 12, 25), parse("hadiah 100rb 25 des").date)
    }

    @Test fun tanggalTidakValidDiabaikan() {
        assertEquals(today, parse("kopi 25rb 31 feb").date)
    }

    @Test fun tanggalTidakMenjadiNominal() {
        val r = parse("5 des kopi 25rb")
        assertEquals(25_000L, r.amount); assertEquals(LocalDate.of(2026, 12, 5), r.date); assertEquals("Kopi", r.title)
    }

    @Test fun judul_kataPengisiDibuang() {
        assertEquals("Indomaret", parse("belanja di indomaret 80rb").title)
        assertEquals("Listrik", parse("bayar listrik 150rb").title)
        assertEquals("Bensin", parse("beli bensin 50rb").title)
        assertEquals("Kopi di warung", parse("kopi di warung 20rb kemarin").title)
    }

    @Test fun judulHanyaKataPengisiTetapDipakai() {
        assertEquals("Jajan", parse("jajan 20rb").title)
        assertEquals("Belanja", parse("belanja 20rb").title)
        assertEquals("Beli", parse("beli 20rb").title)
    }

    @Test fun hanyaNominal_judulNull() {
        val r = parse("25000")
        assertNull(r.title); assertEquals(25_000L, r.amount)
    }

    @Test fun kosongAtauAneh_tidakCrash() {
        assertNull(parse("").amount); assertNull(parse("").title)
        assertNull(parse("   ").amount)
        assertNull(parse("halo apa kabar").amount)
        assertNull(parse("12345678901234567890").amount) // melebihi batas wajar
    }

    @Test fun kataBerawalanK_bukanSatuanRibu() {
        // "25 kopi" bukan "25k".
        val r = parse("25 kopi")
        assertNull(r.amount)
    }

    @Test fun kategoriDapatDitebakDariJudul() {
        assertEquals(Category.MAKANAN, CategoryGuesser.guess(parse("kopi 25rb").title))
        assertEquals(Category.TAGIHAN, CategoryGuesser.guess(parse("bayar listrik 150rb").title))
        assertEquals(Category.TRANSPORTASI, CategoryGuesser.guess(parse("gojek 24rb").title))
    }
}
