package com.devan.marketplace

data class PromoExportOutcome(
    val saved: Int,
    val failed: Int
) {
    val isComplete: Boolean
        get() = saved > 0 && failed == 0

    fun message(): String {
        return when {
            saved == 0 && failed == 0 -> "Belum ada gambar untuk disimpan."
            failed == 0 -> "$saved gambar berhasil disimpan ke Galeri."
            saved == 0 -> "Gambar gagal disimpan."
            else -> "$saved gambar tersimpan, $failed gambar gagal disimpan."
        }
    }
}

object PromoFileNaming {

    private val ILLEGAL = Regex("[^a-z0-9]+")

    fun slugify(value: String): String {
        val slug = value.lowercase()
            .replace(ILLEGAL, "-")
            .trim('-')
            .take(32)
            .trim('-')

        return slug.ifBlank { "promo" }
    }

    fun fileName(baseName: String, index: Int, timestamp: Long): String {
        val safeIndex = index + 1
        return "${slugify(baseName)}-$safeIndex-$timestamp.png"
    }
}

object PromoExportPolicy {

    const val GALLERY_FOLDER = "AI Marketplace Assistant"

    fun requiresLegacyStoragePermission(sdkInt: Int): Boolean = sdkInt <= 28

    fun usesMediaStore(sdkInt: Int): Boolean = sdkInt >= 29
}

object PromoShareText {

    fun keywords(content: GeneratedContent): String =
        content.keywords.joinToString(", ")

    fun hashtags(content: GeneratedContent): String =
        content.hashtags.joinToString(" ")
}
