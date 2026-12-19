package com.example.strukpintar.parser

import org.junit.Assert.assertEquals
import org.junit.Test

class CategoryGuesserTest {

    @Test
    fun minimarket_adalahBelanja() {
        assertEquals(Category.BELANJA, CategoryGuesser.guess("Indomaret"))
        assertEquals(Category.BELANJA, CategoryGuesser.guess("ALFAMART"))
        assertEquals(Category.BELANJA, CategoryGuesser.guess("Toko Berkah Jaya"))
        assertEquals(Category.BELANJA, CategoryGuesser.guess("Unggul Mart Antasari"))
        assertEquals(Category.MAKANAN, CategoryGuesser.guess("Martabak Bangka"))
    }

    @Test
    fun restoranDanKopi_adalahMakanan() {
        assertEquals(Category.MAKANAN, CategoryGuesser.guess("KFC Tebet"))
        assertEquals(Category.MAKANAN, CategoryGuesser.guess("Kopi Kenangan"))
        assertEquals(Category.MAKANAN, CategoryGuesser.guess("Warung Makan Bu Sari"))
        assertEquals(Category.MAKANAN, CategoryGuesser.guess("Restoran Padang"))
    }

    @Test
    fun spbu_adalahTransportasi() {
        assertEquals(Category.TRANSPORTASI, CategoryGuesser.guess("Pertamina SPBU 34.12345"))
    }

    @Test
    fun apotek_adalahKesehatan() {
        assertEquals(Category.KESEHATAN, CategoryGuesser.guess("Kimia Farma"))
        assertEquals(Category.KESEHATAN, CategoryGuesser.guess("Apotek Sehat"))
    }

    @Test
    fun listrikDanPulsa_adalahTagihan() {
        assertEquals(Category.TAGIHAN, CategoryGuesser.guess("PLN Prepaid"))
        assertEquals(Category.TAGIHAN, CategoryGuesser.guess("Telkomsel"))
    }

    @Test
    fun bioskop_adalahHiburan() {
        assertEquals(Category.HIBURAN, CategoryGuesser.guess("CGV Cinemas"))
    }

    @Test
    fun tidakDikenal_adalahLainnya() {
        assertEquals(Category.LAINNYA, CategoryGuesser.guess("Bengkel Maju"))
        assertEquals(Category.LAINNYA, CategoryGuesser.guess(null))
        assertEquals(Category.LAINNYA, CategoryGuesser.guess(""))
    }

    @Test
    fun kataKunciPendekHarusKataUtuh_marsBukanRs() {
        assertEquals(Category.LAINNYA, CategoryGuesser.guess("Mars Gallery"))
        assertEquals(Category.KESEHATAN, CategoryGuesser.guess("RS Siloam"))
    }

    @Test
    fun namaTokoKosong_memakaiTeksStruk() {
        assertEquals(Category.TRANSPORTASI, CategoryGuesser.guess(null, "PERTALITE 10 L"))
    }

    @Test
    fun fromName_nilaiTakDikenalJatuhKeLainnya() {
        assertEquals(Category.BELANJA, Category.fromName("BELANJA"))
        assertEquals(Category.LAINNYA, Category.fromName("XYZ"))
        assertEquals(Category.LAINNYA, Category.fromName(null))
    }
}
