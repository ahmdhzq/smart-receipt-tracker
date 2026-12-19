package com.example.strukpintar.data

import com.example.strukpintar.parser.Category
import com.example.strukpintar.util.CsvExpense
import com.example.strukpintar.util.CsvItem
import com.example.strukpintar.util.DateUtils
import kotlinx.coroutines.flow.Flow

/** Satu pintu akses data untuk ViewModel. */
class ExpenseRepository(private val dao: ExpenseDao) {
    val itemCounts: Flow<List<ItemCount>> = dao.observeItemCounts()

    /** Transaksi dalam rentang [start, end) epoch millis, terbaru di atas. */
    fun expensesBetween(start: Long, end: Long): Flow<List<Expense>> = dao.observeBetween(start, end)

    fun totalBetween(start: Long, end: Long): Flow<Long> = dao.observeTotalBetween(start, end)

    /** Data siap-ekspor CSV untuk rentang [start, end): transaksi terlama dulu, lengkap dengan item-nya. */
    suspend fun exportRows(start: Long, end: Long): List<CsvExpense> {
        val itemsByExpense = dao.getItemsBetween(start, end).groupBy { it.expenseId }
        return dao.getBetween(start, end).map { e ->
            CsvExpense(
                date = DateUtils.fromMillis(e.dateMillis),
                store = e.storeName,
                category = Category.fromName(e.category).label,
                total = e.amount,
                items = itemsByExpense[e.id].orEmpty().map { CsvItem(it.name, it.quantity, it.amount) }
            )
        }
    }

    fun categoryTotals(start: Long, end: Long): Flow<List<CategoryTotal>> =
        dao.observeCategoryTotals(start, end)

    fun observeExpense(id: Long): Flow<Expense?> = dao.observeExpense(id)

    fun observeItems(id: Long): Flow<List<ExpenseItem>> = dao.observeItems(id)

    suspend fun getExpense(id: Long): Expense? = dao.getExpense(id)

    suspend fun getItems(id: Long): List<ExpenseItem> = dao.getItems(id)

    suspend fun save(expense: Expense, items: List<ExpenseItem> = emptyList()) {
        dao.save(expense, items)
    }

    suspend fun restore(expense: Expense, items: List<ExpenseItem>) {
        dao.restore(expense, items)
    }

    suspend fun delete(expense: Expense) {
        dao.delete(expense)
    }
}
