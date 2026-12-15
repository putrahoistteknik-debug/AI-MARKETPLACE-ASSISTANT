package com.devan.marketplace

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GenerationGuardTest {

    private fun requested() = LocationState(
        provinceLoading = false,
        regencyLoading = false,
        districtLoading = false,
        national = false,
        provinceName = "Jawa Barat",
        regencyName = "Kota Bandung",
        districtName = "Coblong",
        area = "Dago"
    )

    @Test
    fun acceptsResultWhenLocationHasNotChanged() {
        assertTrue(GenerationGuard.isStillValid(requested(), requested()))
    }

    @Test
    fun rejectsResultWhenUserChangesAreaDuringGeneration() {
        assertFalse(
            GenerationGuard.isStillValid(
                requested(),
                requested().copy(area = "Ciumbuleuit")
            )
        )
    }

    @Test
    fun rejectsResultWhenUserChangesRegencyDuringGeneration() {
        assertFalse(
            GenerationGuard.isStillValid(
                requested(),
                requested().copy(regencyName = "Kota Cimahi")
            )
        )
    }

    @Test
    fun rejectsResultWhenUserSwitchesToNationalDuringGeneration() {
        assertFalse(
            GenerationGuard.isStillValid(
                requested(),
                requested().copy(
                    national = true,
                    provinceName = null,
                    regencyName = null,
                    districtName = null
                )
            )
        )
    }

    @Test
    fun rejectsResultThatStartedWhileLocationWasLoading() {
        val loading = requested().copy(regencyLoading = true, regencyName = null)

        assertFalse(
            GenerationGuard.isStillValid(
                loading,
                requested()
            )
        )
    }
}
