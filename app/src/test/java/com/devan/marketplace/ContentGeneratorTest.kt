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
    fun blankInputFallsBackToDefaults() {
        val content = ContentGenerator.generate(ProductInput("", "", "", ""))

        assertTrue(content.title.contains("Produk Unggulan"))
        assertFalse(content.description.isBlank())
        assertTrue(content.keywords.contains("Seluruh Indonesia"))
        assertFalse(content.description.contains("Harga:"))
    }

    @Test
    fun priceFormattingHandlesThousands() {
        assertEquals("Rp1.250.000", ContentGenerator.formatPrice("1250000"))
        assertEquals("Rp15.000", ContentGenerator.formatPrice("15.000"))
        assertNotNull(ContentGenerator.formatPrice("0"))
        assertNull(ContentGenerator.formatPrice(""))
    }
}
