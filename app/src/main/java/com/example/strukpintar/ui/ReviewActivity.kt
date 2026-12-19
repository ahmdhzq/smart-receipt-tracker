package com.example.strukpintar.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.BitmapFactory
import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.MenuItem
import android.view.View
import android.view.WindowManager
import android.widget.ArrayAdapter
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.strukpintar.R
import com.example.strukpintar.data.Expense
import com.example.strukpintar.data.ExpenseItem
import com.example.strukpintar.databinding.ActivityReviewBinding
import com.example.strukpintar.databinding.DialogItemBinding
import com.example.strukpintar.databinding.ItemEditRowBinding
import com.example.strukpintar.parser.Category
import com.example.strukpintar.parser.ParsedItem
import com.example.strukpintar.util.DateUtils
import com.example.strukpintar.util.Quantity
import com.example.strukpintar.util.Rupiah
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * Form transaksi. Tiga cara membukanya:
 *  - "Tambah Manual": tanpa extras, semua kolom kosong (tanggal = hari ini).
 *  - Hasil OCR: dari ScanActivity dengan extras (toko, total, tanggal, kategori, daftar item).
 *  - "Ubah": dari DetailActivity dengan EXTRA_EXPENSE_ID; data dimuat dari database.
 */
class ReviewActivity : AppCompatActivity() {

    private lateinit var binding: ActivityReviewBinding
    private val viewModel: ReviewViewModel by viewModels()
    private var selectedDate: LocalDate = LocalDate.now()
    private var editId: Long = NOT_FOUND

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        binding = ActivityReviewBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.applySystemBarPadding()
        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        editId = intent.getLongExtra(EXTRA_EXPENSE_ID, NOT_FOUND)
        val fromScan = intent.getBooleanExtra(EXTRA_FROM_SCAN, false)
        supportActionBar?.setTitle(
            when {
                editId != NOT_FOUND -> R.string.title_review_edit
                fromScan -> R.string.title_review_scan
                else -> R.string.title_review_manual
            }
        )

        setupCategoryDropdown()

        if (savedInstanceState == null) {
            if (editId != NOT_FOUND) loadForEdit() else prefillFromIntent(fromScan)
        } else {
            selectedDate = LocalDate.ofEpochDay(savedInstanceState.getLong(STATE_DATE, selectedDate.toEpochDay()))
            binding.tvNotice.visibility =
                if (savedInstanceState.getBoolean(STATE_NOTICE_SHOWN)) View.VISIBLE else View.GONE
            binding.tvNotice.text = savedInstanceState.getString(STATE_NOTICE_TEXT)
        }
        showDate()
        renderRows()
        setupReceiptPreview()

