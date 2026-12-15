package com.devan.marketplace

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ContentGeneratorTest {

    private fun sample(): GeneratedContent {
        return ContentGenerator.generate(
            ProductInput(
                name = "ayam geprek",
                price = "15000",
                category = "Makanan & Minuman",
                location = "Bandung, Jawa Barat"
            )
        )
    }

    @Test
    fun titleContainsProductName() {
        val content = sample()
        assertTrue(content.title.contains("Ayam Geprek"))
        assertTrue(content.title.length <= 70)
    }

    @Test
    fun priceIsFormattedInDescription() {
        val content = sample()
        assertTrue(content.description.contains("Rp15.000"))
    }

    @Test
    fun keywordsAndHashtagsAreFilled() {
        val content = sample()
        assertFalse(content.keywords.isEmpty())
        assertTrue(content.keywords.size <= 12)
        assertEquals(content.hashtags.size, content.hashtags.distinct().size)
        content.hashtags.forEach { hashtag ->
            assertTrue(hashtag.startsWith("#"))
            assertTrue(hashtag.length > 1)
        }
    }

    @Test
    fun promoHeadlinesHaveFourEntries() {
        assertEquals(4, sample().promoHeadlines.size)
    }

    @Test
    fun generatedContentUsesTheSelectedLocation() {
        val content = sample()
        assertTrue(content.description.contains("Bandung, Jawa Barat"))
        assertFalse(content.description.contains("Seluruh Indonesia"))
    }

    @Test
    fun unknownLocationDoesNotAssumeNationalCoverage() {
        val content = ContentGenerator.generate(
            ProductInput("Kursi Kayu", "250000", "Rumah Tangga", "")
        )

        assertFalse(content.title.contains("Seluruh Indonesia"))
        assertFalse(content.description.contains("Seluruh Indonesia"))
        assertFalse(content.keywords.contains("Seluruh Indonesia"))
    }

    @Test
    fun blankInputUsesNeutralFallback() {
        val content = ContentGenerator.generate(ProductInput("", "", "", ""))

        assertTrue(content.title.contains("Produk"))
        assertFalse(content.description.isBlank())
        assertFalse(content.description.contains("Harga:"))
        assertFalse(content.description.contains("Seluruh Indonesia"))
    }

    @Test
    fun invalidPriceIsOmittedInsteadOfGuessed() {
        val content = ContentGenerator.generate(
            ProductInput("Meja", "12.34", "Rumah Tangga", "Bandung, Jawa Barat")
        )

        assertFalse(content.description.contains("Harga:"))
        assertFalse(content.promoHeadlines.any { it.contains("HARGA") })
    }

    @Test
    fun priceFormattingHandlesThousands() {
        assertEquals("Rp1.250.000", ContentGenerator.formatPrice("1250000"))
        assertEquals("Rp15.000", ContentGenerator.formatPrice("15.000"))
        assertEquals("Rp1.500.000", ContentGenerator.formatPrice("1,5 juta"))
        assertNotNull(ContentGenerator.formatPrice("0"))
        assertNull(ContentGenerator.formatPrice(""))
        assertNull(ContentGenerator.formatPrice("12,34"))
    }

    @Test
    fun localEngineNeverInventsUnverifiedClaims() {
        val categories = listOf(
            "Makanan & Minuman",
            "Fashion",
            "Elektronik",
            "Kecantikan",
            "Rumah Tangga",
            "Otomotif",
            "Pertanian",
            "Peralatan Proyek",
            "Properti",
            "Jasa",
            "Lainnya"
        )

        categories.forEach { category ->
            val input = ProductInput(
                name = "Produk Uji",
                price = "Rp27.000",
                category = category,
                location = "Bandung, Jawa Barat"
            )
            val content = ContentGenerator.generate(input)
            val claims = ClaimGuard.unverifiedTerms(content, input)

            assertTrue(
                "Klaim tak terverifikasi pada $category: $claims",
                claims.isEmpty()
            )
        }
    }

    @Test
    fun promoHeadlineDoesNotInventPromoOrBestPrice() {
        val content = sample()
        val joined = content.promoHeadlines.joinToString(" ").lowercase()

        assertFalse(joined.contains("promo"))
        assertFalse(joined.contains("terbaik"))
        assertFalse(joined.contains("murah"))
        assertTrue(content.promoHeadlines.contains("INFORMASI PRODUK"))
    }
}
