package com.devan.marketplace

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class GeminiContentEngineTest {

    private val engine = GeminiContentEngine("test-key")

    private fun contentJson(): String {
        return JSONObject()
            .put("title", "Ayam Geprek Spesial Bandung")
            .put("description", "Ayam geprek dengan sambal bawang segar.")
            .put(
                "keywords",
                JSONArray().put("ayam geprek").put("kuliner bandung")
            )
            .put(
                "hashtags",
                JSONArray().put("#AyamGeprek").put("KulinerBandung")
            )
            .put(
                "promoHeadlines",
                JSONArray().put("PROMO SPESIAL")
                    .put("Ayam Geprek")
                    .put("HANYA Rp15.000")
                    .put("PESAN SEKARANG")
            )
            .toString()
    }

    private fun wrap(text: String): String {
        val parts = JSONArray().put(JSONObject().put("text", text))
        val content = JSONObject().put("parts", parts)
        val candidates = JSONArray().put(JSONObject().put("content", content))
        return JSONObject().put("candidates", candidates).toString()
    }

    @Test
    fun parsesValidResponse() {
        val result = engine.parseResponse(wrap(contentJson()))

        assertEquals("Ayam Geprek Spesial Bandung", result.title)
        assertEquals(2, result.keywords.size)
        assertEquals("#AyamGeprek", result.hashtags[0])
        assertEquals(4, result.promoHeadlines.size)
    }

    @Test
    fun parsesResponseWrappedInMarkdownFence() {
        val result = engine.parseResponse(wrap("```json\n" + contentJson() + "\n```"))

        assertEquals("Ayam Geprek Spesial Bandung", result.title)
    }

    @Test
    fun addsHashToHashtagsWithoutPrefix() {
        val result = engine.parseResponse(wrap(contentJson()))

        assertTrue(result.hashtags.all { it.startsWith("#") })
    }

    @Test
    fun missingHeadlinesFallBackToNeutralText() {
        val json = JSONObject()
            .put("title", "Ayam Geprek Spesial Bandung")
            .put("description", "Ayam geprek dengan sambal bawang segar.")
            .put("keywords", JSONArray().put("ayam geprek"))
            .put("hashtags", JSONArray().put("#AyamGeprek"))
            .toString()

        val result = engine.parseResponse(wrap(json))
        val joined = result.promoHeadlines.joinToString(" ").lowercase()

        assertEquals(4, result.promoHeadlines.size)
        assertFalse(joined.contains("promo"))
        assertTrue(result.promoHeadlines.all { it == "INFORMASI PRODUK" })
    }

    @Test
    fun throwsWhenCandidatesAreEmpty() {
        val raw = JSONObject().put("candidates", JSONArray()).toString()

        assertThrows(IllegalStateException::class.java) {
            engine.parseResponse(raw)
        }
    }

    @Test
    fun throwsWhenTextIsNotJson() {
        assertThrows(Exception::class.java) {
            engine.parseResponse(wrap("bukan json"))
        }
    }
}
