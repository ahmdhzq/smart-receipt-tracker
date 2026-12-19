package com.example.strukpintar.parser

/**
 * Menebak kategori dari kata kunci pada nama toko (diutamakan) atau teks struk.
 * Tidak memakai AI/jaringan: sengaja sederhana agar mudah dijelaskan dan diuji.
 */
object CategoryGuesser {

    // Urutan penting: kategori yang lebih spesifik dicek lebih dulu.
    private val KEYWORDS: List<Pair<Category, List<String>>> = listOf(
        Category.KESEHATAN to listOf(
            "apotek", "apotik", "kimia farma", "guardian", "watsons", "k24", "klinik",
            "rumah sakit", "rs", "dokter", "farmasi", "century"
        ),
        Category.TRANSPORTASI to listOf(
            "pertamina", "shell", "spbu", "bp", "grab", "gojek", "gocar", "goride", "tol",
            "parkir", "krl", "mrt", "lrt", "transjakarta", "bensin", "pertalite", "pertamax",
            "kereta", "taksi", "bluebird", "kai", "damri"
        ),
        Category.TAGIHAN to listOf(
            "pln", "listrik", "pdam", "indihome", "telkom", "telkomsel", "pulsa", "bpjs",
            "internet", "xl", "indosat", "smartfren", "tagihan"
        ),
        Category.HIBURAN to listOf(
            "bioskop", "cinema", "xxi", "cgv", "netflix", "spotify", "steam", "playstation",
            "karaoke", "timezone", "tiket", "konser"
        ),
        Category.MAKANAN to listOf(
            "kfc", "mcdonald", "burger king", "starbucks", "pizza", "kopi", "cafe", "kafe",
            "coffee", "resto", "restoran", "warung", "bakso", "nasi", "ayam", "sushi", "bakery",
            "roti", "j.co", "chatime", "janji jiwa", "mie", "bakmi", "gofood", "grabfood",
            "martabak", "sate", "geprek", "dapur"
        ),
        Category.BELANJA to listOf(
            "indomaret", "alfamart", "alfamidi", "superindo", "hypermart", "giant", "carrefour",
            "transmart", "lotte", "ranch market", "mart", "market", "minimarket", "supermarket", "swalayan", "toko",
            "mall", "yogya", "ace hardware", "informa", "gramedia", "circle k", "lawson", "familymart"
        )
    )

    // Kata kunci pendek (<= 3 huruf, mis. "rs", "bp") harus cocok sebagai kata utuh;
    // yang lebih panjang cukup cocok di awal kata ("resto" cocok dengan "restoran").
    private val COMPILED: List<Pair<Category, List<Regex>>> = KEYWORDS.map { (category, words) ->
        category to words.map { word ->
            val escaped = Regex.escape(word)
            val pattern = if (word.length <= 3) "(?<![a-z0-9])$escaped(?![a-z0-9])" else "(?<![a-z0-9])$escaped"
            Regex(pattern)
        }
    }

    fun guess(storeName: String?, fullText: String = ""): Category {
        if (!storeName.isNullOrBlank()) {
            match(storeName.lowercase())?.let { return it }
        }
        if (fullText.isNotBlank()) {
            match(fullText.lowercase())?.let { return it }
        }
        return Category.LAINNYA
    }

    private fun match(lower: String): Category? =
        COMPILED.firstOrNull { (_, regexes) -> regexes.any { it.containsMatchIn(lower) } }?.first
}
