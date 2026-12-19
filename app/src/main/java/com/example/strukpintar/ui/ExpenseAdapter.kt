package com.example.strukpintar.ui

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.strukpintar.data.Expense
import com.example.strukpintar.databinding.ItemExpenseBinding
import com.example.strukpintar.parser.Category
import com.example.strukpintar.util.DateUtils
import com.example.strukpintar.util.Rupiah

class ExpenseAdapter(
    private val onClick: (Expense) -> Unit
) : ListAdapter<ExpenseRow, ExpenseAdapter.Holder>(Diff) {

    class Holder(val binding: ItemExpenseBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemExpenseBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val row = getItem(position)
        val item = row.expense
        with(holder.binding) {
            tvStore.text = item.storeName
            val category = Category.fromName(item.category)
            dotCategory.backgroundTintList = ColorStateList.valueOf(category.color)
            val meta = "${DateUtils.formatDay(item.dateMillis)} • ${category.label}"
            tvMeta.text = if (row.itemCount > 0) "$meta • ${row.itemCount} item" else meta
            tvAmount.text = Rupiah.format(item.amount)
            root.setOnClickListener { onClick(item) }
        }
    }

    fun expenseAt(position: Int): Expense = getItem(position).expense

    private object Diff : DiffUtil.ItemCallback<ExpenseRow>() {
        override fun areItemsTheSame(a: ExpenseRow, b: ExpenseRow) = a.expense.id == b.expense.id
        override fun areContentsTheSame(a: ExpenseRow, b: ExpenseRow) = a == b
    }
}
