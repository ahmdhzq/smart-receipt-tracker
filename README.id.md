# StrukPintar (Bahasa Indonesia)

> English version: [README.md](README.md)

Aplikasi Android pencatat pengeluaran yang **membaca foto struk dengan AI (OCR) di perangkat**.
Dibuat untuk UTS Pemrograman Bergerak (IF703), Universitas Siber Asia.

> **Status (18 Des 2026):** `./gradlew assembleDebug` berhasil, `./gradlew testDebugUnitTest` lulus (96 test),
> `./gradlew lintDebug` 0 error (10 warning, sebagian besar saran naik versi), dan
> `./gradlew connectedDebugAndroidTest` lulus (10 test Espresso, emulator Pixel_8 / Android 17, animasi dimatikan).
> OCR sudah dicoba manual di Pixel 8 pada 2 struk (Unggul Mart, Tlogomas) dan parser diperbaiki dari temuan itu;
> **versi terbaru (catat cepat, insight, perbaikan OCR, ekspor CSV, navigasi bulan, foto struk di form) belum dipasang/dicoba di HP fisik**; lihat bagian paling bawah.

## Cara menjalankan

1. Buka folder project di **Android Studio** (project ini memakai AGP 9.4.1, Gradle 9.6.0, JDK 21 / JBR bawaan Android Studio).
2. Tunggu *Gradle Sync* selesai (butuh internet; library diunduh dari Google Maven dan Maven Central).
3. Jalankan `app` pada emulator atau HP (minSdk 26 / Android 8.0).
4. Lewat terminal:
   ```bash
   ./gradlew assembleDebug          # build APK debug
   ./gradlew testDebugUnitTest      # unit test (JUnit)
   ./gradlew connectedDebugAndroidTest   # UI test Espresso (perlu emulator/HP terhubung)
   ```
5. Untuk melihat log OCR: Logcat, filter tag `StrukPintar/OCR`.

**Mirror Maven Central:** `settings.gradle.kts` memuat mirror resmi Google
(`maven-central.storage-download.googleapis.com`) sebelum `mavenCentral()`, karena sebagian jaringan memblokir
Maven Central (HTTP 403). Jika jaringan Anda tidak bermasalah, baris `maven(...)` itu boleh dihapus.

## Fitur

- **Beranda:** kartu total dengan **navigasi bulan** (‹ ›; daftar, total, laporan, dan ekspor mengikuti bulan terpilih; setelah menyimpan, Home loncat ke bulan transaksi itu), daftar transaksi dengan titik warna kategori, tombol *Pindai Struk* dan *Tambah Manual*, geser untuk hapus dengan *Urungkan* (Undo).
- **Pindai struk:** foto dari kamera atau pilih dari galeri, pratinjau, OCR dengan indikator loading dan animasi garis pemindai.
- **Periksa hasil:** form nama toko, total, tanggal, kategori; bisa diedit, divalidasi, lalu disimpan. Foto struk tampil sebagai thumbnail (ketuk = buka penampil gambar untuk zoom dan membandingkan); field yang tidak terbaca diberi petunjuk langsung di bawah field-nya. Bila OCR tidak menemukan tulisan sama sekali, pengguna diminta memfoto ulang (form tidak dibuka kosong).
- **Item belanja:** setiap item di struk (nama, qty, harga) ikut dibaca. Di form, item tampil sebagai daftar ringkas; ketuk untuk mengubah (dialog), ikon sampah untuk menghapus; ada peringatan bila jumlah item tidak sama dengan total (tanda salah baca OCR) dan tombol untuk memakai jumlah item sebagai total.
- **Rincian transaksi:** ketuk transaksi di Home untuk melihat item-itemnya; tombol *Ubah* membuka form berisi data tersimpan.
- **Laporan:** total per kategori untuk bulan yang dipilih di Home (bar berwarna per kategori + persentase), tombol bagikan teks.
- **Ekspor CSV:** dari Home (ikon unduh) atau Laporan; pilih *bulan terpilih* atau *semua transaksi*, lalu kirim lewat chooser. Satu baris per item (`Tanggal,Toko,Kategori,Item,Jumlah,Harga Item,Total Transaksi`); *Total Transaksi* hanya diisi di baris pertama tiap transaksi agar `SUM` tidak dobel. Encoding UTF-8 + BOM, pemisah koma (RFC 4180); teks yang diawali `= + - @` dinetralkan agar tidak dijalankan sebagai rumus. Di Excel berlokal Indonesia, buka lewat *Data → From Text/CSV* (atau Google Sheets) bila kolom menyatu.
- **Catat cepat (Home):** ketik kalimat seperti `kopi 25rb kemarin`, `bayar listrik Rp 150.000 5 des`, atau `makan siang 45k 3 hari lalu`, lalu ketuk kirim: form Review terbuka sudah terisi (nama, total, tanggal, kategori tebakan) dan pengguna tetap memeriksa sebelum menyimpan. Nominal: `25rb`, `25 ribu`, `25k`, `2,5jt`, `Rp 150.000`; tanggal: `kemarin`, `kemarin lusa`, `N hari lalu`, `minggu lalu`, `5 des`, `12/05`. Jika tidak ada nominal, muncul pesan dan form tidak dibuka. **Ini parser aturan (regex), bukan model ML**: ML Kit Entity Extraction hanya mendukung 15 bahasa dan tidak termasuk bahasa Indonesia, jadi tidak dipakai.
- **Insight bulan ini (di kartu hijau Home):** perbandingan dengan bulan lalu (bulan berjalan dibandingkan *sampai tanggal yang sama* agar adil; selisih di bawah 5% = "hampir sama") dan kategori terbesar. Hitungan biasa (jumlah dan persentase), bukan machine learning; disembunyikan bila bulan kosong.
- Bahasa Indonesia, format Rupiah (`Rp 12.500`), hanya tema terang, tampilan data kosong.
- **Tampilan:** font Plus Jakarta Sans (OFL, 4 bobot statis di `res/font/`), palet hijau `#0B6E4F` lewat tema Material 3, kartu ringkasan hijau pekat di Home/Detail/Laporan, kartu daftar putih ber-garis tipis, angka rata (`tnum`), layar Pindai dengan bingkai bidik, dan label selisih item (mint = cocok, amber = selisih). Diperiksa juga pada skala font 1,3× (teks turun baris, tidak terpotong). Bobot huruf Android 9+ diatur di `values-v28/styles_weights.xml` (di API 26-27 berkas semibold dipakai apa adanya).
- Semua data lokal (Room), OCR berjalan di perangkat, tanpa login, tanpa server, tanpa API key.

