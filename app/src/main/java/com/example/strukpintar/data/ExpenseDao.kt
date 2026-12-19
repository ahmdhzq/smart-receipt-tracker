package com.example.strukpintar.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
abstract class ExpenseDao {
    @Query("SELECT * FROM expenses WHERE dateMillis >= :start AND dateMillis < :end ORDER BY dateMillis DESC, id DESC")
    abstract fun observeBetween(start: Long, end: Long): Flow<List<Expense>>

    // Untuk ekspor CSV: urut dari tanggal terlama agar file enak dibaca di spreadsheet.
    @Query("SELECT * FROM expenses WHERE dateMillis >= :start AND dateMillis < :end ORDER BY dateMillis, id")
    abstract suspend fun getBetween(start: Long, end: Long): List<Expense>

    @Query(
        "SELECT i.* FROM expense_items i INNER JOIN expenses e ON e.id = i.expenseId " +
            "WHERE e.dateMillis >= :start AND e.dateMillis < :end ORDER BY i.id"
    )
    abstract suspend fun getItemsBetween(start: Long, end: Long): List<ExpenseItem>

    @Query("SELECT COALESCE(SUM(amount), 0) FROM expenses WHERE dateMillis >= :start AND dateMillis < :end")
    abstract fun observeTotalBetween(start: Long, end: Long): Flow<Long>

    @Query(
        "SELECT category, SUM(amount) AS total FROM expenses " +
            "WHERE dateMillis >= :start AND dateMillis < :end " +
            "GROUP BY category ORDER BY total DESC"
    )
    abstract fun observeCategoryTotals(start: Long, end: Long): Flow<List<CategoryTotal>>

    @Query("SELECT * FROM expenses WHERE id = :id")
    abstract fun observeExpense(id: Long): Flow<Expense?>

    @Query("SELECT * FROM expenses WHERE id = :id")
    abstract suspend fun getExpense(id: Long): Expense?

    @Query("SELECT * FROM expense_items WHERE expenseId = :expenseId ORDER BY id")
    abstract fun observeItems(expenseId: Long): Flow<List<ExpenseItem>>

    @Query("SELECT * FROM expense_items WHERE expenseId = :expenseId ORDER BY id")
    abstract suspend fun getItems(expenseId: Long): List<ExpenseItem>

    @Query("SELECT expenseId, COUNT(*) AS count FROM expense_items GROUP BY expenseId")
    abstract fun observeItemCounts(): Flow<List<ItemCount>>

    // REPLACE dipakai agar Undo hapus bisa memasukkan kembali baris dengan id yang sama.
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    protected abstract suspend fun insertExpense(expense: Expense): Long

    @Update
    protected abstract suspend fun updateExpense(expense: Expense)

    @Insert
    protected abstract suspend fun insertItems(items: List<ExpenseItem>)

    @Query("DELETE FROM expense_items WHERE expenseId = :expenseId")
    protected abstract suspend fun deleteItemsOf(expenseId: Long)

    @Delete
    abstract suspend fun delete(expense: Expense)

    /** Simpan transaksi baru (id = 0) atau ubah yang sudah ada, beserta item-itemnya, dalam satu transaksi DB. */
    @Transaction
    open suspend fun save(expense: Expense, items: List<ExpenseItem>): Long {
        val id = if (expense.id == 0L) {
            insertExpense(expense)
        } else {
            updateExpense(expense)
            deleteItemsOf(expense.id)
            expense.id
        }
        insertItems(items.map { it.copy(id = 0, expenseId = id) })
        return id
    }

    /** Dipakai Undo hapus: kembalikan transaksi dengan id aslinya dan item-itemnya. */
    @Transaction
    open suspend fun restore(expense: Expense, items: List<ExpenseItem>) {
        insertExpense(expense)
        insertItems(items.map { it.copy(id = 0, expenseId = expense.id) })
    }
}
