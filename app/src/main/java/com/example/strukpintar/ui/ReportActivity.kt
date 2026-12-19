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
import com.example.strukpintar.databinding.ActivityReportBinding
import com.example.strukpintar.util.ReportFormatter
import com.example.strukpintar.util.Rupiah
import kotlinx.coroutines.launch
import java.time.YearMonth

/** Total per kategori untuk bulan berjalan + tombol bagikan (implicit intent ACTION_SEND). */
class ReportActivity : AppCompatActivity() {

    private lateinit var binding: ActivityReportBinding
    private val viewModel: ReportViewModel by viewModels()
    private val adapter = CategoryTotalAdapter()
    private var currentRows: List<CategoryRow> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        binding = ActivityReportBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.applySystemBarPadding()
        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.setTitle(R.string.title_report)

        // Bulan dikirim dari Home lewat explicit intent (format yyyy-MM); bila tidak ada, bulan berjalan.
        intent.getStringExtra(EXTRA_MONTH)?.let { runCatching { YearMonth.parse(it) }.getOrNull() }
            ?.let { viewModel.setMonth(it) }
        binding.tvMonth.text = viewModel.monthLabel
        binding.rvCategories.layoutManager = LinearLayoutManager(this)
        binding.rvCategories.adapter = adapter
        binding.btnShare.setOnClickListener { shareReport() }
        binding.btnExport.setOnClickListener { CsvExportHelper.choose(this, viewModel.month.value) }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.rows.collect { rows ->
                    if (rows == null) return@collect
                    currentRows = rows
                    adapter.submitList(rows)
                    binding.tvTotal.text = Rupiah.format(rows.sumOf { it.total })
                    val empty = rows.isEmpty()
                    binding.emptyState.visibility = if (empty) View.VISIBLE else View.GONE
                    binding.rvCategories.visibility = if (empty) View.GONE else View.VISIBLE
                    binding.btnShare.isEnabled = !empty
                }
            }
        }
    }

    private fun shareReport() {
        val total = currentRows.sumOf { it.total }
        val text = ReportFormatter.build(
            viewModel.monthLabel,
            total,
            currentRows.map { it.category.label to it.total }
        )
        // Implicit intent: ACTION_SEND tanpa menyebut aplikasi tujuan; pengguna memilih lewat chooser.
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, getString(R.string.share_subject, viewModel.monthLabel))
            putExtra(Intent.EXTRA_TEXT, text)
        }
        startActivity(Intent.createChooser(send, getString(R.string.share_chooser)))
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) {
            finish()
            return true
        }
        return super.onOptionsItemSelected(item)
    }

    companion object {
        /** Bulan yang ditampilkan, format yyyy-MM (YearMonth.toString()). */
        const val EXTRA_MONTH = "extra_month"
    }
}
