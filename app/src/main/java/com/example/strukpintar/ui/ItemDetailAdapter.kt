package com.example.strukpintar.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.strukpintar.data.ExpenseItem
import com.example.strukpintar.databinding.ItemDetailRowBinding
import com.example.strukpintar.util.Quantity
import com.example.strukpintar.util.Rupiah

class ItemDetailAdapter : ListAdapter<ExpenseItem, ItemDetailAdapter.Holder>(Diff) {

    class Holder(val binding: ItemDetailRowBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemDetailRowBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val item = getItem(position)
        with(holder.binding) {
            tvName.text = item.name
            tvAmount.text = Rupiah.format(item.amount)
            tvQty.text = if (item.amount < 0) {
                root.context.getString(com.example.strukpintar.R.string.item_discount_label)
            } else {
                "${Quantity.format(item.quantity)} × ${Rupiah.format(Math.round(item.amount / item.quantity))}"
            }
        }
    }

    private object Diff : DiffUtil.ItemCallback<ExpenseItem>() {
        override fun areItemsTheSame(a: ExpenseItem, b: ExpenseItem) = a.id == b.id
        override fun areContentsTheSame(a: ExpenseItem, b: ExpenseItem) = a == b
    }
}
