package com.devan.marketplace

/**
 * Strict Indonesian rupiah parser.
 *
 * The parser never guesses. It accepts only formats that have a single,
 * unambiguous meaning. Anything else is rejected so the caller can show a
 * validation message instead of silently changing the nominal value.
 */
sealed class PriceParseResult {
    data class Valid(val amount: Long) : PriceParseResult()
    data class Invalid(val reason: String) : PriceParseResult()
}

object PriceParser {

    private const val MILLION = 1_000_000L
    private const val THOUSAND = 1_000L

    fun parse(raw: String): PriceParseResult {
        var text = raw.replace('\u00A0', ' ').trim()
        if (text.isEmpty()) {
            return PriceParseResult.Invalid("Harga belum diisi.")
        }

        text = text.lowercase()

        if (text.startsWith("rp")) {
            text = text.substring(2).trim()
            if (text.startsWith(".")) {
                text = text.substring(1).trim()
            }
        }

        // Common Indonesian ways to write "no cents": 15.000,- or 15.000,00
        text = text.replace(Regex(",\\s*-\\s*$"), "").trim()
        text = text.replace(Regex(",\\s*0{2}$"), "").trim()

        if (text.any { it == '-' || it == '+' }) {
            return PriceParseResult.Invalid(
                "Harga tidak boleh negatif atau memakai tanda +/-."
            )
        }

        if (text.isEmpty()) {
            return PriceParseResult.Invalid("Nominal harga tidak ditemukan.")
        }

        val million = Regex("^(.*?)\\s*(juta|jt)$").matchEntire(text)
        if (million != null) {
            return parseMultiplier(million.groupValues[1], MILLION, "juta")
        }

        val thousand = Regex("^(.*?)\\s*(ribu|rb|k)$").matchEntire(text)
        if (thousand != null) {
            return parseMultiplier(thousand.groupValues[1], THOUSAND, "ribu")
        }

        return parsePlain(text)
    }

    fun format(amount: Long): String {
        require(amount >= 0) { "Nominal tidak boleh negatif" }

        val digits = amount.toString()
        val builder = StringBuilder()
        for ((index, digit) in digits.withIndex()) {
            if (index > 0 && (digits.length - index) % 3 == 0) {
                builder.append('.')
            }
            builder.append(digit)
        }
        return "Rp$builder"
    }

    private fun parseMultiplier(
        rawBody: String,
        multiplier: Long,
        suffix: String
    ): PriceParseResult {
        val body = rawBody.trim()
        if (body.isEmpty()) {
            return PriceParseResult.Invalid("Angka sebelum \"$suffix\" belum diisi.")
        }
        if (!body.all { it.isDigit() || it == ',' || it == '.' || it == ' ' }) {
            return PriceParseResult.Invalid("Format harga tidak valid.")
        }

        val bodyWithoutSpaces = body.replace(" ", "")
        val commaCount = bodyWithoutSpaces.count { it == ',' }
        val dotCount = bodyWithoutSpaces.count { it == '.' }

        if (commaCount > 1 || dotCount > 1) {
            return PriceParseResult.Invalid("Pemisah desimal pada harga tidak valid.")
        }
        if (commaCount > 0 && dotCount > 0) {
            return PriceParseResult.Invalid("Gunakan satu jenis pemisah desimal saja.")
        }

        val separator = when {
            commaCount == 1 -> ','
            dotCount == 1 -> '.'
            else -> null
        }

        val wholePart: String
        val fractionPart: String?

        if (separator == null) {
            wholePart = bodyWithoutSpaces
            fractionPart = null
        } else {
            val pieces = bodyWithoutSpaces.split(separator)
            wholePart = pieces[0]
            fractionPart = pieces[1]
        }

        if (wholePart.isEmpty() || !wholePart.all { it.isDigit() }) {
            return PriceParseResult.Invalid("Angka harga tidak valid.")
        }

        if (fractionPart != null) {
            if (fractionPart.isEmpty() || !fractionPart.all { it.isDigit() }) {
                return PriceParseResult.Invalid("Angka desimal harga tidak valid.")
            }
            // A dot followed by exactly three digits is ambiguous: 1.500 can
            // mean 1.5 or 1500. Reject it instead of guessing.
            if (separator == '.' && fractionPart.length == 3) {
                return PriceParseResult.Invalid(
                    "Format \"$rawBody\" ambigu. Gunakan koma untuk desimal, misalnya 1,5 $suffix."
                )
            }
            if (fractionPart.length > 3) {
                return PriceParseResult.Invalid("Angka desimal maksimal 3 digit.")
            }
        }

        val whole = wholePart.toLongOrNull()
            ?: return PriceParseResult.Invalid("Harga terlalu besar.")
        if (whole > Long.MAX_VALUE / multiplier) {
            return PriceParseResult.Invalid("Harga terlalu besar.")
        }

        val fractionAmount = if (fractionPart == null) {
            0L
        } else {
            val denominator = pow10(fractionPart.length)
            if (multiplier % denominator != 0L) {
                return PriceParseResult.Invalid("Angka desimal harga tidak didukung.")
            }
            fractionPart.toLong() * (multiplier / denominator)
        }

        val amount = try {
            Math.addExact(Math.multiplyExact(whole, multiplier), fractionAmount)
        } catch (_: ArithmeticException) {
            return PriceParseResult.Invalid("Harga terlalu besar.")
        }

        if (amount < 0) {
            return PriceParseResult.Invalid("Harga terlalu besar.")
        }
        return PriceParseResult.Valid(amount)
    }

    private fun parsePlain(text: String): PriceParseResult {
        if (!text.all { it.isDigit() || it == '.' || it == ' ' }) {
            return PriceParseResult.Invalid(
                "Gunakan angka, titik untuk ribuan, atau akhiran juta/ribu."
            )
        }

        val hasDot = text.contains('.')
        val hasSpace = text.contains(' ')
        if (hasDot && hasSpace) {
            return PriceParseResult.Invalid("Jangan mencampur titik dan spasi sebagai pemisah ribuan.")
        }

        val separator = when {
            hasDot -> '.'
            hasSpace -> ' '
            else -> null
        }

        val groups = if (separator == null) {
            listOf(text)
        } else {
            text.split(separator)
        }

        if (groups.isEmpty() || groups.any { it.isEmpty() || !it.all { it.isDigit() } }) {
            return PriceParseResult.Invalid("Format pemisah ribuan tidak valid.")
        }

        if (groups.size > 1) {
            if (groups.first().length !in 1..3) {
                return PriceParseResult.Invalid("Format pemisah ribuan tidak valid.")
            }
            if (groups.drop(1).any { it.length != 3 }) {
                return PriceParseResult.Invalid(
                    "Setiap kelompok ribuan harus terdiri dari 3 angka."
                )
            }
        }

        val digits = groups.joinToString("")
        if (digits.isEmpty()) {
            return PriceParseResult.Invalid("Nominal harga tidak ditemukan.")
        }

        val amount = digits.toLongOrNull()
            ?: return PriceParseResult.Invalid("Harga terlalu besar.")

        return PriceParseResult.Valid(amount)
    }

    private fun pow10(exponent: Int): Long {
        var value = 1L
        repeat(exponent) { value *= 10L }
        return value
    }
}
