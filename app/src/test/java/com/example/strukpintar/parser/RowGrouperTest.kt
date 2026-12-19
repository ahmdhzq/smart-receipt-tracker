package com.example.strukpintar.parser

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class RowGrouperTest {

    private fun line(text: String, x: Float, y: Float, w: Float = 120f, slope: Float = 0f) =
        OcrLine(text, centerX = x + w / 2, centerY = y, left = x, height = 30f, slope = slope)

    @Test
    fun labelDanAngkaSejajar_digabungSatuBaris() {
        val text = RowGrouper.toText(
            listOf(
                line("TOTAL :Rp", 20f, 500f),
                line("37.000", 400f, 503f),
                line("TUNAI :Rp", 20f, 540f),
                line("50.000", 400f, 541f)
            )
        )
        assertEquals("TOTAL :Rp 37.000\nTUNAI :Rp 50.000", text)
    }

    @Test
    fun barisBerbedaTidakDigabung() {
        val text = RowGrouper.toText(listOf(line("A", 20f, 100f), line("B", 20f, 140f)))
        assertEquals("A\nB", text)
    }

    @Test
    fun fotoMiring_tetapDisejajarkan() {
        // Kemiringan 0,05: angka di kanan (x=400) tampak 20 px lebih rendah dari label di kiri (x=0).
        val text = RowGrouper.toText(
            listOf(
                line("TOTAL :Rp", 0f, 500f, slope = 0.05f),
                line("37.000", 400f, 520f, slope = 0.05f),
                line("TUNAI :Rp", 0f, 545f, slope = 0.05f),
                line("50.000", 400f, 565f, slope = 0.05f)
            )
        )
        assertEquals("TOTAL :Rp 37.000\nTUNAI :Rp 50.000", text)
    }

    @Test
    fun strukBerkolom_urutanBlokAcak_totalBenar() {
        // Meniru log nyata: ML Kit memberi label dan angka di blok terpisah dengan urutan acak.
        val lines = listOf(
            line("UNGGUL MART ANTASARI", 100f, 50f),
            line("KASSA : 002-IRGI", 20f, 200f),
            line("31.10.24 [19:47]", 400f, 201f),
            line("1,00 X @14.500", 20f, 260f),
            line("14.500", 400f, 262f),
            line("Item : 4", 20f, 500f),
            line("TOTAL :Rp", 200f, 501f),
            line("37.000", 400f, 502f),
            line("TUNAI :Rp", 200f, 540f),
            line("50.000", 400f, 541f),
            line("KEMBALI :Rp", 200f, 580f),
            line("13.000", 400f, 581f)
        ).shuffled(java.util.Random(7))
        val r = ReceiptParser.parse(RowGrouper.toText(lines))
        assertEquals(37_000L, r.total)
        assertEquals(LocalDate.of(2024, 10, 31), r.date)
        assertEquals("Unggul Mart Antasari", r.storeName)
    }

    @Test
    fun kosong() {
        assertEquals("", RowGrouper.toText(emptyList()))
    }
}
