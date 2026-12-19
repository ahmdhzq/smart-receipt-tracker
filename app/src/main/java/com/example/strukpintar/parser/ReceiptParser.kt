package com.example.strukpintar.parser

import java.time.LocalDate

/** Hasil pembacaan struk. Properti bernilai null bila tidak berhasil ditemukan. */
data class ParsedReceipt(
    val storeName: String?,
    val total: Long?,
    val date: LocalDate?,
    val items: List<ParsedItem> = emptyList()
) {
    /**
     * Skor kasar seberapa lengkap hasil bacaan: dipakai membandingkan dua kali pembacaan foto yang sama
     * (asli vs kontras diperkuat) dan memilih yang lebih baik. Total paling berbobot; item yang jumlahnya
     * pas dengan total diberi bonus karena itu tanda kuat bahwa barisnya terbaca benar.
     */
    val quality: Int
        get() {
            var score = 0
            if (!storeName.isNullOrBlank()) score += 1
            if (total != null) score += 3
            if (date != null) score += 1
            score += items.size.coerceAtMost(30)
            if (total != null && items.isNotEmpty() && items.sumOf { it.amount } == total) score += 5
            return score
        }

    /** True bila total atau item sama sekali tidak terbaca, sehingga layak dicoba lagi dengan gambar yang diperbaiki. */
    val worthSecondLook: Boolean get() = total == null || items.isEmpty()
}

/**
 * Mengambil nama toko, total, dan tanggal dari teks hasil OCR.
 * Kotlin murni (tanpa dependensi Android) agar bisa diuji dengan JUnit biasa.
 *
 * Parameter [log] opsional: ScanViewModel mengisinya dengan Log.d supaya langkah
 * keputusan parser terlihat di Logcat saat debugging.
 */
object ReceiptParser {

    fun parse(rawText: String, log: (String) -> Unit = {}): ParsedReceipt {
        val lines = rawText.lines()
            .map { DigitRepair.fix(it.replace(Regex("\\s+"), " ").trim()) }
            .filter { it.isNotEmpty() }
        log("parse: ${lines.size} baris tidak kosong")

        val store = findStoreName(lines)
        val total = findTotal(lines, log)
        val date = findDate(lines)
        // Sebuah item tidak mungkin lebih mahal dari total struk; yang begitu hampir pasti salah baca
        // (mis. "Harga Jual" sebelum diskon, atau nomor telepon).
        val items = ItemParser.parse(lines, log).filter { total == null || it.amount <= total }
        log("parse: hasil toko=$store, total=$total, tanggal=$date, ${items.size} item")
        return ParsedReceipt(store, total, date, items)
    }

    // ------------------------------------------------------------------ TOTAL

    /** Baris yang JANGAN dianggap total: subtotal, uang tunai, kembalian, pajak, diskon, dll. */
    private val EXCLUDE = Regex(
        "sub\\s*-?\\s*total|tunai|cash|kembali|change|\\bppn\\b|pajak|\\btax\\b|diskon|discount|\\bdisc\\b|" +
            "potongan|hemat|service|servis|\\bdpp\\b|debit|kredit|credit|kartu|\\bcard\\b|voucher|poin|point|" +
            "(total|jumlah)\\s*(item|qty|barang|brg|pcs|produk)"
    )

    private val PRIORITY_3 = Regex(
        "grand\\s*total|total\\s*(bayar|pembayaran|belanja|tagihan|harga|akhir|transaksi)|" +
            "jumlah\\s*(bayar|tagihan|total)|amount\\s*due|total\\s*due|net\\s*total"
    )
    private val PRIORITY_2 = Regex("\\btotal\\b")
    private val PRIORITY_1 = Regex("\\bjumlah\\b|\\bttl\\b|\\btagihan\\b")

    /** 0 = bukan baris total, 3 = paling meyakinkan. */
    private fun totalPriority(lower: String): Int = when {
        EXCLUDE.containsMatchIn(lower) -> 0
        PRIORITY_3.containsMatchIn(lower) -> 3
        PRIORITY_2.containsMatchIn(lower) -> 2
        PRIORITY_1.containsMatchIn(lower) -> 1
        else -> 0
    }

