package com.example.strukpintar.parser

import org.junit.Assert.assertEquals
import org.junit.Test

class DigitRepairTest {

    @Test fun huruf_O_pada_nominal_menjadi_nol() = assertEquals("TOTAL 75.400", DigitRepair.fix("TOTAL 75.4OO"))

    @Test fun huruf_l_dan_I_di_awal_nominal_menjadi_satu() {
        assertEquals("Harga 12.500", DigitRepair.fix("Harga l2.500"))
        assertEquals("Harga 12.500", DigitRepair.fix("Harga I2.500"))
    }

    @Test fun S_B_Z_menjadi_5_8_2() {
        assertEquals("Total 58.200", DigitRepair.fix("Total S8.2OO"))
        assertEquals("Total 82.000", DigitRepair.fix("Total B2.OOO"))
        assertEquals("Total 22.000", DigitRepair.fix("Total Z2.OOO"))
    }

    @Test fun nominal_menempel_pada_Rp_tetap_diperbaiki() {
        assertEquals("Rp50.000", DigitRepair.fix("Rp5O.OOO"))
        assertEquals("Rp. 20.000", DigitRepair.fix("Rp. 2O.OOO"))
    }

    @Test fun beberapa_kelompok_ribuan() = assertEquals("1.250.000", DigitRepair.fix("l.25O.OOO"))

    @Test fun kata_dan_ukuran_biasa_tidak_berubah() {
        listOf("SOS", "POP MIE 75G", "Aqua 1.5l", "Bloo.Zoo", "BOSS 2 pcs", "Le Minerale 600ML", "Nutrijel Pwd.Strw.15").forEach {
            assertEquals(it, DigitRepair.fix(it))
        }
    }

    @Test fun nominal_yang_sudah_benar_tidak_berubah() = assertEquals("TOTAL 75.400 Tunai 100.000", DigitRepair.fix("TOTAL 75.400 Tunai 100.000"))

    @Test fun tanggal_dengan_huruf_O_diperbaiki() {
        assertEquals("05/12/2026 14:32", DigitRepair.fix("O5/12/2O26 14:32"))
        assertEquals("1O:30", DigitRepair.fix("1O:30")) // jam tidak disentuh
    }

    @Test fun nomor_telepon_dan_kode_tidak_terpengaruh() = assertEquals("Telp 08113336422 Kode ABO-123", DigitRepair.fix("Telp 08113336422 Kode ABO-123"))
}
