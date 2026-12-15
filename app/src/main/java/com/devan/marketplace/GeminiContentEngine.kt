package com.devan.marketplace

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class GeminiContentEngine(
    private val apiKey: String,
    private val models: List<String> = DEFAULT_MODELS
) {

    fun generate(input: ProductInput): GeneratedContent {
        var lastError = "Model Gemini tidak tersedia"

        for (model in models) {
            val (code, body) = request(model, buildPrompt(input))

            if (code == 404) {
                lastError = "Model $model tidak tersedia"
                continue
            }

            if (code !in 200..299) {
                throw IllegalStateException(extractError(body, code))
            }

            return parseResponse(body)
        }

        throw IllegalStateException(lastError)
    }

    internal fun parseResponse(raw: String): GeneratedContent {
        val root = JSONObject(raw)
        val candidates = root.optJSONArray("candidates")
            ?: throw IllegalStateException("Respons Gemini kosong")

        if (candidates.length() == 0) {
            throw IllegalStateException("Gemini tidak mengembalikan jawaban")
        }

        val parts = candidates.getJSONObject(0)
            .optJSONObject("content")
            ?.optJSONArray("parts")

        val text = parts?.optJSONObject(0)?.optString("text").orEmpty()
        if (text.isBlank()) {
            throw IllegalStateException("Respons Gemini tidak berisi teks")
        }

        val json = JSONObject(stripFences(text))

        val title = json.optString("title").trim()
        val description = json.optString("description").trim()
        if (title.isEmpty() || description.isEmpty()) {
            throw IllegalStateException("Struktur konten dari Gemini tidak lengkap")
        }

        val keywords = stringList(json, "keywords")
        val hashtags = stringList(json, "hashtags").map { value ->
            if (value.startsWith("#")) value else "#$value"
        }
        if (keywords.isEmpty() || hashtags.isEmpty()) {
            throw IllegalStateException("Kata kunci atau hashtag kosong")
        }

        val headlines = stringList(json, "promoHeadlines").take(4).toMutableList()
        while (headlines.size < 4) {
            headlines.add("INFORMASI PRODUK")
        }

        return GeneratedContent(
            title = if (title.length <= 70) title else title.take(69).trimEnd() + "\u2026",
            description = description,
            keywords = keywords.take(12),
            hashtags = hashtags.take(12),
            promoHeadlines = headlines
        )
    }

    private fun request(model: String, prompt: String): Pair<Int, String> {
        var connection: HttpURLConnection? = null

        try {
            connection = URL("$BASE_URL/models/$model:generateContent")
                .openConnection() as HttpURLConnection
            connection.connectTimeout = 30000
            connection.readTimeout = 60000
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("x-goog-api-key", apiKey)

            connection.outputStream.use { stream ->
                stream.write(buildBody(prompt).toString().toByteArray(Charsets.UTF_8))
            }

            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()

            return code to body
        } finally {
            connection?.disconnect()
        }
    }

    private fun buildBody(prompt: String): JSONObject {
        val parts = JSONArray().put(JSONObject().put("text", prompt))
        val contents = JSONArray().put(
            JSONObject().put("role", "user").put("parts", parts)
        )

        val generationConfig = JSONObject()
            .put("temperature", 0.7)
            .put("topP", 0.95)
            .put("maxOutputTokens", 2048)
            .put("responseMimeType", "application/json")
            .put("responseSchema", buildSchema())

        return JSONObject()
            .put("contents", contents)
            .put("generationConfig", generationConfig)
    }

    private fun buildSchema(): JSONObject {
        fun stringArray(): JSONObject = JSONObject()
            .put("type", "ARRAY")
            .put("items", JSONObject().put("type", "STRING"))

        return JSONObject()
            .put("type", "OBJECT")
            .put(
                "properties",
                JSONObject()
                    .put("title", JSONObject().put("type", "STRING"))
                    .put("description", JSONObject().put("type", "STRING"))
                    .put("keywords", stringArray())
                    .put("hashtags", stringArray())
                    .put("promoHeadlines", stringArray())
            )
            .put(
                "required",
                JSONArray()
                    .put("title")
                    .put("description")
                    .put("keywords")
                    .put("hashtags")
                    .put("promoHeadlines")
            )
    }

    private fun buildPrompt(input: ProductInput): String {
        val price = ContentGenerator.formatPrice(input.price) ?: "tidak dicantumkan"

        return """
            Kamu adalah copywriter marketplace Indonesia yang berpengalaman.
            Buat materi iklan untuk produk berikut.

            Nama produk: ${input.name}
            Harga: $price
            Kategori: ${input.category}
            Target lokasi: ${input.location}

            Aturan:
            1. Judul SEO maksimal 70 karakter, memuat nama produk dan lokasi.
            2. Deskripsi 3 sampai 5 kalimat, bahasa Indonesia yang menjual dan jujur.
            3. Kata kunci 8 sampai 12 frasa pendek tanpa tanda pagar.
            4. Hashtag 8 sampai 12, setiap item diawali tanda pagar, tanpa spasi.
            5. promoHeadlines berisi tepat 4 kalimat singkat maksimal 30 karakter.
            6. Gunakan hanya informasi yang diberikan pengguna. Jangan menambahkan
               klaim garansi, keamanan, kesehatan, legalitas, kualitas, hasil,
               sertifikasi, diskon, promo, stok, atau janji pengiriman.
            7. Jangan mengarang angka, bahan, sertifikasi, atau manfaat apa pun.
            8. Bila informasi tidak tersedia, jangan membuat klaim; cukup ajak
               pembaca menghubungi penjual.
            9. Balas hanya JSON sesuai skema, tanpa penjelasan tambahan.
        """.trimIndent()
    }

    private fun stripFences(text: String): String {
        var value = text.trim()

        if (value.startsWith("```")) {
            val firstNewline = value.indexOf('\n')
            if (firstNewline >= 0) {
                value = value.substring(firstNewline + 1)
            }
            if (value.endsWith("```")) {
                value = value.dropLast(3)
            }
        }

        return value.trim()
    }

    private fun stringList(json: JSONObject, key: String): List<String> {
        val array = json.optJSONArray(key) ?: return emptyList()
        val result = mutableListOf<String>()

        for (index in 0 until array.length()) {
            val value = array.optString(index).trim()
            if (value.isNotEmpty()) {
                result.add(value)
            }
        }

        return result
    }

    private fun extractError(body: String, code: Int): String {
        return try {
            JSONObject(body)
                .getJSONObject("error")
                .optString("message")
                .ifBlank { "HTTP $code" }
        } catch (_: Exception) {
            "HTTP $code"
        }
    }

    companion object {
        private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta"

        val DEFAULT_MODELS = listOf("gemini-2.5-flash", "gemini-2.0-flash")
    }
}