    private fun findTotal(lines: List<String>, log: (String) -> Unit): Long? {
        var bestPriority = 0
        var bestAmount: Long? = null

        for ((index, line) in lines.withIndex()) {
            val priority = totalPriority(line.lowercase())
            if (priority == 0) continue

            // Angka total ada di sisi kanan baris, jadi ambil yang terakhir.
            var amount = amountsIn(line).lastOrNull()
            if (amount == null) {
                // OCR kadang memisahkan label "TOTAL" dan angkanya ke baris berikutnya.
                val next = lines.getOrNull(index + 1)
                if (next != null && totalPriority(next.lowercase()) == 0 &&
                    !EXCLUDE.containsMatchIn(next.lowercase())
                ) {
                    amount = amountsIn(next).firstOrNull()
                }
            }
            log("total: kandidat prioritas=$priority jumlah=$amount dari \"$line\"")
            if (amount == null) continue

            if (priority > bestPriority || (priority == bestPriority && amount > (bestAmount ?: 0))) {
                bestPriority = priority
                bestAmount = amount
            }
        }
        log("total: dipilih $bestAmount (prioritas $bestPriority)")
        return bestAmount
    }

    private val NUMBER_TOKEN = Regex("\\d[\\d.,]*\\d|\\d")
    private const val MIN_AMOUNT = 100L
    private const val MAX_AMOUNT = 9_999_999_999L

    /** Semua nominal Rupiah yang masuk akal pada satu baris, urut dari kiri ke kanan. */
    internal fun amountsIn(line: String): List<Long> =
        NUMBER_TOKEN.findAll(line)
            .mapNotNull { parseAmount(it.value) }
            .filter { it in MIN_AMOUNT..MAX_AMOUNT }
            .toList()

    /**
     * Mengubah token angka menjadi Rupiah utuh. Contoh yang didukung:
     * "12.500", "12,500", "45000", "1.250.000", "12.500,00", "12,500.00".
     * Mengembalikan null untuk token yang bukan nominal (mis. tanggal "12.05.2024").
     */
    internal fun parseAmount(token: String): Long? {
        val dots = token.count { it == '.' }
        val commas = token.count { it == ',' }
        if (dots == 0 && commas == 0) return token.toLongOrNull()

        val lastSeparator = token.indexOfLast { it == '.' || it == ',' }
        val afterLast = token.substring(lastSeparator + 1)
        var integerPart = token
        when {
            // Campuran "." dan ",": pemisah terakhir adalah desimal jika diikuti 1-2 digit.
            dots > 0 && commas > 0 ->
                if (afterLast.length in 1..2) integerPart = token.substring(0, lastSeparator)
            // Satu pemisah saja: 3 digit di belakangnya = ribuan ("12.500"), selain itu desimal ("12.50").
            dots + commas == 1 ->
                if (afterLast.length != 3) integerPart = token.substring(0, lastSeparator)
            // Beberapa pemisah sejenis ("1.250.000") = ribuan semua.
        }

        val groups = integerPart.split('.', ',')
        if (groups.size > 1) {
            if (groups[0].length !in 1..3) return null
            if (groups.drop(1).any { it.length != 3 }) return null
        }
        return groups.joinToString("").toLongOrNull()
    }

    // ------------------------------------------------------------------ TOKO

    private val KNOWN_BRANDS = listOf(
        "indomaret", "alfamart", "alfamidi", "superindo", "hypermart", "giant", "carrefour",
        "transmart", "lotte mart", "ranch market", "circle k", "yogya", "ace hardware", "informa",
        "gramedia", "kfc", "mcdonald", "burger king", "starbucks", "pizza hut", "pertamina",
        "shell", "kimia farma", "guardian", "watsons", "apotek"
    )

    private val NOT_A_STORE = Regex(
        "^(struk|nota|receipt|invoice|kasir|cashier|tanggal|tgl|date|no[.:\\s]|npwp|telp|tel[.:\\s]|" +
            "phone|hp[.:\\s]|jl[.\\s]|jalan|alamat|www\\.|http|terima kasih|thank|selamat datang|welcome)",
        RegexOption.IGNORE_CASE
    )

    // Nama berkas dari layar lain. OCR sering membaca titik jadi huruf ("7.jpg" -> "7Jpg"), jadi titik tidak diwajibkan.
    private val FILE_NAME = Regex("(?:^|[\\s.,\\d])(jpe?g|png|heic|webp|pdf)\\s*$", RegexOption.IGNORE_CASE)
    private val FILE_PREFIX = Regex("^(foto|gambar|screenshot|img|image)[\\s_-]*(struk|nota|receipt|\\d)", RegexOption.IGNORE_CASE)

    // Nomor HP ("08113336422", "0811-3336-422") sering menempel di baris nama toko dan bisa terbaca sebagai nominal.
    private val PHONE = Regex("(?<![\\d.,])0\\d{7,}(?!\\d)|(?<!\\d)08\\d{2}[\\s-]\\d{3,4}[\\s-]\\d{3,4}(?!\\d)")

    /** Membuang nomor telepon dari sebuah baris agar tidak dianggap nominal atau bagian nama. */
    internal fun stripPhoneNumbers(line: String): String =
        line.replace(PHONE, " ").replace(Regex("\\s+"), " ").trim()

