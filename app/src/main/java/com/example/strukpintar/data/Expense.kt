package com.example.strukpintar.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** Satu baris transaksi pengeluaran. */
@Entity(tableName = "expenses")
data class Expense(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val storeName: String,
    /** Total dalam Rupiah (bilangan bulat). */
    val amount: Long,
    /** Awal hari tanggal transaksi, epoch millis. */
    val dateMillis: Long,
    /** Nama enum [com.example.strukpintar.parser.Category]. */
    val category: String,
    val createdAt: Long = System.currentTimeMillis()
)

/** Satu item belanja milik sebuah transaksi. Ikut terhapus bila transaksinya dihapus (CASCADE). */
@Entity(
    tableName = "expense_items",
    foreignKeys = [
        ForeignKey(
            entity = Expense::class,
            parentColumns = ["id"],
            childColumns = ["expenseId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("expenseId")]
)
data class ExpenseItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val expenseId: Long,
    val name: String,
    val quantity: Double,
    /** Jumlah harga baris ini (qty x harga satuan), Rupiah. */
    val amount: Long
)

/** Hasil agregasi total per kategori. */
data class CategoryTotal(
    val category: String,
    val total: Long
)

/** Jumlah item per transaksi, untuk label "4 item" di daftar. */
data class ItemCount(
    val expenseId: Long,
    val count: Int
)