        binding.etDate.setOnClickListener { pickDate() }
        binding.tilDate.setEndIconOnClickListener { pickDate() }
        binding.btnSave.setOnClickListener { save() }
        binding.btnCancel.setOnClickListener { finish() }
        binding.btnAddItem.setOnClickListener { showItemDialog(null) }
        binding.btnUseItemsTotal.setOnClickListener {
            binding.etTotal.setText(itemsSum().toString())
        }
        binding.etTotal.addTextChangedListener(simpleWatcher {
            if (it.isNotBlank()) binding.tilTotal.helperText = null
            updateSummary()
        })
        binding.etStore.addTextChangedListener(simpleWatcher { if (it.isNotBlank()) binding.tilStore.helperText = null })

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.saved.collect { goHome() }
            }
        }
    }

    /** Dipanggil ulang setelah rotasi: teks yang dipulihkan bisa menyaring daftar sehingga hanya 1 pilihan tampil. */
    private fun setupCategoryDropdown() {
        val current = binding.etCategory.text?.toString().orEmpty()
        val labels = Category.entries.map { it.label }
        binding.etCategory.setAdapter(ArrayAdapter(this, android.R.layout.simple_list_item_1, labels))
        binding.etCategory.setText(current, false)
    }

    override fun onRestoreInstanceState(savedInstanceState: Bundle) {
        super.onRestoreInstanceState(savedInstanceState)
        setupCategoryDropdown()
    }

    // ---------------------------------------------------------------- prefill

    private fun prefillFromIntent(fromScan: Boolean) {
        val store = intent.getStringExtra(EXTRA_STORE)
        val total = intent.getLongExtra(EXTRA_TOTAL, NOT_FOUND)
        val epochDay = intent.getLongExtra(EXTRA_DATE_EPOCH_DAY, NOT_FOUND)
        val category = Category.fromName(intent.getStringExtra(EXTRA_CATEGORY))

        binding.etStore.setText(store.orEmpty())
        if (total > 0) binding.etTotal.setText(total.toString())
        if (epochDay != NOT_FOUND) selectedDate = LocalDate.ofEpochDay(epochDay)
        binding.etCategory.setText(category.label, false)

        if (!viewModel.draftsInitialised) {
            val names = intent.getStringArrayExtra(EXTRA_ITEM_NAMES) ?: emptyArray()
            val qtys = intent.getDoubleArrayExtra(EXTRA_ITEM_QTYS) ?: DoubleArray(0)
            val amounts = intent.getLongArrayExtra(EXTRA_ITEM_AMOUNTS) ?: LongArray(0)
            for (i in names.indices) {
                viewModel.drafts.add(ItemDraft(names[i], Quantity.format(qtys[i]), amounts[i].toString()))
            }
            viewModel.draftsInitialised = true
        }

        if (fromScan) {
            val missing = buildList {
                if (store.isNullOrBlank()) add(getString(R.string.field_store))
                if (total <= 0) add(getString(R.string.field_total))
                if (epochDay == NOT_FOUND) add(getString(R.string.field_date))
            }
            var notice = when {
                total <= 0 -> getString(R.string.notice_total_missing)
                missing.isNotEmpty() -> getString(R.string.notice_some_missing, missing.joinToString(", "))
                else -> getString(R.string.notice_check_result)
            }
            notice += " " + if (viewModel.drafts.isEmpty()) getString(R.string.notice_no_items)
            else getString(R.string.notice_items_found, viewModel.drafts.size)
            binding.tvNotice.text = notice
            binding.tvNotice.visibility = View.VISIBLE
            // Tandai field yang kosong langsung di tempatnya, bukan hanya di paragraf pemberitahuan.
            if (store.isNullOrBlank()) markUnread(binding.tilStore)
            if (total <= 0) markUnread(binding.tilTotal)
            if (epochDay == NOT_FOUND) markUnread(binding.tilDate)
        } else if (intent.getBooleanExtra(EXTRA_FROM_QUICK, false)) {
            binding.tvNotice.setText(R.string.quick_notice)
            binding.tvNotice.visibility = View.VISIBLE
            if (store.isNullOrBlank()) markUnread(binding.tilStore)
        }
    }

    private fun markUnread(layout: com.google.android.material.textfield.TextInputLayout) {
        layout.helperText = getString(R.string.helper_unread)
        layout.setHelperTextColor(ColorStateList.valueOf(getColor(R.color.notice_text)))
    }

    // ----------------------------------------------------------- foto struk

    /** Menampilkan thumbnail foto struk (hanya bila datang dari hasil pindai). Ketuk = buka penampil gambar. */
    private fun setupReceiptPreview() {
        val file = intent.getStringExtra(EXTRA_PREVIEW_PATH)?.let { File(it) }?.takeIf { it.exists() } ?: return
        binding.cardReceipt.visibility = View.VISIBLE
        binding.cardReceipt.setOnClickListener {
            // Implicit intent #5: ACTION_VIEW gambar lewat FileProvider; aplikasi Foto menyediakan pinch-zoom.
            val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
            try {
                startActivity(
                    Intent(Intent.ACTION_VIEW)
                        .setDataAndType(uri, "image/jpeg")
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                )
            } catch (_: ActivityNotFoundException) {
                Snackbar.make(binding.root, R.string.error_no_viewer, Snackbar.LENGTH_SHORT).show()
            }
        }
        lifecycleScope.launch {
            val thumb = withContext(Dispatchers.IO) {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.path, bounds)
                var sample = 1
                while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 256) sample *= 2
                BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
            }
            binding.ivReceipt.setImageBitmap(thumb)
        }
    }

    private fun loadForEdit() {
        lifecycleScope.launch {
            val loaded = viewModel.load(editId)
            if (loaded == null) {
                finish()
                return@launch
            }
            val (expense, items) = loaded
            binding.etStore.setText(expense.storeName)
            binding.etTotal.setText(expense.amount.toString())
            selectedDate = DateUtils.fromMillis(expense.dateMillis)
            binding.etCategory.setText(Category.fromName(expense.category).label, false)
            if (!viewModel.draftsInitialised) {
                items.forEach {
                    viewModel.drafts.add(ItemDraft(it.name, Quantity.format(it.quantity), it.amount.toString()))
                }
                viewModel.draftsInitialised = true
            }
            showDate()
            renderRows()
        }
    }

    // ------------------------------------------------------------- item rows

    /** Menampilkan daftar item ringkas dari ViewModel. Ketuk baris = ubah (dialog), ikon sampah = hapus. */
    private fun renderRows() {
        binding.itemsContainer.removeAllViews()
        viewModel.drafts.forEach { draft ->
            val row = ItemEditRowBinding.inflate(layoutInflater, binding.itemsContainer, false)
            val amount = draft.amount.toLongOrNull() ?: 0L
            val qty = Quantity.parse(draft.quantity) ?: 1.0
            row.tvName.text = draft.name
            row.tvQty.text = if (amount < 0) getString(R.string.item_discount_label)
            else "${Quantity.format(qty)} × ${Rupiah.format(Math.round(amount / qty))}"
            row.tvAmount.text = Rupiah.format(amount)
            row.root.setOnClickListener { showItemDialog(draft) }
            row.btnRemoveItem.setOnClickListener {
                viewModel.drafts.remove(draft)
                renderRows()
            }
            binding.itemsContainer.addView(row.root)
        }
        binding.cardItems.visibility = if (viewModel.drafts.isEmpty()) View.GONE else View.VISIBLE
        updateSummary()
    }

    /** Dialog tambah (draft = null) atau ubah item. Dialog tetap terbuka bila isiannya belum valid. */
    private fun showItemDialog(draft: ItemDraft?) {
        val form = DialogItemBinding.inflate(layoutInflater)
        if (draft != null) {
            form.etItemName.setText(draft.name)
            form.etItemQty.setText(draft.quantity)
            form.etItemAmount.setText(draft.amount)
        } else {
            form.etItemQty.setText("1")
        }
        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(if (draft == null) R.string.action_add_item else R.string.title_edit_item)
            .setView(form.root)
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton(R.string.action_save, null) // diisi di bawah agar tidak otomatis menutup
            .create()
        dialog.setOnShowListener {
            form.etItemName.requestFocus()
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val name = form.etItemName.text?.toString()?.trim().orEmpty()
                val qty = Quantity.parse(form.etItemQty.text?.toString().orEmpty())
                val amount = form.etItemAmount.text?.toString()?.trim()?.toLongOrNull()
                form.tilItemName.error = if (name.isEmpty()) getString(R.string.error_item_name) else null
                form.tilItemQty.error = if (qty == null) getString(R.string.error_item_qty) else null
                form.tilItemAmount.error = if (amount == null || amount == 0L) getString(R.string.error_item_amount) else null
                if (name.isEmpty() || qty == null || amount == null || amount == 0L) return@setOnClickListener

                if (draft == null) {
                    viewModel.drafts.add(ItemDraft(name, Quantity.format(qty), amount.toString()))
                } else {
                    draft.name = name
                    draft.quantity = Quantity.format(qty)
                    draft.amount = amount.toString()
                }
                renderRows()
                dialog.dismiss()
            }
        }
        dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE)
        dialog.show()
    }

    private fun itemsSum(): Long = viewModel.drafts.sumOf { it.amount.toLongOrNull() ?: 0L }

    /** Membandingkan jumlah item dengan total: selisih biasanya tanda salah baca OCR. */
    private fun updateSummary() {
        val filled = viewModel.drafts.filter { it.amount.isNotBlank() }
        if (filled.isEmpty()) {
            binding.tvItemsSummary.visibility = View.GONE
            binding.btnUseItemsTotal.visibility = View.GONE
            return
        }
        val sum = itemsSum()
        val total = binding.etTotal.text?.toString()?.trim()?.toLongOrNull()
        binding.tvItemsSummary.visibility = View.VISIBLE
        when {
            total != null && total == sum -> {
                binding.tvItemsSummary.setBackgroundResource(R.drawable.bg_ok)
                binding.tvItemsSummary.text = getString(R.string.items_match, Rupiah.format(sum))
                binding.btnUseItemsTotal.visibility = View.GONE
            }
            total == null -> {
                binding.tvItemsSummary.setBackgroundResource(R.drawable.bg_notice)
                binding.tvItemsSummary.text = getString(R.string.items_sum_only, Rupiah.format(sum))
                binding.btnUseItemsTotal.visibility = View.VISIBLE
            }
            else -> {
                binding.tvItemsSummary.setBackgroundResource(R.drawable.bg_notice)
                binding.tvItemsSummary.text = getString(
                    R.string.items_mismatch, Rupiah.format(sum), Rupiah.format(total), Rupiah.format(Math.abs(total - sum))
                )
                binding.btnUseItemsTotal.visibility = View.VISIBLE
            }
        }
    }

    private fun simpleWatcher(onChange: (String) -> Unit) = object : TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
        override fun afterTextChanged(s: Editable?) = onChange(s?.toString().orEmpty())
    }

    // ------------------------------------------------------------------ misc

    private fun showDate() {
        binding.etDate.setText(DateUtils.formatDay(selectedDate))
    }

    private fun pickDate() {
        // MaterialDatePicker bekerja dalam UTC, jadi konversi dari/ke LocalDate lewat UTC.
        val picker = MaterialDatePicker.Builder.datePicker()
            .setTitleText(R.string.field_date)
            .setSelection(selectedDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
            .build()
        picker.addOnPositiveButtonClickListener { millis ->
            selectedDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
            showDate()
            binding.tilDate.error = null
            binding.tilDate.helperText = null
        }
        picker.show(supportFragmentManager, "date_picker")
    }

    /** Setelah tersimpan, kembali ke Home dan buang Scan/Review/Detail dari back stack. */
    private fun goHome() {
        startActivity(
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(MainActivity.EXTRA_SAVED, true)
                .putExtra(MainActivity.EXTRA_SAVED_EPOCH_DAY, selectedDate.toEpochDay())
        )
        finish()
    }

    private fun save() {
        val store = binding.etStore.text?.toString()?.trim().orEmpty()
        val totalText = binding.etTotal.text?.toString()?.trim().orEmpty()
        val total = totalText.toLongOrNull()
        val category = Category.fromLabel(binding.etCategory.text?.toString())

        binding.tilStore.error = if (store.isEmpty()) getString(R.string.error_store_empty) else null
        binding.tilTotal.error = when {
            totalText.isEmpty() -> getString(R.string.error_total_empty)
            total == null || total <= 0L -> getString(R.string.error_total_invalid)
            else -> null
        }
        binding.tilCategory.error = if (category == null) getString(R.string.error_category_empty) else null

        // Item sudah divalidasi saat dialog disimpan; di sini tinggal diubah ke entitas database.
        val items = viewModel.drafts.mapNotNull { d ->
            val amount = d.amount.toLongOrNull()
            val qty = Quantity.parse(d.quantity)
            if (d.name.isBlank() || amount == null || qty == null) null
            else ExpenseItem(expenseId = 0, name = d.name.trim(), quantity = qty, amount = amount)
        }

        if (store.isEmpty() || total == null || total <= 0L || category == null) return

        val original = viewModel.original
        viewModel.save(
            Expense(
                id = if (editId != NOT_FOUND) editId else 0,
                storeName = store,
                amount = total,
                dateMillis = DateUtils.toMillis(selectedDate),
                category = category.name,
                createdAt = original?.createdAt ?: System.currentTimeMillis()
            ),
            items
        )
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putLong(STATE_DATE, selectedDate.toEpochDay())
        outState.putBoolean(STATE_NOTICE_SHOWN, binding.tvNotice.isVisible)
        outState.putString(STATE_NOTICE_TEXT, binding.tvNotice.text?.toString())
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) {
            finish()
            return true
        }
        return super.onOptionsItemSelected(item)
    }

    companion object {
        const val EXTRA_FROM_SCAN = "extra_from_scan"
        const val EXTRA_FROM_QUICK = "extra_from_quick"
        const val EXTRA_STORE = "extra_store"
        const val EXTRA_TOTAL = "extra_total"
        const val EXTRA_DATE_EPOCH_DAY = "extra_date_epoch_day"
        const val EXTRA_CATEGORY = "extra_category"
        const val EXTRA_ITEM_NAMES = "extra_item_names"
        const val EXTRA_ITEM_QTYS = "extra_item_qtys"
        const val EXTRA_ITEM_AMOUNTS = "extra_item_amounts"
        const val EXTRA_EXPENSE_ID = "extra_expense_id"
        const val EXTRA_PREVIEW_PATH = "extra_preview_path"
        const val NOT_FOUND = -1L

        private const val STATE_DATE = "state_date"
        private const val STATE_NOTICE_SHOWN = "state_notice_shown"
        private const val STATE_NOTICE_TEXT = "state_notice_text"

        /** Explicit intent dari ScanActivity berisi hasil OCR. Nilai NOT_FOUND / null = tidak terbaca. */
        fun intentForScan(
            context: Context,
            store: String?,
            total: Long?,
            dateEpochDay: Long?,
            category: Category,
            items: List<ParsedItem>,
            previewPath: String? = null
        ): Intent = Intent(context, ReviewActivity::class.java)
            .putExtra(EXTRA_FROM_SCAN, true)
            .putExtra(EXTRA_STORE, store)
            .putExtra(EXTRA_TOTAL, total ?: NOT_FOUND)
            .putExtra(EXTRA_DATE_EPOCH_DAY, dateEpochDay ?: NOT_FOUND)
            .putExtra(EXTRA_CATEGORY, category.name)
            .putExtra(EXTRA_ITEM_NAMES, items.map { it.name }.toTypedArray())
            .putExtra(EXTRA_ITEM_QTYS, items.map { it.quantity }.toDoubleArray())
            .putExtra(EXTRA_ITEM_AMOUNTS, items.map { it.amount }.toLongArray())
            .putExtra(EXTRA_PREVIEW_PATH, previewPath)

        /** Explicit intent dari DetailActivity: ubah transaksi yang sudah tersimpan. */
        /** Form manual yang sudah terisi dari catatan cepat di Home. */
        fun intentForQuick(context: Context, title: String?, total: Long?, dateEpochDay: Long, category: Category): Intent =
            Intent(context, ReviewActivity::class.java)
                .putExtra(EXTRA_FROM_QUICK, true)
                .putExtra(EXTRA_STORE, title)
                .putExtra(EXTRA_TOTAL, total ?: NOT_FOUND)
                .putExtra(EXTRA_DATE_EPOCH_DAY, dateEpochDay)
                .putExtra(EXTRA_CATEGORY, category.name)

        fun intentForEdit(context: Context, expenseId: Long): Intent =
            Intent(context, ReviewActivity::class.java).putExtra(EXTRA_EXPENSE_ID, expenseId)
    }
}