## Struktur kode

```
app/src/main/java/com/example/strukpintar/
  parser/   Category.kt, ReceiptParser.kt, ItemParser.kt, CategoryGuesser.kt, RowGrouper.kt,
            DigitRepair.kt, QuickAddParser.kt, SpendingInsights.kt            (Kotlin murni, tanpa Android)
  util/     Rupiah.kt, DateUtils.kt, ReportFormatter.kt
  data/     Expense.kt, ExpenseDao.kt, AppDatabase.kt, ExpenseRepository.kt   (Room)
  ocr/      OcrEngine.kt (ML Kit, dibungkus suspend), ImageEnhancer.kt (kontras), Contrast.kt (hitungan murni)
  ui/       MainActivity, ScanActivity, ReviewActivity, DetailActivity, ReportActivity,
            MainViewModel, ScanViewModel, ReviewViewModel, ReportViewModel,
            ExpenseAdapter, CategoryTotalAdapter, SwipeToDeleteCallback, Insets.kt
app/src/test/                  ReceiptParserTest, ReceiptParserNoiseTest, ItemParserTest, CategoryGuesserTest, RowGrouperTest,
                               DigitRepairTest, QuickAddParserTest, SpendingInsightsTest, ContrastTest, CsvExporterTest, DateUtilsTest, RupiahTest
app/src/androidTest/           AddExpenseFlowTest (Espresso)
```

Database Room v2 (tabel `expenses` + `expense_items`, relasi CASCADE) dengan migrasi v1→v2 yang menjaga data lama.

Alur data: `ScanActivity` → `ScanViewModel` (decode gambar → `OcrEngine` → `ReceiptParser` → `CategoryGuesser`)
→ *explicit intent* + extras → `ReviewActivity` → `ReviewViewModel` → Room → `MainActivity` (Flow memperbarui daftar).

## Tabel syarat soal

