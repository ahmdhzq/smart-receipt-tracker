package com.example.strukpintar.ui

import android.content.Intent
import android.os.Bundle
import android.view.MenuItem
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.strukpintar.R
import com.example.strukpintar.databinding.ActivityDetailBinding
import com.example.strukpintar.parser.Category
import com.example.strukpintar.util.DateUtils
import com.example.strukpintar.util.Rupiah
import com.google.android.material.divider.MaterialDividerItemDecoration
import kotlinx.coroutines.launch

/** Rincian satu transaksi: ringkasan + daftar item belanja. Tombol "Ubah" membuka form dengan data terisi. */
class DetailActivity : AppCompatActivity() {

    private lateinit var binding: ActivityDetailBinding
    private val viewModel: DetailViewModel by viewModels()
    private val adapter = ItemDetailAdapter()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        binding = ActivityDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.applySystemBarPadding()
        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.setTitle(R.string.title_detail)

        val id = intent.getLongExtra(EXTRA_EXPENSE_ID, -1L)
        if (id < 0) {
            finish()
            return
        }
        viewModel.setId(id)

        binding.rvItems.layoutManager = LinearLayoutManager(this)
        binding.rvItems.adapter = adapter
        binding.rvItems.addItemDecoration(
            MaterialDividerItemDecoration(this, MaterialDividerItemDecoration.VERTICAL).apply { isLastItemDecorated = false }
        )
        binding.btnEdit.setOnClickListener {
            startActivity(ReviewActivity.intentForEdit(this, id))
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.expense.collect { e ->
                        if (e == null) return@collect
                        binding.tvStore.text = e.storeName
                        binding.tvMeta.text = "${DateUtils.formatDay(e.dateMillis)} • ${Category.fromName(e.category).label}"
                        binding.tvTotal.text = Rupiah.format(e.amount)
                        updateSum()
                    }
                }
                launch {
                    viewModel.items.collect { items ->
                        adapter.submitList(items)
                        binding.tvNoItems.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
                        binding.cardItems.visibility = if (items.isEmpty()) View.GONE else View.VISIBLE
                        binding.tvItemsTitle.text = getString(R.string.items_title_count, items.size)
                        updateSum()
                    }
                }
            }
        }
    }

    /** Membandingkan jumlah item dengan total transaksi, supaya salah baca OCR kelihatan. */
    private fun updateSum() {
        val expense = viewModel.expense.value
        val items = viewModel.items.value
        if (expense == null || items.isEmpty()) {
            binding.tvItemsSum.visibility = View.GONE
            return
        }
        val sum = items.sumOf { it.amount }
        val match = sum == expense.amount
        binding.tvItemsSum.setBackgroundResource(if (match) R.drawable.bg_ok else R.drawable.bg_notice)
        binding.tvItemsSum.setTextColor(getColor(if (match) R.color.brand_on_primary_container else R.color.notice_text))
        binding.tvItemsSum.text = if (match) {
            getString(R.string.detail_sum_match, Rupiah.format(sum))
        } else {
            getString(R.string.detail_sum_diff, Rupiah.format(sum), Rupiah.format(Math.abs(expense.amount - sum)))
        }
        binding.tvItemsSum.visibility = View.VISIBLE
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) {
            finish()
            return true
        }
        return super.onOptionsItemSelected(item)
    }

    companion object {
        const val EXTRA_EXPENSE_ID = "extra_expense_id"
    }
}
