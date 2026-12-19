package com.example.strukpintar.parser

import com.example.strukpintar.util.DateUtils
import com.example.strukpintar.util.Rupiah
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs
import kotlin.math.roundToInt

/** Data minimum untuk menghitung insight (dipisahkan dari entity Room agar logikanya bisa diuji JUnit). */
data class InsightExpense(val date: LocalDate, val amount: Long, val category: Category)

enum class Trend { UP, DOWN, FLAT, TOP_CATEGORY }

data class Insight(val text: String, val trend: Trend)

/**
 * Ringkasan singkat pengeluaran satu bulan: perbandingan dengan bulan lalu dan kategori terbesar.
 * Ini hitungan biasa (jumlah dan persentase), bukan machine learning, dan memang tidak diklaim sebagai AI.
 */
object SpendingInsights {

    /** Selisih di bawah ini dianggap "hampir sama". */
    private const val FLAT_PERCENT = 5

    /**
     * @param current transaksi pada [month]
     * @param previous transaksi pada bulan sebelum [month]
     * @param today dipakai agar bulan berjalan dibandingkan secara adil (lihat di bawah)
     */
    fun build(
        month: YearMonth,
        current: List<InsightExpense>,
        previous: List<InsightExpense>,
        today: LocalDate = LocalDate.now()
    ): List<Insight> {
        if (current.isEmpty()) return emptyList()
        return listOfNotNull(comparison(month, current, previous, today), topCategory(current))
    }

    private fun comparison(
        month: YearMonth,
        current: List<InsightExpense>,
        previous: List<InsightExpense>,
        today: LocalDate
    ): Insight? {
        // Bulan berjalan baru sebagian: bandingkan dengan bulan lalu sampai tanggal yang sama, bukan satu bulan penuh,
        // karena kalau tidak, hampir selalu tampak "turun".
        val inProgress = month == YearMonth.from(today)
        val baseline = if (inProgress) previous.filter { it.date.dayOfMonth <= today.dayOfMonth } else previous
        val before = baseline.sumOf { it.amount }
        if (before <= 0L) return null

        val now = current.sumOf { it.amount }
        val percent = ((now - before).toDouble() / before * 100).roundToInt()
        val reference = if (inProgress) "periode yang sama bulan lalu"
        else DateUtils.formatMonth(month.minusMonths(1))

        return when {
            abs(percent) < FLAT_PERCENT -> Insight("Hampir sama dengan $reference.", Trend.FLAT)
            percent > 0 -> Insight("Naik $percent% dari $reference (${Rupiah.format(before)}).", Trend.UP)
            else -> Insight("Turun ${abs(percent)}% dari $reference (${Rupiah.format(before)}).", Trend.DOWN)
        }
    }

    private fun topCategory(current: List<InsightExpense>): Insight? {
        val total = current.sumOf { it.amount }
        if (total <= 0L) return null
        val (category, sum) = current.groupBy { it.category }
            .mapValues { (_, list) -> list.sumOf { it.amount } }
            .maxByOrNull { it.value } ?: return null
        val percent = (sum.toDouble() / total * 100).roundToInt()
        return Insight("Terbesar: ${category.label}, $percent% dari total.", Trend.TOP_CATEGORY)
    }
}
