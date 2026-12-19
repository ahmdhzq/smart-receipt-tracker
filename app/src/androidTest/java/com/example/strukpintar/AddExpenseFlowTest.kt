package com.example.strukpintar

import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.clearText
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.closeSoftKeyboard
import androidx.test.espresso.action.ViewActions.scrollTo
import androidx.test.espresso.action.ViewActions.swipeLeft
import androidx.test.espresso.action.ViewActions.typeText
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.isEnabled
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.strukpintar.data.AppDatabase
import com.example.strukpintar.data.Expense
import com.example.strukpintar.data.ExpenseItem
import com.example.strukpintar.util.DateUtils
import java.io.File
import java.time.LocalDate
import com.example.strukpintar.parser.Category
import com.example.strukpintar.ui.MainActivity
import org.hamcrest.Matchers.allOf
import org.hamcrest.Matchers.containsString
import org.hamcrest.Matchers.not
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * UI test Espresso: tambah transaksi manual -> simpan -> muncul di daftar.
 * Database dikosongkan dulu supaya hasil test tidak bergantung pada data lama.
 */
@RunWith(AndroidJUnit4::class)
class AddExpenseFlowTest {

    private var scenario: ActivityScenario<MainActivity>? = null

    @Before
    fun clearDatabase() {
        val db = AppDatabase.get(ApplicationProvider.getApplicationContext())
        val t = Thread { db.clearAllTables() } // clearAllTables tidak boleh di main thread
        t.start()
        t.join()
    }

    @After
    fun tearDown() {
        // Setelah simpan, Home dipakai ulang lewat CLEAR_TOP sehingga ActivityScenario kehilangan jejak
        // instance-nya; close() bisa melempar NPE. Instrumentation tetap membersihkan activity antar test.
        try {
            scenario?.close()
        } catch (_: NullPointerException) {
        }
    }

    @Test
    fun tambahManual_simpan_munculDiDaftar() {
        scenario = ActivityScenario.launch(MainActivity::class.java)

        onView(withId(R.id.btnManual)).perform(click())

        onView(withId(R.id.etStore)).perform(typeText("Toko Uji Espresso"), closeSoftKeyboard())
        onView(withId(R.id.etTotal)).perform(typeText("45000"), closeSoftKeyboard())
        onView(withId(R.id.etCategory)).perform(click())
        onView(withText(Category.BELANJA.label)).inRoot(androidx.test.espresso.matcher.RootMatchers.isPlatformPopup())
            .perform(click())
        onView(withId(R.id.btnSave)).perform(click())

        // Room + Flow bekerja asinkron, jadi tunggu sebentar sampai baris muncul.
        waitUntilDisplayed(withText("Toko Uji Espresso"))
        onView(allOf(withId(R.id.tvAmount), withText("Rp 45.000"))).check(matches(isDisplayed()))
        // Setelah simpan harus langsung kembali ke Home, dan kartu total ikut berubah.
        onView(withId(R.id.btnManual)).check(matches(isDisplayed()))
        onView(withText("Transaksi disimpan")).check(matches(isDisplayed())) // bukti: Home dipakai ulang (onNewIntent)
        onView(withId(R.id.tvMonthTotal)).check(matches(withText("Rp 45.000")))
        onView(withId(R.id.tvCount)).check(matches(withText("1 transaksi")))
    }

    @Test
    fun simpanTanpaIsiForm_munculPesanError() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
        onView(withId(R.id.btnManual)).perform(click())

        // Kategori otomatis terisi "Lainnya", jadi yang wajib diisi pengguna: nama toko & total.
        onView(withId(R.id.etTotal)).perform(clearText())
        onView(withId(R.id.btnSave)).perform(click())

