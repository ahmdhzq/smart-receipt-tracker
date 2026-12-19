package com.example.strukpintar.parser

/** Satu baris belanjaan: [amount] adalah jumlah harga baris itu (qty x harga satuan). */
data class ParsedItem(
    val name: String,
    val quantity: Double,
    val amount: Long
)

/**
 * Mengambil daftar item belanja dari teks struk (sudah per baris visual, lihat [RowGrouper]).
 * Dua format yang didukung:
 *  1) Dua baris:   "FINNA ULEG SAMBAL"  lalu  "1,00 X @14.500 : 14.500"
 *  2) Satu baris:  "AQUA 600ML 2 7.000"  /  "Nasi Goreng 2 x 18.000 36.000"  /  "ROTI TAWAR 16.500"
 * Hanya baris SEBELUM baris total/subtotal/tunai yang dianggap item.
 */
object ItemParser {

    private val STOP = Regex(
        "sub\\s*-?\\s*total|\\btotal\\b|grand|tunai|cash|kembali|change|\\bppn\\b|pajak|service|" +
            "\\bdebit\\b|\\bkredit\\b|\\bbayar\\b|jumlah|harga\\s*jual|\\bdisc\\b|diskon|potongan"
    )

    private val HEADER = Regex(
        "^(struk|nota|receipt|invoice|kasir|cashier|kassa|trans|jln|tanggal|tgl|date|no[.:\\s]|npwp|telp|" +
            "tel[.:\\s]|phone|hp[.:\\s]|cp[.:\\s]|jl[.\\s]|jalan|alamat|www|http|terima kasih|thank|" +
            "selamat|welcome|bisa|delivery)",
        RegexOption.IGNORE_CASE
    )

    // "1,00 X @14.500 : 14.500"  (qty x harga satuan [: subtotal])
    private val QTY_LINE = Regex(
        "^(\\d+(?:[.,]\\d+)?)\\s*[xX×*]\\s*@?\\s*([\\d.,]+)" +
            "(?:\\s*[:=]\\s*(?:Rp\\.?\\s*)?([\\d.,]+))?\\s*[:=]?\\s*$"
    )

    // Alamat: "NO. 44 RT. 001 RW. 004", "BLOK C 12", "KEL. 3" - bukan item belanja.
    private val ADDRESS = Regex("\\b(rt|rw|no|kel|kec|kav|blok)\\.?\\s*\\d", RegexOption.IGNORE_CASE)

    // Baris potongan: "VC NUTRIJEL ... : (2,000)" atau "DISC -1.000".
    private val DISCOUNT = Regex("^(.*?)\\s*:?\\s*(?:\\(\\s*([\\d.,]+)\\s*\\)|(?<![\\d])-\\s*([\\d.,]+))\\s*$")
    private val NOT_DISCOUNT_LABEL = Regex("tunai|cash|kembali|change|ppn|pajak|dpp|total|bayar|hemat|npwp|telp|\\bhp\\b")

    private val NUMERIC = Regex("^\\d[\\d.,]*$")
    private val X_TOKEN = Regex("^[xX×*]$")

    fun parse(rawLines: List<String>, log: (String) -> Unit = {}): List<ParsedItem> {
        // Nomor HP dibuang lebih dulu supaya tidak terbaca sebagai harga.
        val lines = rawLines.map { ReceiptParser.stripPhoneNumbers(it) }
        val end = lines.indexOfFirst { STOP.containsMatchIn(it.lowercase()) }.let { if (it < 0) lines.size else it }
        val region = lines.subList(0, end)
        val items = mutableListOf<ParsedItem>()
        val consumed = mutableSetOf<Int>()

        for ((i, line) in region.withIndex()) {
            if (i in consumed) continue

            val qm = QTY_LINE.matchEntire(line)
            if (qm != null) {
                val nameLine = region.getOrNull(i - 1)?.takeIf { (i - 1) !in consumed && isNameLine(it) }
                val qty = qm.groupValues[1].replace(',', '.').toDoubleOrNull()
                val unit = ReceiptParser.parseAmount(qm.groupValues[2])
                if (nameLine != null && qty != null && qty > 0 && unit != null && unit >= MIN_AMOUNT) {
                    val sub = qm.groupValues[3].takeIf { it.isNotEmpty() }?.let { ReceiptParser.parseAmount(it) }
                        ?: Math.round(qty * unit)
                    items += ParsedItem(pretty(nameLine), qty, sub)
                    consumed += (i - 1)
                    consumed += i
                    log("item (2 baris): ${items.last()}")
                }
                continue
            }

            parseSingleLine(line)?.let {
                items += it
                consumed += i
                log("item (1 baris): $it")
            }
        }
        items += parseDiscounts(lines, end, log)
        log("item: ${items.size} item terbaca")
        return items
    }

