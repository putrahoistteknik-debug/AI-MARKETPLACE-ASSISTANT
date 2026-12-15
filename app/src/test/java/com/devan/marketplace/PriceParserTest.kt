package com.devan.marketplace

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PriceParserTest {

    private fun amount(raw: String): Long {
        val result = PriceParser.parse(raw)
        assertTrue("Harga seharusnya valid: $raw -> $result", result is PriceParseResult.Valid)
        return (result as PriceParseResult.Valid).amount
    }

    private fun invalid(raw: String) {
        val result = PriceParser.parse(raw)
        assertTrue("Harga seharusnya ditolak: $raw -> $result", result is PriceParseResult.Invalid)
    }

    @Test
    fun readsRupiahWithDotGrouping() {
        assertEquals(15_000L, amount("Rp15.000"))
        assertEquals(27_000L, amount("Rp27.000"))
        assertEquals(1_250_000L, amount("Rp1.250.000"))
    }

    @Test
    fun readsPlainDigitsAndSpaceGrouping() {
        assertEquals(15_000L, amount("15000"))
        assertEquals(15_000L, amount("15 000"))
        assertEquals(1_250_000L, amount("1 250 000"))
    }

    @Test
    fun readsMillionAndThousandSuffixes() {
        assertEquals(1_500_000L, amount("1,5 juta"))
        assertEquals(2_000_000L, amount("2 juta"))
        assertEquals(1_250_000L, amount("1,25jt"))
        assertEquals(15_000L, amount("15 ribu"))
        assertEquals(15_000L, amount("15rb"))
        assertEquals(15_000L, amount("15k"))
    }

    @Test
    fun acceptsCommonZeroCentNotation() {
        assertEquals(15_000L, amount("Rp 15.000,-"))
        assertEquals(15_000L, amount("Rp15.000,00"))
    }

    @Test
    fun acceptsZero() {
        assertEquals(0L, amount("0"))
    }

    @Test
    fun rejectsEmptyAndNonNumericInput() {
        invalid("")
        invalid("   ")
        invalid("abc")
        invalid("Rp")
        invalid("15.000abc")
    }

    @Test
    fun rejectsNegativeAndSignedInput() {
        invalid("-15000")
        invalid("+15000")
    }

    @Test
    fun rejectsAmbiguousSeparatorFormats() {
        invalid("15,000")
        invalid("1.500 juta")
        invalid("1.2.3")
        invalid("1,2,3")
        invalid("15.00")
        invalid("15.0000")
        invalid("12 34")
    }

    @Test
    fun rejectsTooManyDecimalDigits() {
        invalid("1,2345 juta")
    }

    @Test
    fun rejectsOverflow() {
        invalid("999999999999999999999")
        invalid("9223372036854,8 juta")
    }

    @Test
    fun formatsIndonesianThousands() {
        assertEquals("Rp0", PriceParser.format(0))
        assertEquals("Rp15.000", PriceParser.format(15_000))
        assertEquals("Rp1.500.000", PriceParser.format(1_500_000))
    }
}