        onView(withText("Nama toko wajib diisi")).check(matches(isDisplayed()))
        onView(withText("Total wajib diisi")).check(matches(isDisplayed()))
    }


    @Test
    fun tambahDenganItem_selisihDiperingatkan_lalu_detail_ubah_dan_undoHapus() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
        onView(withId(R.id.btnManual)).perform(click())

        onView(withId(R.id.etStore)).perform(typeText("Toko Item Uji"), closeSoftKeyboard())
        onView(withId(R.id.etTotal)).perform(typeText("30000"), closeSoftKeyboard())
        onView(withId(R.id.btnAddItem)).perform(scrollTo(), click())
        // Dialog tambah item: isi nama + jumlah harga, lalu Simpan (tombol positif dialog).
        onView(withId(R.id.etItemName)).perform(typeText("Teh Botol"), closeSoftKeyboard())
        onView(withId(R.id.etItemAmount)).perform(typeText("20000"), closeSoftKeyboard())
        onView(withId(android.R.id.button1)).perform(click())
        onView(withText("Teh Botol")).perform(scrollTo()).check(matches(isDisplayed()))

        // Jumlah item (20.000) != total (30.000) -> peringatan selisih, lalu perbaiki lewat tombol.
        onView(withId(R.id.tvItemsSummary)).perform(scrollTo()).check(matches(withText(containsString("tidak sama dengan"))))
        onView(withId(R.id.btnUseItemsTotal)).perform(scrollTo(), click())
        onView(withId(R.id.tvItemsSummary)).perform(scrollTo()).check(matches(withText(containsString("sesuai"))))
        onView(withId(R.id.btnSave)).perform(click())

        // Daftar Home menampilkan jumlah item; ketuk untuk membuka Detail.
        waitUntilDisplayed(withText(containsString("1 item")))
        onView(withText("Toko Item Uji")).perform(click())
        waitUntilDisplayed(withId(R.id.rvItems))
        onView(withText("Teh Botol")).check(matches(isDisplayed()))
        onView(withId(R.id.tvTotal)).check(matches(withText("Rp 20.000")))

        // Ubah: form terisi dari database, termasuk baris item.
        onView(withId(R.id.btnEdit)).perform(click())
        waitUntilDisplayed(withText("Teh Botol"))
        onView(withId(R.id.etStore)).perform(clearText(), typeText("Toko Item Diubah"), closeSoftKeyboard())
        onView(withId(R.id.btnSave)).perform(click())

        // Kembali ke Home dengan nama baru; hapus (geser) lalu Undo mengembalikan transaksi + item-nya.
        waitUntilDisplayed(withText("Toko Item Diubah"))
        onView(withText("Toko Item Diubah")).perform(swipeLeft())
        waitUntilDisplayed(withText(R.string.action_undo))
        onView(withText(R.string.action_undo)).perform(click())
        waitUntilDisplayed(withText(containsString("1 item")))
        onView(withText("Toko Item Diubah")).perform(click())
        waitUntilDisplayed(withText("Teh Botol"))
    }

    @Test
    fun navigasiBulan_bulanLaluKosong_dan_tombolBerikutnyaNonaktifDiBulanIni() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
        // Di bulan berjalan tidak ada "bulan berikutnya".
        onView(withId(R.id.btnNextMonth)).check(matches(not(isEnabled())))

        onView(withId(R.id.btnPrevMonth)).perform(click())
        onView(withId(R.id.tvMonthTotal)).check(matches(withText("Rp 0")))
        onView(withText("Belum ada transaksi bulan ini")).check(matches(isDisplayed()))
        onView(withId(R.id.tvCount)).check(matches(withText("0 transaksi")))
        onView(withId(R.id.btnNextMonth)).check(matches(isEnabled()))

        onView(withId(R.id.btnNextMonth)).perform(click())
        onView(withId(R.id.btnNextMonth)).check(matches(not(isEnabled())))
    }

    @Test
    fun eksporCsv_dialogMenawarkanRentang_dan_kosongDiberiTahu() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
        onView(withId(R.id.action_export)).perform(click())

        onView(withText("Ekspor ke CSV")).check(matches(isDisplayed()))
        onView(withText(containsString("Bulan "))).check(matches(isDisplayed()))
        onView(withText("Semua transaksi")).check(matches(isDisplayed()))

        // Database kosong: tidak ada file yang dibuat, pengguna diberi tahu (chooser tidak dibuka).
        onView(withText("Semua transaksi")).perform(click())
        waitUntilDisplayed(withText("Tidak ada transaksi untuk diekspor."))
    }

    @Test
    fun eksporCsv_membuatFileBerisiDataLengkap_dan_membukaChooser() {
        // Siapkan 1 transaksi (2 item) langsung lewat DAO.
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val t = Thread {
            kotlinx.coroutines.runBlocking {
                AppDatabase.get(ctx).expenseDao().save(
                    Expense(
                        storeName = "Toko \"CSV\", Uji", amount = 75_400,
                        dateMillis = DateUtils.toMillis(LocalDate.of(2022, 1, 21)),
                        category = Category.BELANJA.name, createdAt = 1L
                    ),
                    listOf(
                        ExpenseItem(expenseId = 0, name = "Pop Mie", quantity = 2.0, amount = 9_800),
                        ExpenseItem(expenseId = 0, name = "Potongan Voucher", quantity = 1.0, amount = -2_000)
                    )
                )
            }
        }
        t.start(); t.join()

        scenario = ActivityScenario.launch(MainActivity::class.java)
        // Transaksi bertanggal 2022 ada di bulan lain; ekspor "Semua transaksi" tetap harus memuatnya.
        onView(withId(R.id.action_export)).perform(click())
        onView(withText("Semua transaksi")).perform(click())

        val file = File(ctx.cacheDir, "exports/StrukPintar_semua.csv")
        val end = System.currentTimeMillis() + 5_000
        while (!file.exists() && System.currentTimeMillis() < end) Thread.sleep(100)
        assertTrue("File CSV tidak dibuat", file.exists())

        val text = file.readText(Charsets.UTF_8)
        assertTrue("BOM UTF-8 hilang", text.startsWith("\uFEFF"))
        val lines = text.removePrefix("\uFEFF").trimEnd().split("\r\n")
        assertEquals("Tanggal,Toko,Kategori,Item,Jumlah,Harga Item,Total Transaksi", lines[0])
        assertEquals("2022-01-21,\"Toko \"\"CSV\"\", Uji\",Belanja,Pop Mie,2,9800,75400", lines[1])
        assertEquals("2022-01-21,\"Toko \"\"CSV\"\", Uji\",Belanja,Potongan Voucher,1,-2000,", lines[2])

        // Chooser (ACTION_SEND) terbuka di atas aplikasi; tutup, lalu pastikan tidak ada pesan gagal.
        // Chooser milik proses sistem: Espresso tidak melihatnya, jadi ditutup lewat aksi BACK tingkat sistem.
        Thread.sleep(1_500)
        androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().uiAutomation
            .performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK)
        waitUntilDisplayed(withId(R.id.btnScan))
        onView(withText("Gagal membuat file CSV.")).check(androidx.test.espresso.assertion.ViewAssertions.doesNotExist())
    }

    // ------------------------------------------------------------ catat cepat

    private fun submitQuick(text: String) {
        onView(withId(R.id.etQuick)).perform(typeText(text), closeSoftKeyboard())
        onView(allOf(withId(com.google.android.material.R.id.text_input_end_icon), isDescendantOfA(withId(R.id.tilQuick))))
            .perform(click())
    }

    @Test
    fun catatCepat_kalimatMembukaFormTerisi_lalu_disimpan() {
        scenario = ActivityScenario.launch(MainActivity::class.java)

        submitQuick("kopi 25rb kemarin")

        // Form Review terbuka dengan hasil bacaan kalimat; kategori ditebak dari kata "kopi".
        waitUntilDisplayed(withId(R.id.etStore))
        onView(withId(R.id.etStore)).check(matches(withText("Kopi")))
        onView(withId(R.id.etTotal)).check(matches(withText("25000")))
        onView(withId(R.id.etCategory)).check(matches(withText(Category.MAKANAN.label)))
        val yesterday = LocalDate.now().minusDays(1)
        onView(withId(R.id.etDate)).check(matches(withText(DateUtils.formatDay(yesterday))))
        onView(withText(containsString("catatan cepat"))).check(matches(isDisplayed()))

        onView(withId(R.id.btnSave)).perform(click())
        waitUntilDisplayed(withText("Kopi"))
        onView(allOf(withId(R.id.tvAmount), withText("Rp 25.000"))).check(matches(isDisplayed()))
        onView(withId(R.id.tvMonthTotal)).check(matches(withText("Rp 25.000")))
    }

    @Test
    fun catatCepat_tanpaNominal_munculPesan_dan_tidakPindahLayar() {
        scenario = ActivityScenario.launch(MainActivity::class.java)

        submitQuick("kopi")

        onView(withText(containsString("Nominal tidak ditemukan"))).check(matches(isDisplayed()))
        onView(withId(R.id.btnScan)).check(matches(isDisplayed())) // masih di Home
    }

    // ---------------------------------------------------------------- insight

    @Test
    fun insight_bulanKosong_disembunyikan() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
        onView(withId(R.id.insightBox)).check(matches(not(isDisplayed())))
    }

    @Test
    fun insight_bulanIniDibandingkanDenganBulanLalu_dan_kategoriTerbesar() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val thisMonth = java.time.YearMonth.now()
        val t = Thread {
            kotlinx.coroutines.runBlocking {
                val dao = AppDatabase.get(ctx).expenseDao()
                // Tanggal 1 selalu <= hari ini, jadi ikut dibandingkan "sampai tanggal yang sama" kapan pun test dijalankan.
                dao.save(Expense(storeName = "Bulan Lalu", amount = 100_000,
                    dateMillis = DateUtils.toMillis(thisMonth.minusMonths(1).atDay(1)), category = Category.BELANJA.name), emptyList())
                dao.save(Expense(storeName = "Bulan Ini", amount = 150_000,
                    dateMillis = DateUtils.toMillis(thisMonth.atDay(1)), category = Category.BELANJA.name), emptyList())
            }
        }
        t.start(); t.join()

        scenario = ActivityScenario.launch(MainActivity::class.java)

        waitUntilDisplayed(withId(R.id.insightBox))
        onView(withId(R.id.tvInsight1))
            .check(matches(withText("Naik 50% dari periode yang sama bulan lalu (Rp 100.000).")))
        onView(withId(R.id.tvInsight2)).check(matches(withText("Terbesar: Belanja, 100% dari total.")))
    }

    private fun waitUntilDisplayed(matcher: org.hamcrest.Matcher<android.view.View>, timeoutMs: Long = 5_000) {
        val end = System.currentTimeMillis() + timeoutMs
        var last: Throwable? = null
        while (System.currentTimeMillis() < end) {
            try {
                onView(matcher).check(matches(isDisplayed()))
                return
            } catch (e: Throwable) {
                last = e
                Thread.sleep(100)
            }
        }
        throw last ?: AssertionError("View tidak muncul dalam $timeoutMs ms")
    }
}