| Syarat soal | Cara dipenuhi | File |
|---|---|---|
| **Activities** | 5 Activity terpisah: Main, Scan, Review, Detail, Report | `ui/MainActivity.kt`, `ui/ScanActivity.kt`, `ui/ReviewActivity.kt`, `ui/DetailActivity.kt`, `ui/ReportActivity.kt`, `AndroidManifest.xml` |
| **Intents (explicit)** | Pindah antar Activity; hasil OCR dikirim lewat extras (`EXTRA_STORE`, `EXTRA_TOTAL`, `EXTRA_DATE_EPOCH_DAY`, `EXTRA_CATEGORY`, `EXTRA_ITEM_*`); `EXTRA_EXPENSE_ID` untuk Detail dan Ubah | `ReviewActivity.intentForScan()/intentForEdit()`, `MainActivity` (ke Detail), `ScanActivity` (collector `results`), `MainActivity` |
| **Intents (implicit)** | Kamera (`TakePicture` + `FileProvider`), pemilih gambar (`GetContent`), buka foto struk (`ACTION_VIEW` + `FileProvider`), berbagi laporan teks dan file CSV (`ACTION_SEND` + chooser) | `ScanActivity.kt`, `ReviewActivity.setupReceiptPreview()`, `ReportActivity.shareReport()`, `ui/CsvExportHelper.kt`, `res/xml/file_paths.xml`, provider di `AndroidManifest.xml` |
| **Support libraries** | AndroidX (AppCompat, Activity, Core, RecyclerView, Lifecycle/ViewModel), Material Components, Room, ML Kit Text Recognition, ViewBinding | `app/build.gradle.kts`, `gradle/libs.versions.toml` |
| **User interaction** | Geser-hapus + Undo, date picker, dropdown kategori, validasi form, pilih kamera/galeri, tombol bagikan | `SwipeToDeleteCallback.kt`, `MainActivity.deleteWithUndo()`, `ReviewActivity.kt` |
| **Delightful UX** | Bahasa Indonesia, Rupiah, tema terang (`StrukPintarApp.kt`, `themes.xml`), empty state, animasi garis pemindai + overlay loading, pesan error jelas, edge-to-edge | `res/values*/`, `ui/ScanActivity.kt` (`startScanAnimation`), `activity_main.xml` (`emptyState`), `ui/Insets.kt` |
| **Testing (unit)** | JUnit (96): contoh struk + format angka (`ReceiptParserTest`), item belanja termasuk struk Tlogomas nyata (`ItemParserTest`), penyusunan baris OCR berkolom (`RowGrouperTest`), kategori (`CategoryGuesserTest`), Rupiah/laporan (`RupiahTest`), ekspor CSV: kutip, koma, injeksi rumus, total tidak dobel (`CsvExporterTest`), rentang bulan (`DateUtilsTest`), perbaikan angka OCR (`DigitRepairTest`, `ReceiptParserNoiseTest`), kontras gambar (`ContrastTest`), catat cepat (`QuickAddParserTest`), insight (`SpendingInsightsTest`) | `app/src/test/...` |
| **Debugging** | `Log` dengan TAG `StrukPintar/OCR` di seluruh alur OCR: ukuran gambar, durasi OCR, teks mentah, kandidat total yang dipertimbangkan parser, hasil akhir; `Log.e` untuk error | `ui/ScanViewModel.kt`, `parser/ReceiptParser.kt` (parameter `log`) |
| **UI testing** | Espresso (10): tambah transaksi manual → simpan → kembali ke Home, daftar dan total ikut berubah; validasi form; tambah item + peringatan selisih → Detail → Ubah → hapus + Undo mengembalikan item; navigasi bulan (bulan lalu kosong, tombol berikutnya nonaktif); dialog ekspor + pesan data kosong; ekspor CSV ujung ke ujung (isi file diperiksa baris per baris, chooser terbuka); catat cepat (kalimat → form terisi → simpan; tanpa nominal → pesan, tidak pindah layar); insight (disembunyikan di bulan kosong; "Naik 50% dari periode yang sama bulan lalu" + kategori terbesar dari data DAO) | `app/src/androidTest/.../AddExpenseFlowTest.kt` |

### Penyesuaian OCR (18 Des 2026)

- **Perbaikan salah baca angka (`DigitRepair`):** huruf yang mirip digit hanya diperbaiki pada token berbentuk nominal ribuan atau tanggal: `75.4OO` → `75.400`, `l2.500` → `12.500`, `Rp5O.OOO` → `Rp50.000`, `O5/12/2O26` → `05/12/2026`. Kata dan ukuran biasa (`SOS`, `Pop Mie 75G`, `1.5l`, `Bloo.Zoo`) sengaja tidak berubah (ada tes negatifnya).
- **Baca ulang dengan kontras diperkuat (`ImageEnhancer`):** bila bacaan pertama tidak menemukan total atau item, foto diubah ke skala abu-abu + peregangan histogram (membuang 1% ekstrem agar debu/pantulan tidak menentukan skala), dibaca ulang, dan **hasil yang skornya lebih tinggi dipakai** (`ParsedReceipt.quality`: total paling berbobot, item yang jumlahnya pas dengan total diberi bonus). Foto yang sudah bagus tidak diproses ulang, jadi tidak ada yang memburuk. Pemrosesan per potongan baris agar hemat memori.
- Yang **belum** terbukti: efek nyata kedua langkah ini pada foto struk asli. Logikanya diuji dengan JUnit (data tiruan), bukan dengan koleksi foto struk.