    /** Potongan harga yang tercetak setelah daftar item (sebelum TOTAL), disimpan sebagai item bernilai negatif. */
    private fun parseDiscounts(lines: List<String>, from: Int, log: (String) -> Unit): List<ParsedItem> {
        if (from >= lines.size) return emptyList()
        val totalIdx = lines.indexOfFirst {
            val l = it.lowercase()
            Regex("\\btotal\\b").containsMatchIn(l) && !Regex("sub\\s*-?\\s*total").containsMatchIn(l)
        }
        // Potongan hanya ada di ANTARA baris pertama bagian bawah (mis. "Harga Jual") dan baris TOTAL.
        val to = when {
            totalIdx > from -> totalIdx
            totalIdx == from -> from
            else -> minOf(lines.size, from + 6)
        }
        val result = mutableListOf<ParsedItem>()
        for (line in lines.subList(from, to)) {
            val m = DISCOUNT.matchEntire(line) ?: continue
            val label = m.groupValues[1].trim()
            if (NOT_DISCOUNT_LABEL.containsMatchIn(label.lowercase())) continue
            val value = ReceiptParser.parseAmount(m.groupValues[2].ifEmpty { m.groupValues[3] }) ?: continue
            if (value < MIN_AMOUNT || value > MAX_AMOUNT) continue
            val name = if (letters(label) >= 2) "Potongan ${pretty(label)}" else "Potongan harga"
            result += ParsedItem(name, 1.0, -value)
            log("item (potongan): ${result.last()}")
        }
        return result
    }

    private fun isNameLine(line: String): Boolean =
        letters(line) >= 3 && !HEADER.containsMatchIn(line) && !ADDRESS.containsMatchIn(line) && !STOP.containsMatchIn(line.lowercase()) &&
            QTY_LINE.matchEntire(line) == null

    private fun letters(s: String) = s.count { it.isLetter() }

    private fun parseSingleLine(line: String): ParsedItem? {
        if (HEADER.containsMatchIn(line) || ADDRESS.containsMatchIn(line)) return null
        val raw = line.replace(Regex("[:@]|\\bRp\\.?", RegexOption.IGNORE_CASE), " ")
            .trim().split(Regex("\\s+"))
        if (raw.size < 2) return null

        fun amountOf(token: String): Long? =
            if (NUMERIC.matches(token)) ReceiptParser.parseAmount(token)?.takeIf { it in MIN_AMOUNT..MAX_AMOUNT } else null
        fun smallInt(token: String): Int? = token.takeIf { it.matches(Regex("^\\d{1,3}$")) }?.toInt()?.takeIf { it > 0 }

        val sub = amountOf(raw.last()) ?: return null
        var quantity = 1.0
        var amount = sub
        var nameTokens: List<String>

        val n = raw.size
        if (n >= 4 && X_TOKEN.matches(raw[n - 2]) && smallInt(raw[n - 3]) != null) {
            // "AQUA 2 x 3.500" : qty x harga satuan, tanpa subtotal
            quantity = smallInt(raw[n - 3])!!.toDouble()
            amount = Math.round(quantity * sub)
            nameTokens = raw.subList(0, n - 3)
        } else {
            val tokens = raw.filterNot { X_TOKEN.matches(it) }
            val m = tokens.size
            val unit = if (m >= 4) amountOf(tokens[m - 2]) else null
            val qty3 = if (m >= 4) smallInt(tokens[m - 3]) else null
            val qty2 = if (m >= 3) smallInt(tokens[m - 2]) else null
            nameTokens = when {
                unit != null && qty3 != null && qty3 * unit == sub -> { // "Nasi 2 x 18.000 36.000"
                    quantity = qty3.toDouble(); tokens.subList(0, m - 3)
                }
                qty2 != null && qty2 < 100 -> { // "AQUA 600ML 2 7.000"
                    quantity = qty2.toDouble(); tokens.subList(0, m - 2)
                }
                else -> tokens.subList(0, m - 1)
            }
        }

        val name = nameTokens.joinToString(" ")
        if (letters(name) < 3 || name.length > 60) return null
        return ParsedItem(pretty(name), quantity, amount)
    }

    private const val MIN_AMOUNT = 100L
    // Harga satu item di struk belanja tidak mungkin sebesar nomor telepon / NPWP yang salah terbaca.
    private const val MAX_AMOUNT = 20_000_000L

    private fun pretty(name: String): String {
        val trimmed = name.trim(' ', '*', '-', '=', '_', '.', ':', '#', '`', '\'').replace(Regex("\\s+"), " ")
        if (trimmed != trimmed.uppercase()) return trimmed
        // "ROTI TAWAR" -> "Roti Tawar"; kata pendek (<=3 huruf) dibiarkan kapital.
        return trimmed.split(' ').joinToString(" ") { w ->
            if (w.length <= 3) w else w.lowercase().replaceFirstChar { it.uppercase() }
        }
    }
}
