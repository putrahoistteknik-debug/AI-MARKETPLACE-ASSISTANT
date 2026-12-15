package com.devan.marketplace

import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicInteger

/**
 * Snapshot of the location picker at the moment the user presses Generate.
 *
 * Loading flags are part of the snapshot so the generator can refuse to run
 * while a region request is still in flight.
 */
data class LocationState(
    val provinceLoading: Boolean,
    val regencyLoading: Boolean,
    val districtLoading: Boolean,
    val national: Boolean,
    val provinceName: String?,
    val regencyName: String?,
    val districtName: String?,
    val area: String
)

sealed class LocationValidation {
    data class Loading(val message: String) : LocationValidation()
    data class Incomplete(val message: String) : LocationValidation()
    data class Ready(val label: String) : LocationValidation()
}

object LocationValidator {

    fun validate(state: LocationState): LocationValidation {
        if (state.provinceLoading) {
            return LocationValidation.Loading("Data provinsi masih dimuat. Tunggu sebentar.")
        }

        if (state.national) {
            return LocationValidation.Ready("Seluruh Indonesia")
        }

        val province = state.provinceName?.trim().orEmpty()
        if (province.isEmpty()) {
            return LocationValidation.Incomplete(
                "Pilih provinsi, atau pilih \"Seluruh Indonesia (nasional)\" secara eksplisit."
            )
        }

        if (state.regencyLoading) {
            return LocationValidation.Loading(
                "Data kota/kabupaten masih dimuat. Tunggu sebentar."
            )
        }

        val regency = state.regencyName?.trim().orEmpty()
        if (regency.isEmpty()) {
            return LocationValidation.Incomplete("Pilih kota/kabupaten terlebih dahulu.")
        }

        if (state.districtLoading) {
            return LocationValidation.Loading("Data kecamatan masih dimuat. Tunggu sebentar.")
        }

        return LocationValidation.Ready(
            buildLabel(
                area = state.area,
                district = state.districtName,
                regency = regency,
                province = province
            )
        )
    }

    fun buildLabel(
        area: String,
        district: String?,
        regency: String,
        province: String
    ): String {
        val parts = mutableListOf<String>()
        val cleanArea = area.trim()
        if (cleanArea.isNotEmpty()) parts.add(cleanArea)

        district?.trim()?.takeIf { it.isNotEmpty() }?.let { parts.add(it) }
        if (regency.isNotBlank()) parts.add(regency)
        if (province.isNotBlank()) parts.add(province)

        return parts.joinToString(", ")
    }
}

/**
 * Decides whether a generated result still belongs to the location that was
 * selected when generation started. Any change to the picker (including a
 * different loading state or a different area) invalidates the result.
 */
object GenerationGuard {

    fun isStillValid(requested: LocationState, current: LocationState): Boolean =
        requested == current
}

/**
 * Per-operation request id. Only the most recent request may publish its
 * result; anything older is stale even if the network returns it later.
 */
class RequestGate {

    private val counter = AtomicInteger(0)

    fun begin(): Int = counter.incrementAndGet()

    fun invalidate(): Int = counter.incrementAndGet()

    fun isCurrent(id: Int): Boolean = id == counter.get()
}

data class FavoriteLocation(
    val provinceId: String,
    val province: String,
    val regencyId: String,
    val regency: String,
    val districtId: String,
    val district: String,
    val area: String
) {
    val isValid: Boolean
        get() = provinceId.isNotBlank() && regencyId.isNotBlank()

    val duplicateKey: String
        get() = listOf(
            provinceId,
            regencyId,
            districtId,
            area.trim().lowercase()
        ).joinToString("|")

    fun label(): String {
        return listOfNotNull(
            area.trim().takeIf { it.isNotEmpty() },
            district.trim().takeIf { it.isNotEmpty() },
            regency.trim().takeIf { it.isNotEmpty() },
            province.trim().takeIf { it.isNotEmpty() }
        ).joinToString(", ")
    }
}

object FavoriteRules {

    fun isDuplicate(
        existing: List<FavoriteLocation>,
        candidate: FavoriteLocation
    ): Boolean {
        return existing.any { it.duplicateKey == candidate.duplicateKey }
    }
}

object FavoriteCodec {

    private const val KEY_PROVINCE_ID = "provinceId"
    private const val KEY_PROVINCE = "province"
    private const val KEY_REGENCY_ID = "regencyId"
    private const val KEY_REGENCY = "regency"
    private const val KEY_DISTRICT_ID = "districtId"
    private const val KEY_DISTRICT = "district"
    private const val KEY_AREA = "area"

    fun encode(favorites: List<FavoriteLocation>): String {
        val array = JSONArray()

        favorites.forEach { favorite ->
            val item = JSONObject()
            item.put(KEY_PROVINCE_ID, favorite.provinceId)
            item.put(KEY_PROVINCE, favorite.province)
            item.put(KEY_REGENCY_ID, favorite.regencyId)
            item.put(KEY_REGENCY, favorite.regency)
            item.put(KEY_DISTRICT_ID, favorite.districtId)
            item.put(KEY_DISTRICT, favorite.district)
            item.put(KEY_AREA, favorite.area)
            array.put(item)
        }

        return array.toString()
    }

    fun decode(raw: String): List<FavoriteLocation> {
        val result = mutableListOf<FavoriteLocation>()

        try {
            val array = JSONArray(raw)
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val favorite = FavoriteLocation(
                    item.optString(KEY_PROVINCE_ID),
                    item.optString(KEY_PROVINCE),
                    item.optString(KEY_REGENCY_ID),
                    item.optString(KEY_REGENCY),
                    item.optString(KEY_DISTRICT_ID),
                    item.optString(KEY_DISTRICT),
                    item.optString(KEY_AREA)
                )
                if (favorite.isValid) {
                    result.add(favorite)
                }
            }
        } catch (_: Exception) {
            return emptyList()
        }

        return result
    }
}
