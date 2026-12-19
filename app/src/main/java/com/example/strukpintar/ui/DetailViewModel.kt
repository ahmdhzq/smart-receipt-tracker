package com.example.strukpintar.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.strukpintar.data.AppDatabase
import com.example.strukpintar.data.Expense
import com.example.strukpintar.data.ExpenseItem
import com.example.strukpintar.data.ExpenseRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

@OptIn(ExperimentalCoroutinesApi::class)
class DetailViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = ExpenseRepository(AppDatabase.get(app).expenseDao())
    private val id = MutableStateFlow(-1L)

    fun setId(value: Long) {
        id.value = value
    }

    /** Ikut berubah otomatis bila transaksi diedit di layar lain. */
    val expense: StateFlow<Expense?> = id
        .flatMapLatest { repo.observeExpense(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val items: StateFlow<List<ExpenseItem>> = id
        .flatMapLatest { repo.observeItems(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}
