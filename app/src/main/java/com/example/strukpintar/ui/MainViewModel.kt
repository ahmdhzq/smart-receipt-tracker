package com.example.strukpintar.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.strukpintar.data.AppDatabase
import com.example.strukpintar.data.Expense
import com.example.strukpintar.data.ExpenseItem
import com.example.strukpintar.data.ExpenseRepository
import com.example.strukpintar.parser.Category
import com.example.strukpintar.parser.Insight
import com.example.strukpintar.parser.InsightExpense
import com.example.strukpintar.parser.SpendingInsights
import com.example.strukpintar.util.DateUtils
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.YearMonth

/** Satu baris di daftar Home: transaksi + jumlah item belanjanya. */
data class ExpenseRow(val expense: Expense, val itemCount: Int)

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = ExpenseRepository(AppDatabase.get(app).expenseDao())

    /** Bulan yang sedang ditampilkan (daftar, total, dan ekspor mengikutinya). */
    private val _month = MutableStateFlow(YearMonth.now())
    val month: StateFlow<YearMonth> = _month

    /** Bulan kalender saat ini; dipakai untuk menonaktifkan tombol "bulan berikutnya". */
    private var realMonth = YearMonth.now()

    fun previousMonth() { _month.value = _month.value.minusMonths(1) }

    fun nextMonth() {
        if (_month.value < YearMonth.now()) _month.value = _month.value.plusMonths(1)
    }

    /** Dipakai setelah menyimpan: loncat ke bulan transaksi yang baru disimpan agar langsung terlihat. */
    fun showMonth(month: YearMonth) { _month.value = month }

    /** Dipanggil saat layar tampil lagi. Bila bulan kalender berganti dan pengguna masih di "bulan ini", ikut maju. */
    fun refreshMonth() {
        val now = YearMonth.now()
        if (_month.value == realMonth && now != realMonth) _month.value = now
        realMonth = now
    }

    /** Transaksi pada bulan terpilih, terbaru di atas. null = belum selesai dimuat (agar empty state tidak berkedip). */
    val rows: StateFlow<List<ExpenseRow>?> = combine(
        _month.flatMapLatest { m ->
            val range = DateUtils.monthRange(m)
            repo.expensesBetween(range.first, range.second)
        },
        repo.itemCounts.map { counts -> counts.associate { it.expenseId to it.count } }
    ) { list, counts -> list.map { ExpenseRow(it, counts[it.id] ?: 0) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Total bulan terpilih dihitung dari daftar yang sama, sehingga kartu dan daftar selalu cocok. */
    val monthTotal: StateFlow<Long> = rows.map { list -> list?.sumOf { it.expense.amount } ?: 0L }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0L)

    /** Insight bulan terpilih: dibandingkan dengan bulan sebelumnya (dua kueri kecil, keduanya ikut berubah bila data berubah). */
    val insights: StateFlow<List<Insight>> = _month.flatMapLatest { m ->
        val now = DateUtils.monthRange(m)
        val before = DateUtils.monthRange(m.minusMonths(1))
        combine(
            repo.expensesBetween(now.first, now.second),
            repo.expensesBetween(before.first, before.second)
        ) { current, previous ->
            SpendingInsights.build(m, current.map(::toInsightExpense), previous.map(::toInsightExpense))
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private fun toInsightExpense(e: Expense) =
        InsightExpense(DateUtils.fromMillis(e.dateMillis), e.amount, Category.fromName(e.category))

    // Item milik transaksi yang baru dihapus. Menghapus transaksi ikut menghapus item-nya (CASCADE),
    // jadi item disimpan di sini agar Undo bisa mengembalikan semuanya.
    private val deletedItems = mutableMapOf<Long, List<ExpenseItem>>()

    fun delete(expense: Expense) {
        viewModelScope.launch {
            deletedItems[expense.id] = repo.getItems(expense.id)
            repo.delete(expense)
        }
    }

    /** Dipakai tombol Undo: memasukkan kembali transaksi yang sama (id sama) beserta item-itemnya. */
    fun restore(expense: Expense) {
        viewModelScope.launch {
            repo.restore(expense, deletedItems.remove(expense.id).orEmpty())
        }
    }
}
