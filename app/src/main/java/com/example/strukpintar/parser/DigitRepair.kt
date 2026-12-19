package com.example.strukpintar.parser

/**
 * Memperbaiki salah baca OCR yang paling umum pada angka struk thermal: huruf yang mirip digit
 * ("75.4OO" -> "75.400", "l2.500" -> "12.500", "2O26" pada tanggal -> "2026").
 *
 * Sengaja SEMPIT: hanya token berbentuk nominal ribuan ("12.500") atau tanggal bertitik/garis miring yang diubah,
 * sehingga kata biasa ("SOS", "Pop Mie 75G", "1.5l") tidak ikut berubah.
 */
internal object DigitRepair {

    private const val LOOKALIKE = "[\\dOoIl|SBZ]"

    // Nominal ribuan: 1-3 karakter, lalu satu atau lebih kelompok ".ddd" / ",ddd". Boleh menempel pada "Rp".
    private val AMOUNT = Regex(
        "(?:(?<![\\p{L}\\d.,])|(?<=[Rr][Pp])|(?<=[Rr][Pp]\\.))" +
            "($LOOKALIKE{1,3}(?:[.,]$LOOKALIKE{3})+)(?![\\p{L}\\d])"
    )

    // Tanggal dd/mm/yyyy, dd-mm-yyyy, dd.mm.yyyy; hanya O/o yang dianggap angka 0.
    private val DATE = Regex("(?<![\\p{L}\\d])([\\dOo]{1,4}[/.-][\\dOo]{1,2}[/.-][\\dOo]{2,4})(?![\\p{L}\\d])")

    fun fix(line: String): String = fixDates(fixAmounts(line))

    private fun fixAmounts(line: String): String = AMOUNT.replace(line) { m ->
        val token = m.groupValues[1]
        // Tanpa satu pun digit asli sebagai pegangan (mis. "Bloo.Zoo") bukan nominal: biarkan.
        if (token.any { it.isDigit() }) token.map(::toDigit).joinToString("") else token
    }

    private fun fixDates(line: String): String = DATE.replace(line) { m ->
        val token = m.groupValues[1]
        if (token.count { it.isDigit() } >= 3) m.value.replace(token, token.replace('O', '0').replace('o', '0')) else m.value
    }

    private fun toDigit(c: Char): Char = when (c) {
        'O', 'o' -> '0'
        'I', 'l', '|' -> '1'
        'S' -> '5'
        'B' -> '8'
        'Z' -> '2'
        else -> c
    }
}
