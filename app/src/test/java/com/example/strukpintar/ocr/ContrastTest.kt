package com.example.strukpintar.ocr

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ContrastTest {

    @Test fun luminance_hitamPutihDanAbu() {
        assertEquals(0, Contrast.luminance(0, 0, 0))
        assertEquals(255, Contrast.luminance(255, 255, 255))
        assertEquals(128, Contrast.luminance(128, 128, 128))
    }

    @Test fun levels_mengabaikanTitikEkstrem() {
        val h = IntArray(256)
        h[10] = 1            // satu piksel debu sangat gelap
        for (v in 100..180) h[v] = 100
        h[255] = 1           // satu pantulan sangat terang
        val (low, high) = Contrast.levels(h)
        assertTrue("low=$low", low in 99..101)
        assertTrue("high=$high", high in 179..181)
    }

    @Test fun table_meregangkanFotoPucat() {
        // Foto pucat: huruf 140, kertas 200. Setelah diregangkan huruf mendekati hitam dan kertas putih.
        val t = Contrast.table(140, 200)
        assertEquals(0, t[140])
        assertEquals(255, t[200])
        assertTrue(t[170] in 120..135)
        assertEquals(0, t[50])   // lebih gelap dari batas: terpotong ke 0
        assertEquals(255, t[250]) // lebih terang dari batas: terpotong ke 255
    }

    @Test fun table_rentangSempitTidakDiubah() {
        val t = Contrast.table(100, 110)
        assertArrayEquals(IntArray(256) { it }, t)
    }

    @Test fun levels_histogramKosongDianggapPenuh() {
        assertEquals(0 to 255, Contrast.levels(IntArray(256)))
    }
}
