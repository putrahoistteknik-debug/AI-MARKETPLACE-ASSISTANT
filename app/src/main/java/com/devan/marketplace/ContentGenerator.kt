package com.devan.marketplace

data class ProductInput(
    val name: String,
    val price: String,
    val category: String,
    val location: String
)

data class GeneratedContent(
    val title: String,
    val description: String,
    val keywords: List<String>,
    val hashtags: List<String>,
    val promoHeadlines: List<String>
)

/**
 * Local fallback content engine.
 *
 * Every sentence is built from data the user entered. The engine does not
 * invent warranty, safety, health, legality, quality, scarcity, or result
 * claims. When a fact is missing, the sentence that would need it is omitted.
 */
object ContentGenerator {

    private const val MAX_TITLE = 70
    private const val MAX_KEYWORDS = 12
    const val UNKNOWN_LOCATION = "Lokasi belum ditentukan"

    fun generate(input: ProductInput): GeneratedContent {
        val name = cleanName(input.name)
        val category = input.category.trim().ifBlank { "Lainnya" }
        val location = input.location.trim().ifBlank { UNKNOWN_LOCATION }
        val price = formatPrice(input.price)

        return GeneratedContent(
            title = buildTitle(name, location),
            description = buildDescription(name, category, location, price),
            keywords = buildKeywords(name, category, location),
            hashtags = buildHashtags(name, category, location),
            promoHeadlines = listOf(
                "INFORMASI PRODUK",
                name,
                price?.let { "HARGA $it" } ?: "HUBUNGI PENJUAL",
                "PESAN SEKARANG"
            )
        )
    }

    fun formatPrice(raw: String): String? {
        if (raw.isBlank()) return null

        return when (val result = PriceParser.parse(raw)) {
            is PriceParseResult.Valid -> PriceParser.format(result.amount)
            is PriceParseResult.Invalid -> null
        }
    }

    private fun cleanName(raw: String): String {
        val words = raw.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return "Produk"

        return words.joinToString(" ") { word ->
            if (word.length > 1 && word == word.uppercase()) {
                word
            } else {
                word.replaceFirstChar { it.uppercaseChar() }
            }
        }
    }

    private fun buildTitle(name: String, location: String): String {
        val base = if (location == UNKNOWN_LOCATION) {
            name
        } else {
            "$name | ${shortLocation(location)}"
        }

        if (base.length <= MAX_TITLE) return base
        return base.take(MAX_TITLE - 1).trimEnd() + "\u2026"
    }

    private fun buildDescription(
        name: String,
        category: String,
        location: String,
        price: String?
    ): String {
        val builder = StringBuilder()
        builder.append(name)
            .append("\n\nDetail produk:\n")
            .append("\u2022 Kategori: ")
            .append(category)
            .append('\n')

        if (location != UNKNOWN_LOCATION) {
            builder.append("\u2022 Area: ")
                .append(location)
                .append('\n')
        }

        if (price != null) {
            builder.append("\u2022 Harga: ")
                .append(price)
                .append('\n')
        }

        builder.append("\nUntuk informasi dan pemesanan, silakan hubungi penjual.")
        return builder.toString()
    }

    private fun buildKeywords(
        name: String,
        category: String,
        location: String
    ): List<String> {
        val keywords = mutableListOf<String>()
        keywords.add(name)
        keywords.add(category)

        if (location != UNKNOWN_LOCATION) {
            location.split(',').map { it.trim() }.filter { it.isNotEmpty() }
                .forEach { keywords.add(it) }
        }

        keywords.addAll(listOf("jual", "beli", "lokal", "marketplace"))

        return keywords.filter { it.isNotBlank() }.distinct().take(MAX_KEYWORDS)
    }

    private fun buildHashtags(
        name: String,
        category: String,
        location: String
    ): List<String> {
        return buildKeywords(name, category, location)
            .map { toHashtag(it) }
            .filter { it.length > 1 }
            .distinct()
    }

    private fun toHashtag(value: String): String {
        val parts = value.split(Regex("[^A-Za-z0-9]+")).filter { it.isNotBlank() }
        if (parts.isEmpty()) return ""

        return "#" + parts.joinToString("") { part ->
            part.replaceFirstChar { it.uppercaseChar() }
        }
    }

    private fun shortLocation(location: String): String {
        val parts = location.split(',').map { it.trim() }.filter { it.isNotEmpty() }
        val value = if (parts.isEmpty()) location else parts.take(2).joinToString(", ")

        return if (value.length <= 28) value else value.take(27).trimEnd() + "\u2026"
    }
}
