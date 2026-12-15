package com.devan.marketplace

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LocationValidatorTest {

    private fun state(
        provinceLoading: Boolean = false,
        regencyLoading: Boolean = false,
        districtLoading: Boolean = false,
        national: Boolean = false,
        province: String? = null,
        regency: String? = null,
        district: String? = null,
        area: String = ""
    ) = LocationState(
        provinceLoading = provinceLoading,
        regencyLoading = regencyLoading,
        districtLoading = districtLoading,
        national = national,
        provinceName = province,
        regencyName = regency,
        districtName = district,
        area = area
    )

    @Test
    fun blocksWhileProvinceIsLoading() {
        val result = LocationValidator.validate(state(provinceLoading = true))

        assertTrue(result is LocationValidation.Loading)
    }

    @Test
    fun blocksNationalSelectionWhileProvinceIsStillLoading() {
        val result = LocationValidator.validate(
            state(provinceLoading = true, national = true)
        )

        assertTrue(result is LocationValidation.Loading)
    }

    @Test
    fun readyForExplicitNationalSelection() {
        val result = LocationValidator.validate(state(national = true))

        assertTrue(result is LocationValidation.Ready)
        assertEquals("Seluruh Indonesia", (result as LocationValidation.Ready).label)
    }

    @Test
    fun requiresProvinceAndRegency() {
        assertTrue(LocationValidator.validate(state()) is LocationValidation.Incomplete)

        val provinceOnly = LocationValidator.validate(state(province = "Jawa Barat"))
        assertTrue(provinceOnly is LocationValidation.Incomplete)
    }

    @Test
    fun blocksWhileRegencyIsLoading() {
        val result = LocationValidator.validate(
            state(province = "Jawa Barat", regencyLoading = true)
        )

        assertTrue(result is LocationValidation.Loading)
    }

    @Test
    fun blocksWhileDistrictIsLoading() {
        val result = LocationValidator.validate(
            state(
                province = "Jawa Barat",
                regency = "Kota Bandung",
                districtLoading = true
            )
        )

        assertTrue(result is LocationValidation.Loading)
    }

    @Test
    fun buildsLabelFromAreaDistrictRegencyProvince() {
        val result = LocationValidator.validate(
            state(
                province = "Jawa Barat",
                regency = "Kota Bandung",
                district = "Coblong",
                area = "Dago"
            )
        )

        assertTrue(result is LocationValidation.Ready)
        assertEquals(
            "Dago, Coblong, Kota Bandung, Jawa Barat",
            (result as LocationValidation.Ready).label
        )
    }

    @Test
    fun districtIsOptional() {
        val result = LocationValidator.validate(
            state(province = "Jawa Barat", regency = "Kota Bandung")
        )

        assertTrue(result is LocationValidation.Ready)
        assertEquals(
            "Kota Bandung, Jawa Barat",
            (result as LocationValidation.Ready).label
        )
    }
}