    private fun findStoreName(allLines: List<String>): String? {
        val lines = allLines.take(8).map { stripPhoneNumbers(it) }.filter { it.isNotEmpty() }
        // 1) Merek yang dikenal di 8 baris pertama paling dapat dipercaya.
        val brandLine = lines.take(8).firstOrNull { line ->
            val lower = line.lowercase()
            KNOWN_BRANDS.any { lower.contains(it) }
        }
        if (brandLine != null) return cleanStoreName(brandLine)

        // 2) Jika tidak, baris pertama yang terlihat seperti nama (bukan alamat/tanggal/angka).
        val first = lines.take(6).firstOrNull { isPlausibleStoreName(it) }
        return first?.let { cleanStoreName(it) }
    }

    private fun isPlausibleStoreName(line: String): Boolean {
        val letters = line.count { it.isLetter() }
        if (letters < 3) return false
        if (letters.toDouble() / line.length < 0.5) return false
        if (NOT_A_STORE.containsMatchIn(line)) return false
        if (FILE_NAME.containsMatchIn(line) || FILE_PREFIX.containsMatchIn(line)) return false // mis. teks "foto struk 7.jpg" dari layar lain
        if (amountsIn(line).isNotEmpty()) return false
        if (parseDate(line) != null) return false
        return true
    }

    private fun cleanStoreName(line: String): String {
        val trimmed = line.trim(' ', '*', '-', '=', '_', '.', ':', '#')
        if (trimmed != trimmed.uppercase()) return trimmed
        // "INDOMARET TEBET" -> "Indomaret Tebet"; singkatan pendek (KFC, PT) dibiarkan kapital.
        return trimmed.split(' ').joinToString(" ") { word ->
            if (word.length <= 3) word else word.lowercase().replaceFirstChar { it.uppercase() }
        }
    }

    // --------------------------------------------------------------- TANGGAL

    internal val MONTHS = mapOf(
        "jan" to 1, "januari" to 1, "feb" to 2, "februari" to 2, "mar" to 3, "maret" to 3,
        "apr" to 4, "april" to 4, "mei" to 5, "may" to 5, "jun" to 6, "juni" to 6,
        "jul" to 7, "juli" to 7, "agu" to 8, "agt" to 8, "agus" to 8, "agustus" to 8, "aug" to 8,
        "sep" to 9, "sept" to 9, "september" to 9, "okt" to 10, "oct" to 10, "oktober" to 10,
        "nov" to 11, "november" to 11, "des" to 12, "dec" to 12, "desember" to 12
    )

    private val DATE_ISO = Regex("(?<![\\d.,/\\-])(\\d{4})([./\\-])(\\d{1,2})\\2(\\d{1,2})(?!\\d)")
    private val DATE_NUMERIC = Regex("(?<![\\d.,/\\-])(\\d{1,2})([./\\-])(\\d{1,2})\\2(\\d{4}|\\d{2})(?!\\d)")
    private val DATE_TEXT = Regex("(?<!\\d)(\\d{1,2})[ \\-/.]?([A-Za-z]{3,9})\\.?,?[ \\-/.]?(\\d{4}|\\d{2})(?!\\d)")

    private fun findDate(lines: List<String>): LocalDate? =
        lines.firstNotNullOfOrNull { parseDate(it) }

    /** Mencoba tiga format: yyyy-MM-dd, dd/MM/yyyy (juga - dan .), dan "5 Des 2026". */
    internal fun parseDate(line: String): LocalDate? {
        DATE_ISO.find(line)?.let { m ->
            makeDate(m.groupValues[1].toInt(), m.groupValues[3].toInt(), m.groupValues[4].toInt())?.let { return it }
        }
        DATE_NUMERIC.find(line)?.let { m ->
            val year = normalizeYear(m.groupValues[4])
            makeDate(year, m.groupValues[3].toInt(), m.groupValues[1].toInt())?.let { return it }
        }
        for (m in DATE_TEXT.findAll(line)) {
            val month = MONTHS[m.groupValues[2].lowercase()] ?: continue
            makeDate(normalizeYear(m.groupValues[3]), month, m.groupValues[1].toInt())?.let { return it }
        }
        return null
    }

    private fun normalizeYear(text: String): Int {
        val year = text.toInt()
        return if (text.length == 2) 2000 + year else year
    }

    private fun makeDate(year: Int, month: Int, day: Int): LocalDate? {
        if (year !in 2000..2100) return null
        return try {
            LocalDate.of(year, month, day)
        } catch (e: java.time.DateTimeException) {
            null
        }
    }
}
