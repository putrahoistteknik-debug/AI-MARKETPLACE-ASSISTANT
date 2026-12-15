package com.devan.marketplace

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ContentPipelineTest {

    private val input = ProductInput(
        name = "Ayam Geprek",
        price = "15000",
        category = "Makanan & Minuman",
        location = "Bandung, Jawa Barat"
    )

    // Built at runtime so the repository never contains a real-looking key.
    private val fakeApiKey = "AIza" + "TEST".repeat(6)

    private fun safeContent() = GeneratedContent(
        title = "Ayam Geprek | Bandung",
        description = "Ayam geprek. Hubungi penjual untuk pemesanan.",
        keywords = listOf("ayam geprek", "bandung"),
        hashtags = listOf("#AyamGeprek", "#Bandung"),
        promoHeadlines = listOf("INFORMASI PRODUK", "Ayam Geprek", "HARGA Rp15.000", "PESAN SEKARANG")
    )

    @Test
    fun usesLocalEngineWhenApiKeyIsEmpty() {
        val outcome = ContentPipeline.generate(input, "") {
            throw AssertionError("Gemini tidak boleh dipanggil tanpa API key")
        }

        assertFalse(outcome.usedGemini)
        assertEquals(ContentPipeline.LOCAL_NOTE, outcome.note)
        assertTrue(outcome.content.title.contains("Ayam Geprek"))
    }

    @Test
    fun usesGeminiWhenAnswerHasNoUnverifiedClaims() {
        val outcome = ContentPipeline.generate(input, "key-123") { safeContent() }

        assertTrue(outcome.usedGemini)
        assertEquals(ContentPipeline.GEMINI_NOTE, outcome.note)
        assertEquals("Ayam Geprek | Bandung", outcome.content.title)
    }

    @Test
    fun fallsBackWhenGeminiInventsWarrantyClaim() {
        val unsafe = safeContent().copy(
            description = "Ayam geprek dengan garansi resmi satu tahun."
        )

        val outcome = ContentPipeline.generate(input, "key-123") { unsafe }

        assertFalse(outcome.usedGemini)
        assertTrue(outcome.note.contains("klaim"))
        assertEquals(
            ContentGenerator.generate(input).title,
            outcome.content.title
        )
        assertFalse(outcome.content.description.contains("garansi"))
    }

    @Test
    fun fallsBackWhenGeminiInventsPromoClaim() {
        val unsafe = safeContent().copy(
            promoHeadlines = listOf("PROMO SPESIAL", "Ayam Geprek")
        )

        val outcome = ContentPipeline.generate(input, "key-123") { unsafe }

        assertFalse(outcome.usedGemini)
        assertFalse(outcome.content.promoHeadlines.joinToString(" ").lowercase().contains("promo"))
    }

    @Test
    fun allowsClaimsThatUserExplicitlyEntered() {
        val namedInput = input.copy(name = "Ayam Geprek Garansi Resmi")
        val content = safeContent().copy(
            title = "Ayam Geprek Garansi Resmi | Bandung"
        )

        val outcome = ContentPipeline.generate(namedInput, "key-123") { content }

        assertTrue(outcome.usedGemini)
    }

    @Test
    fun fallsBackOnGeminiErrorWithoutLeakingApiKey() {
        val outcome = ContentPipeline.generate(input, fakeApiKey) {
            throw IllegalStateException("API key $fakeApiKey ditolak")
        }

        assertFalse(outcome.usedGemini)
        assertTrue(outcome.note.contains("Gemini gagal"))
        assertFalse(outcome.note.contains(fakeApiKey))
        assertTrue(outcome.note.contains("[disembunyikan]"))
    }

    @Test
    fun redactsGoogleKeyPatternEvenWhenMessageUsesAnotherSecret() {
        val message = "Kunci $fakeApiKey tidak valid"
        val redacted = SecretRedaction.redact(message, "secret-lain")

        assertFalse(redacted.contains(fakeApiKey))
        assertTrue(redacted.contains("[disembunyikan]"))
    }

    @Test
    fun redactionWithBlankSecretStillMasksGoogleKeys() {
        val redacted = SecretRedaction.redact(fakeApiKey, "")

        assertEquals("[disembunyikan]", redacted)
    }
}
