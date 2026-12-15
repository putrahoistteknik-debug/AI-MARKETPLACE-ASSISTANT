package com.devan.marketplace

/**
 * Chooses between Gemini and the local engine.
 *
 * The local engine is always produced first so a failure, a timeout, or an
 * unsafe Gemini answer can fall back immediately without leaving the user
 * without content.
 */
object ContentPipeline {

    data class Outcome(
        val content: GeneratedContent,
        val note: String,
        val usedGemini: Boolean
    )

    const val LOCAL_NOTE = "Konten dibuat dengan engine lokal (tanpa API key)."
    const val GEMINI_NOTE = "Konten dibuat dengan Gemini API."

    fun generate(
        input: ProductInput,
        apiKey: String,
        gemini: (ProductInput) -> GeneratedContent
    ): Outcome {
        val localContent = ContentGenerator.generate(input)
        val key = apiKey.trim()

        if (key.isEmpty()) {
            return Outcome(localContent, LOCAL_NOTE, usedGemini = false)
        }

        return try {
            val generated = gemini(input)
            val claims = ClaimGuard.unverifiedTerms(generated, input)

            if (claims.isNotEmpty()) {
                val detail = claims.take(3).joinToString(", ")
                Outcome(
                    localContent,
                    "Gemini menambahkan klaim tanpa data produk ($detail). " +
                        "Memakai engine lokal.",
                    usedGemini = false
                )
            } else {
                Outcome(generated, GEMINI_NOTE, usedGemini = true)
            }
        } catch (error: Exception) {
            val rawMessage = error.message ?: error.javaClass.simpleName
            val safe = SecretRedaction.redact(rawMessage, key)
            val safeMessage = if (safe.length <= 120) safe else safe.take(117) + "\u2026"
            Outcome(
                localContent,
                "Gemini gagal: $safeMessage. Memakai engine lokal.",
                usedGemini = false
            )
        }
    }
}

object SecretRedaction {

    private val GOOGLE_API_KEY = Regex("AIza[0-9A-Za-z_-]{20,}")

    fun redact(text: String, secret: String): String {
        var value = text
        if (secret.isNotBlank()) {
            value = value.replace(secret, "[disembunyikan]")
        }
        return value.replace(GOOGLE_API_KEY, "[disembunyikan]")
    }
}
