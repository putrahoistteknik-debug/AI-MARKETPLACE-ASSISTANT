package com.devan.marketplace

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FavoritesTest {

    private fun favorite(
        area: String = "Dago",
        districtId: String = "3273",
        district: String = "Coblong"
    ) = FavoriteLocation(
        provinceId = "32",
        province = "Jawa Barat",
        regencyId = "3273",
        regency = "Kota Bandung",
        districtId = districtId,
        district = district,
        area = area
    )

    @Test
    fun encodesAndDecodesFavorites() {
        val favorites = listOf(favorite(), favorite(area = "Ciumbuleuit"))
        val decoded = FavoriteCodec.decode(FavoriteCodec.encode(favorites))

        assertEquals(2, decoded.size)
        assertEquals("Jawa Barat", decoded[0].province)
        assertEquals("Dago", decoded[0].area)
        assertEquals("Ciumbuleuit", decoded[1].area)
    }

    @Test
    fun malformedJsonReturnsEmptyListInsteadOfCrashing() {
        assertTrue(FavoriteCodec.decode("bukan json").isEmpty())
        assertTrue(FavoriteCodec.decode("").isEmpty())
    }

    @Test
    fun invalidEntriesAreSkipped() {
        val raw = """[
            {"provinceId":"32","province":"Jawa Barat","regencyId":"3273","regency":"Kota Bandung"},
            {"provinceId":"","province":"Kosong","regencyId":"","regency":""}
        ]"""

        val decoded = FavoriteCodec.decode(raw)
        assertEquals(1, decoded.size)
        assertEquals("Kota Bandung", decoded[0].regency)
    }

    @Test
    fun duplicateDetectionIsCaseInsensitiveForArea() {
        val existing = listOf(favorite(area = "dago"))

        assertTrue(FavoriteRules.isDuplicate(existing, favorite(area = "DAGO")))
        assertFalse(FavoriteRules.isDuplicate(existing, favorite(area = "Ciumbuleuit")))
    }

    @Test
    fun duplicateDetectionUsesDistrictAndArea() {
        val existing = listOf(favorite(districtId = "3273", district = "Coblong"))

        assertFalse(
            FavoriteRules.isDuplicate(
                existing,
                favorite(districtId = "3274", district = "Sukajadi")
            )
        )
    }

    @Test
    fun labelShowsAreaToProvince() {
        assertEquals(
            "Dago, Coblong, Kota Bandung, Jawa Barat",
            favorite().label()
        )
    }
}
