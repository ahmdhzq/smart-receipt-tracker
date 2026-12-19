package com.example.strukpintar.ui

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.strukpintar.R
import com.example.strukpintar.databinding.ActivityMainBinding
import com.example.strukpintar.parser.CategoryGuesser
import com.example.strukpintar.parser.Insight
import com.example.strukpintar.parser.QuickAddParser
import com.example.strukpintar.parser.Trend
import com.example.strukpintar.util.DateUtils
import com.example.strukpintar.util.Rupiah
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val viewModel: MainViewModel by viewModels()
    private val adapter = ExpenseAdapter { expense ->
        // Explicit intent + extra id: buka rincian transaksi.
        startActivity(Intent(this, DetailActivity::class.java).putExtra(DetailActivity.EXTRA_EXPENSE_ID, expense.id))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.applySystemBarPadding()
        setSupportActionBar(binding.toolbar)


        binding.rvExpenses.layoutManager = LinearLayoutManager(this)
        binding.rvExpenses.adapter = adapter
        ItemTouchHelper(SwipeToDeleteCallback { position -> deleteWithUndo(position) })
            .attachToRecyclerView(binding.rvExpenses)

        // Explicit intent: pindah ke Activity lain di dalam aplikasi ini.
        binding.btnScan.setOnClickListener { startActivity(Intent(this, ScanActivity::class.java)) }
        binding.btnManual.setOnClickListener { startActivity(Intent(this, ReviewActivity::class.java)) }
        binding.btnReport.setOnClickListener { openReport() }
        binding.btnPrevMonth.setOnClickListener { viewModel.previousMonth() }
        binding.btnNextMonth.setOnClickListener { viewModel.nextMonth() }
        setupQuickAdd()

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.rows.collect { list ->
                        if (list == null) return@collect
                        adapter.submitList(list)
                        binding.tvCount.text = getString(R.string.transactions_count, list.size)
                        binding.emptyState.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
                        binding.rvExpenses.visibility = if (list.isEmpty()) View.INVISIBLE else View.VISIBLE
                    }
                }
                launch {
                    viewModel.month.collect { month ->
                        binding.tvMonth.text = DateUtils.formatMonth(month)
                        val canGoNext = month < YearMonth.now() // tidak ada transaksi di masa depan
                        binding.btnNextMonth.isEnabled = canGoNext
                        binding.btnNextMonth.alpha = if (canGoNext) 1f else 0.38f // tint ikon tetap, jadi redupkan manual
                        binding.rvExpenses.scrollToPosition(0)
                    }
                }
                launch { viewModel.monthTotal.collect { binding.tvMonthTotal.text = Rupiah.format(it) } }
                launch { viewModel.insights.collect { showInsights(it) } }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.refreshMonth()
    }

    // Dipanggil saat kembali dari ReviewActivity (CLEAR_TOP + SINGLE_TOP): tampilkan konfirmasi.
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(EXTRA_SAVED, false)) {
            intent.removeExtra(EXTRA_SAVED)
            // Loncat ke bulan transaksi yang baru disimpan, supaya langsung terlihat di daftar dan kartu total.
            val day = intent.getLongExtra(EXTRA_SAVED_EPOCH_DAY, Long.MIN_VALUE)
            if (day != Long.MIN_VALUE) viewModel.showMonth(YearMonth.from(LocalDate.ofEpochDay(day)))
            Snackbar.make(binding.root, R.string.msg_saved, Snackbar.LENGTH_SHORT)
                .setAnchorView(binding.bottomBar).show()
        }
    }

    override fun onCreateOptionsMenu(menu: android.view.Menu): Boolean {
        menuInflater.inflate(R.menu.menu_main, menu)
        return true
    }

    override fun onOptionsItemSelected(item: android.view.MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_export -> { CsvExportHelper.choose(this, viewModel.month.value); true }
            else -> super.onOptionsItemSelected(item)
        }
    }

    /** Isi dua baris insight di kartu hijau; kartu menyembunyikan bagian ini bila bulan kosong. */
    private fun showInsights(list: List<Insight>) {
        binding.insightBox.visibility = if (list.isEmpty()) View.GONE else View.VISIBLE
        val lines = listOf(binding.tvInsight1, binding.tvInsight2)
        lines.forEachIndexed { i, tv ->
            val insight = list.getOrNull(i)
            tv.visibility = if (insight == null) View.GONE else View.VISIBLE
            if (insight != null) {
                tv.text = insight.text
                tv.setCompoundDrawablesRelativeWithIntrinsicBounds(iconFor(insight.trend), 0, 0, 0)
            }
        }
    }

    private fun iconFor(trend: Trend): Int = when (trend) {
        Trend.UP -> R.drawable.ic_trend_up
        Trend.DOWN -> R.drawable.ic_trend_down
        Trend.FLAT -> R.drawable.ic_trend_flat
        Trend.TOP_CATEGORY -> R.drawable.ic_pie
    }

    // ------------------------------------------------------------- catat cepat

    private fun setupQuickAdd() {
        binding.tilQuick.setEndIconOnClickListener { submitQuickAdd() }
        binding.etQuick.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_SEND) { submitQuickAdd(); true } else false
        }
        binding.etQuick.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: android.text.Editable?) { binding.tilQuick.error = null }
        })
    }

    /** Membaca kalimat lalu membuka form terisi. Tidak menyimpan otomatis: pengguna tetap memeriksa dulu. */
    private fun submitQuickAdd() {
        val text = binding.etQuick.text?.toString().orEmpty().trim()
        if (text.isEmpty()) return
        val entry = QuickAddParser.parse(text)
        if (entry.amount == null) {
            binding.tilQuick.error = getString(R.string.quick_error_amount)
            return
        }
        val category = CategoryGuesser.guess(entry.title, text)
        binding.etQuick.text?.clear()
        // Explicit intent + extras: form Review yang sama dengan "Manual", hanya sudah terisi.
        startActivity(ReviewActivity.intentForQuick(this, entry.title, entry.amount, entry.date.toEpochDay(), category))
        currentFocus?.let {
            (getSystemService(INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager)
                .hideSoftInputFromWindow(it.windowToken, 0)
        }
    }

    private fun openReport() {
        // Explicit intent + extra bulan: Laporan menampilkan bulan yang sedang dilihat di Home.
        startActivity(
            Intent(this, ReportActivity::class.java).putExtra(ReportActivity.EXTRA_MONTH, viewModel.month.value.toString())
        )
    }

    private fun deleteWithUndo(position: Int) {
        if (position == androidx.recyclerview.widget.RecyclerView.NO_POSITION) return
        val expense = adapter.expenseAt(position)
        viewModel.delete(expense)
        Snackbar.make(binding.root, getString(R.string.msg_deleted, expense.storeName), Snackbar.LENGTH_LONG)
            .setAnchorView(binding.bottomBar)
            .setAction(R.string.action_undo) { viewModel.restore(expense) }
            .show()
    }

    companion object {
        const val EXTRA_SAVED = "extra_saved"
        const val EXTRA_SAVED_EPOCH_DAY = "extra_saved_epoch_day"
    }
}
