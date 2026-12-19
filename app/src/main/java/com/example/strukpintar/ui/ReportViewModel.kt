package com.example.strukpintar.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.strukpintar.data.AppDatabase
import com.example.strukpintar.data.ExpenseRepository
import com.example.strukpintar.parser.Category
import com.example.strukpintar.util.DateUtils
import com.example.strukpintar.util.ReportFormatter
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.YearMonth

/** Satu baris Laporan: kategori, total, dan persentasenya (sudah dihitung agar DiffUtil ikut melihat perubahannya). */
data class CategoryRow(val category: Category, val total: Long, val percent: Int)

@OptIn(ExperimentalCoroutinesApi::class)
class ReportViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = ExpenseRepository(AppDatabase.get(app).expenseDao())

    val month = MutableStateFlow(YearMonth.now())

    fun setMonth(value: YearMonth) { month.value = value }

    val monthLabel: String get() = DateUtils.formatMonth(month.value)

    /** Total per kategori pada bulan terpilih, terbesar di atas. null = belum dimuat. */
    val rows: StateFlow<List<CategoryRow>?> = month
        .flatMapLatest { m ->
            val range = DateUtils.monthRange(m)
            repo.categoryTotals(range.first, range.second)
        }
        .map { list ->
            val grand = list.sumOf { it.total }
            list.map { CategoryRow(Category.fromName(it.category), it.total, ReportFormatter.percent(it.total, grand)) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
