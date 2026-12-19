package com.example.strukpintar.parser

/**
 * Kategori pengeluaran. Kotlin murni (tanpa dependensi Android) supaya mudah diuji.
 * Yang disimpan di database adalah [name]; [label] dan [color] (ARGB) hanya untuk ditampilkan.
 */
enum class Category(val label: String, val color: Int) {
    MAKANAN("Makanan & Minuman", 0xFFE65100.toInt()),
    BELANJA("Belanja", 0xFF1565C0.toInt()),
    TRANSPORTASI("Transportasi", 0xFF6A1B9A.toInt()),
    KESEHATAN("Kesehatan", 0xFFC62828.toInt()),
    TAGIHAN("Tagihan", 0xFF00838F.toInt()),
    HIBURAN("Hiburan", 0xFFAD1457.toInt()),
    LAINNYA("Lainnya", 0xFF546E7A.toInt());

    companion object {
        /** Aman terhadap nilai yang tidak dikenal: jatuh ke [LAINNYA]. */
        fun fromName(name: String?): Category =
            entries.firstOrNull { it.name == name } ?: LAINNYA

        fun fromLabel(label: String?): Category? =
            entries.firstOrNull { it.label == label }
    }
}
