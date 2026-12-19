package com.example.strukpintar.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.strukpintar.data.AppDatabase
import com.example.strukpintar.data.Expense
import com.example.strukpintar.data.ExpenseItem
import com.example.strukpintar.data.ExpenseRepository
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

/** Isian satu baris item di form; disimpan di ViewModel supaya selamat dari rotasi layar. */
class ItemDraft(
    var name: String = "",
    var quantity: String = "1",
    var amount: String = ""
)

class ReviewViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = ExpenseRepository(AppDatabase.get(app).expenseDao())

    val drafts = mutableListOf<ItemDraft>()
    var draftsInitialised = false

    /** Transaksi asli saat mode ubah (untuk mempertahankan createdAt). */
    var original: Expense? = null

    private val _saved = Channel<Unit>(Channel.BUFFERED)

    /** Event satu kali: transaksi sudah tersimpan, Activity boleh pindah ke Home. */
    val saved = _saved.receiveAsFlow()

    fun save(expense: Expense, items: List<ExpenseItem>) {
        viewModelScope.launch {
            repo.save(expense, items)
            _saved.send(Unit)
        }
    }

    /** Muat transaksi + item untuk mode ubah. */
    suspend fun load(id: Long): Pair<Expense, List<ExpenseItem>>? {
        val expense = repo.getExpense(id) ?: return null
        original = expense
        return expense to repo.getItems(id)
    }
}
