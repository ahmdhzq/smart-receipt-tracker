package com.example.strukpintar.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Intent
import android.util.Log
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import com.example.strukpintar.R
import com.example.strukpintar.data.AppDatabase
import com.example.strukpintar.data.ExpenseRepository
import com.example.strukpintar.util.CsvExporter
import com.example.strukpintar.util.DateUtils
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.YearMonth

/**
 * Ekspor transaksi ke file CSV lalu bagikan lewat implicit intent ACTION_SEND (tipe text/csv)
 * dengan Uri dari FileProvider. Dipakai oleh Home dan Laporan.
 */
object CsvExportHelper {
    private const val TAG = "StrukPintar/CSV"

    /** Dialog pilihan rentang: bulan yang sedang dilihat, atau semua transaksi. */
    fun choose(activity: AppCompatActivity, month: YearMonth) {
        val options = arrayOf(
            activity.getString(R.string.export_month, DateUtils.formatMonth(month)),
            activity.getString(R.string.export_all)
        )
        MaterialAlertDialogBuilder(activity)
            .setTitle(R.string.export_title)
            .setItems(options) { _, which -> export(activity, if (which == 0) month else null) }
            .setNegativeButton(R.string.action_cancel, null)
            .show()
    }

    /** [month] = null berarti semua transaksi. */
    fun export(activity: AppCompatActivity, month: YearMonth?) {
        activity.lifecycleScope.launch {
            val root = activity.findViewById<View>(android.R.id.content)
            try {
                val repo = ExpenseRepository(AppDatabase.get(activity).expenseDao())
                val range = month?.let { DateUtils.monthRange(it) } ?: (Long.MIN_VALUE to Long.MAX_VALUE)
                val rows = repo.exportRows(range.first, range.second)
                if (rows.isEmpty()) {
                    Snackbar.make(root, R.string.export_empty, Snackbar.LENGTH_LONG).show()
                    return@launch
                }
                val file = withContext(Dispatchers.IO) {
                    val dir = File(activity.cacheDir, "exports").apply { mkdirs() }
                    dir.listFiles()?.forEach { it.delete() } // file lama dibuang agar cache tidak menumpuk
                    File(dir, "StrukPintar_${month?.toString() ?: "semua"}.csv").apply {
                        writeText(CsvExporter.BOM + CsvExporter.build(rows), Charsets.UTF_8)
                    }
                }
                Log.d(TAG, "CSV dibuat: ${file.name}, ${rows.size} transaksi, ${file.length()} byte")

                val uri = FileProvider.getUriForFile(activity, "${activity.packageName}.fileprovider", file)
                val label = month?.let { DateUtils.formatMonth(it) } ?: activity.getString(R.string.export_all)
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/csv"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, activity.getString(R.string.export_subject, label))
                    clipData = ClipData.newRawUri(file.name, uri) // izin baca ikut diteruskan lewat chooser
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                activity.startActivity(Intent.createChooser(send, activity.getString(R.string.export_chooser)))
            } catch (e: ActivityNotFoundException) {
                Snackbar.make(root, R.string.export_failed, Snackbar.LENGTH_LONG).show()
            } catch (e: Exception) {
                Log.e(TAG, "Gagal ekspor CSV", e)
                Snackbar.make(root, R.string.export_failed, Snackbar.LENGTH_LONG).show()
            }
        }
    }
}
