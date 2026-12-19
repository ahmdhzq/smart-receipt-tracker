package com.example.strukpintar.parser

/** Satu baris teks hasil OCR beserta posisinya di gambar (piksel). Kotlin murni agar bisa diuji. */
data class OcrLine(
    val text: String,
    val centerX: Float,
    val centerY: Float,
    val left: Float,
    val height: Float,
    /** Kemiringan baris (dy/dx) dari sisi atasnya; 0 bila tidak diketahui. */
    val slope: Float = 0f
)

/**
 * ML Kit sering membaca struk per KOLOM: label ("TOTAL :Rp") dan angkanya ("37.000") keluar di
 * kelompok berbeda sehingga tidak berdekatan di teks. Kelas ini menyusun ulang teks per BARIS VISUAL:
 * baris-baris dengan posisi vertikal yang sama digabung (urut kiri ke kanan), sehingga
 * "TOTAL :Rp" + "37.000" kembali menjadi "TOTAL :Rp 37.000".
 */
object RowGrouper {

    fun toText(lines: List<OcrLine>): String {
        val usable = lines.filter { it.text.isNotBlank() }
        if (usable.isEmpty()) return ""

        // Koreksi foto yang miring: geser sumbu-y tiap baris menurut kemiringan umum (median).
        val slopes = usable.map { it.slope }.filter { it != 0f }.sorted()
        val slope = if (slopes.isEmpty()) 0f else slopes[slopes.size / 2].coerceIn(-0.3f, 0.3f)
        fun adjustedY(l: OcrLine) = l.centerY - slope * l.centerX

        val sorted = usable.sortedBy { adjustedY(it) }
        val rows = mutableListOf<MutableList<OcrLine>>()
        var rowCenter = 0f
        var rowHeight = 0f
        for (line in sorted) {
            val y = adjustedY(line)
            val current = rows.lastOrNull()
            // Satu baris visual jika pusatnya berbeda kurang dari setengah tinggi huruf.
            if (current != null && Math.abs(y - rowCenter) <= 0.5f * ((line.height + rowHeight) / 2f)) {
                current.add(line)
                rowCenter = current.map { adjustedY(it) }.average().toFloat()
                rowHeight = current.map { it.height }.average().toFloat()
            } else {
                rows.add(mutableListOf(line))
                rowCenter = y
                rowHeight = line.height
            }
        }
        return rows.joinToString("\n") { row ->
            row.sortedBy { it.left }.joinToString(" ") { it.text.trim() }
        }
    }
}
