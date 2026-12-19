package com.example.strukpintar.parser

import java.time.DateTimeException
import java.time.LocalDate
import kotlin.math.roundToLong

/** Hasil membaca satu kalimat catatan cepat. Properti null = tidak disebutkan. */
data class QuickEntry(val title: String?, val amount: Long?, val date: LocalDate)

/**
 * Membaca catatan pengeluaran berbahasa Indonesia seperti "kopi 25rb kemarin" atau "bayar listrik Rp 150.000 5 des".
 *
 * Ini parser berbasis aturan (regex), BUKAN model ML: ML Kit Entity Extraction belum mendukung bahasa Indonesia.
 * Kotlin murni agar bisa diuji JUnit. Tanggal tak disebut = hari ini; tahun tak disebut = tahun ini
 * (atau tahun lalu bila hasilnya jatuh di masa depan).
 */
object QuickAddParser {

    // ---------------------------------------------------------------- nominal

    // "25rb", "25 ribu", "2,5jt", "1 juta", "25k", boleh didahului "Rp".
    private val UNIT_AMOUNT = Regex("(?i)(?:rp\\.?\\s*)?(\\d+(?:[.,]\\d+)?)\\s*(juta|jt|ribu|rb|k)(?![\\p{L}\\d])")
    private val PLAIN_AMOUNT = Regex("(?i)(rp\\.?\\s*)?(\\d[\\d.,]*\\d|\\d)")
    private val THOUSANDS = Regex("\\d{1,3}([.,]\\d{3})+")

    private const val MIN_AMOUNT = 100L
    private const val MAX_AMOUNT = 9_999_999_999L

    private fun unitValue(number: String, unit: String): Long? {
        val base = if (THOUSANDS.matches(number)) number.replace(".", "").replace(",", "").toDouble()
        else number.replace(',', '.').toDoubleOrNull() ?: return null
        val multiplier = if (unit.lowercase() in setOf("juta", "jt")) 1_000_000 else 1_000
        return (base * multiplier).roundToLong().takeIf { it in MIN_AMOUNT..MAX_AMOUNT }
    }

    // ---------------------------------------------------------------- tanggal

    private val DAY_BEFORE_YESTERDAY = Regex("(?i)\\bkemarin\\s+lusa\\b|\\blusa\\s+kemarin\\b")
    private val YESTERDAY = Regex("(?i)\\b(?:kemarin|kemaren|semalam)\\b")
    private val DAYS_AGO = Regex("(?i)\\b(\\d{1,2})\\s+hari\\s+(?:yang\\s+)?lalu\\b")
    private val WEEK_AGO = Regex("(?i)\\bminggu\\s+(?:yang\\s+)?lalu\\b")
    private val TODAY = Regex("(?i)\\b(?:hari\\s+ini|barusan|sekarang|tadi(?:\\s+(?:pagi|siang|sore|malam))?)\\b")
    private val TEXT_DATE = Regex("(?i)(?<![\\d.,])(\\d{1,2})\\s+([a-z]{3,9})\\.?(?:\\s+(\\d{4}))?(?!\\d)")
    private val NUMERIC_DATE = Regex("(?<![\\d.,/-])(\\d{1,2})[/-](\\d{1,2})(?:[/-](\\d{4}|\\d{2}))?(?![\\d/-])")

    // ------------------------------------------------------------------ judul

    private val CONNECTORS = Regex("(?i)\\b(seharga|sebesar|senilai|sebanyak|total|rp)\\b")
    private val LEADING_FILLER =
        Regex("(?i)^(tadi|barusan|aku|saya|habis|abis|beli|membeli|bayar|membayar|belanja|jajan|buat|untuk|catat|tambah|nambah|di|ke|dari|pada)\\s+")
    private val TRAILING_FILLER = Regex("(?i)\\s+(di|pada|untuk|ke|dari|sekitar)$")

    fun parse(input: String, today: LocalDate = LocalDate.now()): QuickEntry {
        var rest = input.trim()

        // 1) Tanggal dulu, supaya angka tanggal ("5 des", "12/05") tidak terbaca sebagai nominal.
        val (afterDate, date) = extractDate(rest, today)
        rest = afterDate

        // 2) Nominal.
        val (afterAmount, amount) = extractAmount(rest)
        rest = afterAmount

        return QuickEntry(title = cleanTitle(rest), amount = amount, date = date)
    }

    private fun extractDate(text: String, today: LocalDate): Pair<String, LocalDate> {
        fun cut(m: MatchResult) = text.removeRange(m.range)
        fun relative(regex: Regex, days: (MatchResult) -> Long): Pair<String, LocalDate>? =
            regex.find(text)?.let { cut(it) to today.minusDays(days(it)) }

        relative(DAY_BEFORE_YESTERDAY) { 2 }?.let { return it }
        relative(YESTERDAY) { 1 }?.let { return it }
        relative(DAYS_AGO) { it.groupValues[1].toLong() }?.let { return it }
        relative(WEEK_AGO) { 7 }?.let { return it }

        for (m in TEXT_DATE.findAll(text)) {
            val month = ReceiptParser.MONTHS[m.groupValues[2].lowercase()] ?: continue
            val date = resolve(today, m.groupValues[1].toInt(), month, m.groupValues[3]) ?: continue
            return cut(m) to date
        }
        NUMERIC_DATE.find(text)?.let { m ->
            resolve(today, m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3])?.let { return cut(m) to it }
        }
        TODAY.find(text)?.let { return cut(it) to today }
        return text to today
    }

    /** Menyusun tanggal; tanpa tahun dipilih tahun terdekat yang tidak jatuh di masa depan. */
    private fun resolve(today: LocalDate, day: Int, month: Int, yearText: String): LocalDate? = try {
        if (yearText.isEmpty()) {
            val thisYear = LocalDate.of(today.year, month, day)
            if (thisYear.isAfter(today)) thisYear.minusYears(1) else thisYear
        } else {
            val year = yearText.toInt().let { if (yearText.length == 2) 2000 + it else it }
            val date = LocalDate.of(year, month, day)
            if (date.isAfter(today)) today else date // tidak ada transaksi di masa depan
        }
    } catch (e: DateTimeException) {
        null
    }

    private fun extractAmount(text: String): Pair<String, Long?> {
        UNIT_AMOUNT.find(text)?.let { m ->
            unitValue(m.groupValues[1], m.groupValues[2])?.let { return text.removeRange(m.range) to it }
        }
        // Angka polos: utamakan yang diawali "Rp", selain itu ambil yang terbesar.
        val candidates = PLAIN_AMOUNT.findAll(text).mapNotNull { m ->
            val value = ReceiptParser.parseAmount(m.groupValues[2])?.takeIf { it in MIN_AMOUNT..MAX_AMOUNT }
            value?.let { Triple(m, it, m.groupValues[1].isNotEmpty()) }
        }.toList()
        val chosen = candidates.firstOrNull { it.third } ?: candidates.maxByOrNull { it.second } ?: return text to null
        return text.removeRange(chosen.first.range) to chosen.second
    }

    private fun cleanTitle(raw: String): String? {
        var t = raw.replace(CONNECTORS, " ").replace(Regex("[,;:!?]+"), " ")
        t = t.replace(Regex("\\s+"), " ").trim(' ', '.', '-', '/')
        while (true) {
            val stripped = t.replace(LEADING_FILLER, "")
            if (stripped == t || stripped.isBlank()) break
            t = stripped
        }
        t = t.replace(TRAILING_FILLER, "").trim(' ', '.', '-', '/')
        return t.takeIf { it.isNotBlank() }?.replaceFirstChar { it.uppercase() }
    }
}
