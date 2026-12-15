package com.devan.marketplace

/**
 * Detects marketing claims that are not backed by data entered by the user.
 *
 * A claim is allowed only when the same term already appears in the user's
 * input (for example, the product name itself contains "garansi resmi").
 * This guard is used for Gemini output, where a model can add claims that the
 * local engine never generates.
 */
object ClaimGuard {

    private val CLAIM_TERMS = listOf(
        "garansi",
        "resmi",
        "higienis",
        "steril",
        "teruji",
        "terlaris",
        "terbaik",
        "nomor satu",
        "sertifikasi",
        "tersertifikasi",
        "legalitas",
        "legal",
        "medis",
        "dokter",
        "sehat",
        "aman",
        "keamanan",
        "terjamin",
        "asli",
        "original",
        "100%",
        "menyembuhkan",
        "meningkatkan",
        "panen meningkat",
        "tahan lama",
        "awet",
        "anti",
        "bebas",
        "glowing",
        "kulit cerah",
        "hasil terasa",
        "kualitas",
        "berkualitas",
        "murah",
        "premium",
        "mewah",
        "diskon",
        "promo",
        "stok terbatas",
        "gratis",
        "bpom",
        "halal",
        "sni",
        "iso",
        "paling"
    )

    fun unverifiedTerms(content: GeneratedContent, input: ProductInput): List<String> {
        val generatedText = buildString {
            append(content.title).append(' ')
            append(content.description).append(' ')
            append(content.keywords.joinToString(" ")).append(' ')
            append(content.hashtags.joinToString(" ")).append(' ')
            append(content.promoHeadlines.joinToString(" "))
        }.lowercase()

        val sourceText = listOf(
            input.name,
            input.category,
            input.location,
            input.price
        ).joinToString(" ").lowercase()

        return CLAIM_TERMS
            .filter { term -> generatedText.contains(term) && !sourceText.contains(term) }
            .distinct()
    }

    fun hasUnverifiedClaim(content: GeneratedContent, input: ProductInput): Boolean =
        unverifiedTerms(content, input).isNotEmpty()
}
