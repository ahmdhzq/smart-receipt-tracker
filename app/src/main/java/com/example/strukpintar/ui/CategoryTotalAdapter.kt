package com.example.strukpintar.ui

import android.content.res.ColorStateList
import android.graphics.Color
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.graphics.ColorUtils
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.strukpintar.databinding.ItemCategoryTotalBinding
import com.example.strukpintar.util.Rupiah

class CategoryTotalAdapter : ListAdapter<CategoryRow, CategoryTotalAdapter.Holder>(Diff) {

    class Holder(val binding: ItemCategoryTotalBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemCategoryTotalBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val row = getItem(position)
        with(holder.binding) {
            tvCategory.text = row.category.label
            tvAmount.text = Rupiah.format(row.total)
            tvPercent.text = root.context.getString(com.example.strukpintar.R.string.percent_format, row.percent)
            dotCategory.backgroundTintList = ColorStateList.valueOf(row.category.color)
            progress.setIndicatorColor(row.category.color)
            // Jalur pucat berwarna sama. Harus OPAK: jalur transparan menumpuk di ujungnya dan tampak seperti titik gelap.
            progress.trackColor = ColorUtils.compositeColors(ColorUtils.setAlphaComponent(row.category.color, 38), Color.WHITE)
            progress.trackStopIndicatorSize = 0 // tanpa titik di ujung jalur
            progress.indicatorTrackGapSize = 0 // tanpa celah antara bar dan jalur
            progress.setProgressCompat(row.percent, false)
        }
    }

    private object Diff : DiffUtil.ItemCallback<CategoryRow>() {
        override fun areItemsTheSame(a: CategoryRow, b: CategoryRow) = a.category == b.category
        override fun areContentsTheSame(a: CategoryRow, b: CategoryRow) = a == b
    }
}
