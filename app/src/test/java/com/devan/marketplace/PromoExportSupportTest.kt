package com.devan.marketplace

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PromoExportSupportTest {

    private fun content() = GeneratedContent(
        title = "Ayam Geprek | Bandung",
        description = "Deskripsi",
        keywords = listOf("ayam geprek", "Bandung"),
        hashtags = listOf("#AyamGeprek", "#Bandung"),
        promoHeadlines = listOf("INFORMASI PRODUK")
    )

    @Test
    fun storagePolicyFollowsAndroidVersion() {
        assertTrue(PromoExportPolicy.requiresLegacyStoragePermission(23))
        assertTrue(PromoExportPolicy.requiresLegacyStoragePermission(28))
        assertFalse(PromoExportPolicy.requiresLegacyStoragePermission(29))
        assertFalse(PromoExportPolicy.requiresLegacyStoragePermission(35))

        assertFalse(PromoExportPolicy.usesMediaStore(28))
        assertTrue(PromoExportPolicy.usesMediaStore(29))
        assertTrue(PromoExportPolicy.usesMediaStore(35))
    }

    @Test
    fun fileNamesAreSafeAndUnique() {
        val first = PromoFileNaming.fileName("Ayam Geprek / Spesial!", 0, 1000L)
        val second = PromoFileNaming.fileName("Ayam Geprek / Spesial!", 1, 1000L)

        assertTrue(first.endsWith(".png"))
        assertTrue(first.contains("ayam-geprek-spesial"))
        assertFalse(first.contains("/"))
        assertFalse(first.contains("!"))
        assertTrue(first != second)
    }

    @Test
    fun emptyNameFallsBackToPromo() {
        assertEquals("promo", PromoFileNaming.slugify(""))
        assertEquals("promo", PromoFileNaming.slugify("!!!"))
    }

    @Test
    fun keywordsAndHashtagsAreFormattedForCopy() {
        val content = content()

        assertEquals("ayam geprek, Bandung", PromoShareText.keywords(content))
        assertEquals("#AyamGeprek #Bandung", PromoShareText.hashtags(content))
    }

    @Test
    fun exportOutcomeMessagesAreHonest() {
        assertEquals(
            "2 gambar berhasil disimpan ke Galeri.",
            PromoExportOutcome(2, 0).message()
        )
        assertEquals(
            "Gambar gagal disimpan.",
            PromoExportOutcome(0, 2).message()
        )
        assertEquals(
            "1 gambar tersimpan, 1 gambar gagal disimpan.",
            PromoExportOutcome(1, 1).message()
        )
        assertEquals(
            "Belum ada gambar untuk disimpan.",
            PromoExportOutcome(0, 0).message()
        )
    }
}
