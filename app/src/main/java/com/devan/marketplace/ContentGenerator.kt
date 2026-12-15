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

object ContentGenerator {

    private const val MAX_TITLE = 70
    private const val MAX_KEYWORDS = 12

    private data class Profile(
        val audience: String,
        val benefits: List<String>,
        val tags: List<String>
    )

    fun generate(input: ProductInput): GeneratedContent {
        val name = cleanName(input.name)
        val category = input.category.trim().ifBlank { "Lainnya" }
        val location = input.location.trim().ifBlank { "Seluruh Indonesia" }
        val price = formatPrice(input.price)
        val profile = profileFor(category)

        return GeneratedContent(
            title = buildTitle(name, location, profile),
            description = buildDescription(name, category, location, price, profile),
            keywords = buildKeywords(name, category, location, profile),
            hashtags = buildHashtags(name, category, location, profile),
            promoHeadlines = listOf(
                "PROMO SPESIAL",
                name,
                price?.let { "HANYA $it" } ?: "HARGA TERBAIK",
                "PESAN SEKARANG"
            )
        )
    }

    fun formatPrice(raw: String): String? {
        val digits = raw.filter { it.isDigit() }
        if (digits.isEmpty()) return null

        val builder = StringBuilder()
        for ((index, digit) in digits.withIndex()) {
            if (index > 0 && (digits.length - index) % 3 == 0) {
                builder.append('.')
            }
            builder.append(digit)
        }
        return "Rp$builder"
    }

    private fun cleanName(raw: String): String {
        val words = raw.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return "Produk Unggulan"

        return words.joinToString(" ") { word ->
            if (word.length > 1 && word == word.uppercase()) {
                word
            } else {
                word.replaceFirstChar { it.uppercaseChar() }
            }
        }
    }

    private fun buildTitle(name: String, location: String, profile: Profile): String {
        val base = "$name ${profile.benefits.first()} | ${shortLocation(location)}"
        if (base.length <= MAX_TITLE) return base
        return base.take(MAX_TITLE - 1).trimEnd() + "\u2026"
    }

    private fun buildDescription(
        name: String,
        category: String,
        location: String,
        price: String?,
        profile: Profile
    ): String {
        val builder = StringBuilder()
        builder.append(name)
            .append(" cocok untuk ")
            .append(profile.audience)
            .append(".\n\nKeunggulan:\n")

        profile.benefits.forEach { benefit ->
            builder.append("\u2022 ")
                .append(benefit.replaceFirstChar { it.uppercaseChar() })
                .append('\n')
        }

        builder.append('\n')
        if (price != null) {
            builder.append("Harga: ").append(price).append('\n')
        }
        builder.append("Kategori: ").append(category).append('\n')
        builder.append("Area layanan: ").append(location).append("\n\n")
        builder.append("Dapatkan ")
            .append(name)
            .append(" sekarang. Stok terbatas, hubungi kami untuk pemesanan dan info promo terbaru.")

        return builder.toString()
    }

    private fun buildKeywords(
        name: String,
        category: String,
        location: String,
        profile: Profile
    ): List<String> {
        val keywords = mutableListOf<String>()
        keywords.add(name)
        keywords.add(category)
        location.split(',').map { it.trim() }.filter { it.isNotEmpty() }
            .forEach { keywords.add(it) }
        keywords.addAll(profile.tags)
        keywords.addAll(listOf("promo", "terlaris", "berkualitas", "murah"))

        return keywords.filter { it.isNotBlank() }.distinct().take(MAX_KEYWORDS)
    }

    private fun buildHashtags(
        name: String,
        category: String,
        location: String,
        profile: Profile
    ): List<String> {
        return buildKeywords(name, category, location, profile)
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

    private fun profileFor(category: String): Profile {
        val value = category.lowercase()

        return when {
            value.contains("makan") || value.contains("minum") -> Profile(
                "pecinta kuliner yang mencari rasa otentik",
                listOf("bahan pilihan", "diolah higienis", "porsi memuaskan"),
                listOf("kuliner", "enak", "higienis", "porsi")
            )
            value.contains("fashion") -> Profile(
                "pembeli yang ingin tampil percaya diri",
                listOf("bahan nyaman dipakai", "jahitan rapi", "model kekinian"),
                listOf("fashion", "gaya", "outfit", "kekinian")
            )
            value.contains("elektronik") -> Profile(
                "pengguna yang butuh perangkat andal sehari-hari",
                listOf("kualitas teruji", "garansi resmi", "hemat daya"),
                listOf("elektronik", "gadget", "garansi", "awet")
            )
            value.contains("kecantikan") -> Profile(
                "pengguna yang merawat kulit dan penampilan",
                listOf("bahan lembut", "aman untuk kulit", "hasil terasa"),
                listOf("skincare", "perawatan", "kulit", "glowing")
            )
            value.contains("rumah") -> Profile(
                "rumah tangga yang ingin hidup lebih praktis",
                listOf("mudah dipakai", "mudah dibersihkan", "tahan lama"),
                listOf("rumahtangga", "praktis", "perabot", "rapi")
            )
            value.contains("otomotif") -> Profile(
                "pemilik kendaraan yang ingin performa terjaga",
                listOf("cocok untuk harian", "pemasangan mudah", "bahan kuat"),
                listOf("otomotif", "kendaraan", "perawatan", "performa")
            )
            value.contains("pertanian") -> Profile(
                "petani dan pehobi tanaman",
                listOf("hasil panen meningkat", "aman untuk tanaman", "mudah diaplikasikan"),
                listOf("pertanian", "tanaman", "panen", "pupuk")
            )
            value.contains("proyek") -> Profile(
                "pelaku proyek dan kontraktor",
                listOf("standar proyek", "stok siap kirim", "harga borongan"),
                listOf("proyek", "material", "kontraktor", "borongan")
            )
            value.contains("properti") -> Profile(
                "calon pembeli dan penyewa properti",
                listOf("lokasi strategis", "legalitas jelas", "lingkungan nyaman"),
                listOf("properti", "rumah", "investasi", "lokasi")
            )
            value.contains("jasa") -> Profile(
                "pelanggan yang butuh layanan cepat dan rapi",
                listOf("pengerjaan cepat", "harga transparan", "hasil memuaskan"),
                listOf("jasa", "layanan", "profesional", "cepat")
            )
            else -> Profile(
                "pembeli yang mencari produk berkualitas",
                listOf("kualitas terjaga", "harga bersaing", "siap kirim"),
                listOf("produk", "unggulan", "berkualitas", "hemat")
            )
        }
    }
}