### Cara ReceiptParser menghindari salah ambil total

- Baris dengan kata kunci `subtotal`, `tunai`, `cash`, `kembali`, `change`, `ppn`, `pajak`, `diskon`, `service`, `debit`, `total item`, dll. **dikeluarkan** dari kandidat total.
- Kandidat diberi prioritas: `grand total` / `total bayar` / `total belanja` (3) > `total` (2) > `jumlah` / `tagihan` (1).
- Nominal diambil dari sisi kanan baris; bila label `TOTAL` dan angkanya terpisah baris, angka di baris berikutnya dipakai.
- Format yang didukung: `Rp 12.500`, `Rp12.500`, `12,500`, `45000`, `1.250.000`, `12.500,00`, `12,500.00`. Token seperti tanggal `12.05.2024` ditolak sebagai nominal.

## Yang belum selesai / belum diverifikasi

1. **Versi terbaru belum dicoba di HP fisik.** Saat pengerjaan terakhir Pixel 8 tidak terdeteksi adb, sehingga ekspor CSV,
   navigasi bulan, foto struk di form, palet hijau, dan font baru hanya diuji di emulator (Espresso + tangkapan layar).
2. **Akurasi OCR belum diukur secara sistematis, dan penyesuaian 18 Des belum diuji pada foto asli.** Baru 2 struk yang dicoba manual; akurasi ML Kit pada struk thermal yang
   buram/lecek akan bervariasi. Uji lebih banyak struk dan sesuaikan aturan di `ReceiptParser`/`ItemParser` bila perlu.
3. Alur kamera/galeri → OCR hanya diuji manual (tidak ada Espresso); layar Laporan belum punya Espresso sendiri.
4. Pembacaan item bergantung pada kualitas OCR; item selalu bisa diperbaiki manual dan jumlahnya dicek terhadap total.
5. Riwayat git baru dimulai saat project diunggah ke GitHub (19 Des 2026); pengerjaan sebelumnya tidak punya commit per tahap.
6. Kategori ditebak dari kata kunci sederhana (bukan AI); catat cepat dan insight juga berbasis aturan/hitungan (bukan AI); toko yang tidak dikenal masuk "Lainnya" dan bisa diubah manual.
7. Lint masih menyisakan saran `android.media.ExifInterface` (hanya dipakai di Android 8.0-8.1) dan beberapa saran naik versi library; sengaja tidak diubah agar tidak menambah risiko di akhir.
8. Espresso mensyaratkan animasi perangkat dimatikan (`adb shell settings put global window_animation_scale 0`, juga `transition_animation_scale` dan `animator_duration_scale`); bila menyala, tes bisa gagal tidak menentu (pernah terjadi pada tes Undo).

## Tim dan kredit

| | Peran |
|---|---|
| [ahmdhzq](https://github.com/ahmdhzq) | Pengembang dan pemilik proyek |
| [JForJEN](https://github.com/JForJEN) | Ikut merancang (konsep dan desain, tidak menulis kode) |
| [RenieraE](https://github.com/RenieraE) | Ikut merancang (konsep dan desain, tidak menulis kode) |

**Teknologi pihak ketiga:** pengenalan teks (OCR) memakai **[Google ML Kit](https://developers.google.com/ml-kit) Text Recognition**
(`com.google.mlkit:text-recognition`, model ter-bundle, berjalan di perangkat). Proyek ini hanya membungkusnya (`OcrEngine`) dan
membangun parser struk di atas hasilnya; tidak ada model OCR buatan sendiri. ML Kit milik Google dan tunduk pada ketentuannya sendiri;
proyek ini tidak berafiliasi dengan atau didukung oleh Google. Selain itu: Android Jetpack (Room, ViewModel, Lifecycle, RecyclerView),
Material Components, dan font Plus Jakarta Sans (SIL Open Font License).
