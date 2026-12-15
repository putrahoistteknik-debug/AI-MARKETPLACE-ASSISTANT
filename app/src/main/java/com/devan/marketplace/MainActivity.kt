package com.devan.marketplace

import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Typeface
import android.net.Uri
import android.text.Editable
import android.text.TextWatcher
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

class MainActivity : Activity() {

    data class Region(val id: String, val name: String)

    data class Favorite(
        val provinceId: String,
        val province: String,
        val regencyId: String,
        val regency: String,
        val districtId: String,
        val district: String,
        val area: String
    )

    private lateinit var productName: EditText
    private lateinit var productPrice: EditText
    private lateinit var category: Spinner
    private lateinit var photoStatus: TextView
    private lateinit var provinceSpinner: Spinner
    private lateinit var regencySpinner: Spinner
    private lateinit var districtSpinner: Spinner
    private lateinit var areaInput: EditText
    private lateinit var favoriteSpinner: Spinner
    private lateinit var locationStatus: TextView
    private lateinit var preferences: SharedPreferences

    private var productPhoto: Uri? = null
    private var provinces = listOf<Region>()
    private var regencies = listOf<Region>()
    private var districts = listOf<Region>()
    private val favorites = mutableListOf<Favorite>()
    private var applyingFavorite = false
    private var favoriteRequestId = 0
    private var provinceRequestId = 0
    private var regencyRequestId = 0
    private var districtRequestId = 0

    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    companion object {
        private const val REQUEST_PHOTO = 1001
        private const val PREFS_NAME = "ai_marketplace_preferences"
        private const val FAVORITES_KEY = "favorite_locations"
        private const val API_BASE =
            "https://www.emsifa.com/api-wilayah-indonesia/api"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        preferences = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        loadFavorites()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 32, 28, 28)
        }

        val scroll = ScrollView(this)
        scroll.addView(root)

        fun heading(value: String, size: Float = 18f) {
            root.addView(TextView(this).apply {
                text = value
                textSize = size
                setTypeface(null, Typeface.BOLD)
                setPadding(0, 18, 0, 10)
            })
        }

        fun field(hint: String): EditText {
            val edit = EditText(this).apply {
                this.hint = hint
                textSize = 16f
                setSingleLine(true)
            }
            root.addView(edit)
            return edit
        }

        fun addButton(value: String, action: () -> Unit) {
            root.addView(Button(this).apply {
                text = value
                setOnClickListener { action() }
            })
        }

        fun addSpinner(): Spinner {
            return Spinner(this).also { root.addView(it) }
        }

        heading("AI MARKETPLACE", 27f)
        root.addView(TextView(this).apply {
            text = "UNIVERSAL PRODUCT CONTENT STUDIO"
            textSize = 12f
        })

        heading("1. INFORMASI PRODUK")
        productName = field("Nama produk")
        productPrice = field("Harga produk")

        heading("Kategori Produk")
        category = addSpinner()
        category.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            listOf(
                "Pilih kategori",
                "Makanan & Minuman",
                "Fashion",
                "Elektronik",
                "Kecantikan",
                "Rumah Tangga",
                "Otomotif",
                "Pertanian",
                "Peralatan Proyek",
                "Properti",
                "Jasa",
                "Lainnya"
            )
        )

        heading("2. TARGET LOKASI IKLAN")

        root.addView(TextView(this).apply {
            text = "Provinsi"
            textSize = 14f
        })
        provinceSpinner = addSpinner()
        setRegionItems(provinceSpinner, emptyList(), "Memuat provinsi...")

        root.addView(TextView(this).apply {
            text = "Kota / Kabupaten"
            textSize = 14f
        })
        regencySpinner = addSpinner()
        setRegionItems(regencySpinner, emptyList(), "Pilih provinsi dahulu")

        root.addView(TextView(this).apply {
            text = "Kecamatan (opsional)"
            textSize = 14f
        })
        districtSpinner = addSpinner()
        setRegionItems(
            districtSpinner,
            emptyList(),
            "Pilih kota/kabupaten dahulu"
        )

        areaInput = field("Wilayah tambahan (opsional)")

        locationStatus = TextView(this).apply {
            text = "Pilih lokasi target iklan."
            textSize = 13f
            setPadding(0, 8, 0, 8)
        }
        root.addView(locationStatus)

        heading("LOKASI FAVORIT")
        favoriteSpinner = addSpinner()
        refreshFavoriteSpinner()

        addButton("SIMPAN LOKASI FAVORIT") {
            saveFavorite()
        }

        addButton("HAPUS LOKASI FAVORIT TERPILIH") {
            deleteSelectedFavorite()
        }

        heading("3. FOTO PRODUK")
        addButton("PILIH FOTO PRODUK") {
            val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
                type = "image/*"
            }
            startActivityForResult(intent, REQUEST_PHOTO)
        }

        photoStatus = TextView(this).apply {
            text = "Belum ada foto produk"
            textSize = 13f
        }
        root.addView(photoStatus)

        heading("4. AI CONTENT GENERATOR")
        root.addView(Button(this).apply {
            text = "GENERATE KONTEN AI"
            isEnabled = false
        })

        root.addView(TextView(this).apply {
            text = "AI Engine dan Image Generator belum diintegrasikan."
            textSize = 13f
            setPadding(0, 12, 0, 12)
        })

        heading("5. HASIL GENERASI")
        root.addView(TextView(this).apply {
            text = "Judul SEO\nDeskripsi produk\nKata kunci\nHashtag\n4 gambar promosi"
            textSize = 14f
        })

        setupLocationListeners()
        setContentView(scroll)
        loadProvinces()
    }

    private fun setRegionItems(
        spinner: Spinner,
        items: List<Region>,
        placeholder: String
    ) {
        val names = listOf(placeholder) + items.map { it.name }
        spinner.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            names
        ).also {
            it.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item
            )
        }
    }

    private fun setupLocationListeners() {
        provinceSpinner.onItemSelectedListener =
            object : AdapterView.OnItemSelectedListener {
                override fun onNothingSelected(parent: AdapterView<*>?) {}

                override fun onItemSelected(
                    parent: AdapterView<*>?,
                    view: android.view.View?,
                    position: Int,
                    id: Long
                ) {
                    if (applyingFavorite) return

                    if (position == 0) {
                        ++regencyRequestId
                        ++districtRequestId
                        regencies = emptyList()
                        districts = emptyList()
                        setRegionItems(
                            regencySpinner,
                            emptyList(),
                            "Pilih provinsi dahulu"
                        )
                        setRegionItems(
                            districtSpinner,
                            emptyList(),
                            "Pilih kota/kabupaten dahulu"
                        )
                        updateLocationStatus()
                        return
                    }

                    loadRegencies(provinces[position - 1].id)
                }
            }

        regencySpinner.onItemSelectedListener =
            object : AdapterView.OnItemSelectedListener {
                override fun onNothingSelected(parent: AdapterView<*>?) {}

                override fun onItemSelected(
                    parent: AdapterView<*>?,
                    view: android.view.View?,
                    position: Int,
                    id: Long
                ) {
                    if (applyingFavorite) return

                    if (position == 0) {
                        ++districtRequestId
                        districts = emptyList()
                        setRegionItems(
                            districtSpinner,
                            emptyList(),
                            "Pilih kota/kabupaten dahulu"
                        )
                        updateLocationStatus()
                        return
                    }

                    loadDistricts(regencies[position - 1].id)
                }
            }

        districtSpinner.onItemSelectedListener =
            object : AdapterView.OnItemSelectedListener {
                override fun onNothingSelected(parent: AdapterView<*>?) {}

                override fun onItemSelected(
                    parent: AdapterView<*>?,
                    view: android.view.View?,
                    position: Int,
                    id: Long
                ) {
                    updateLocationStatus()
                }
            }

        favoriteSpinner.onItemSelectedListener =
            object : AdapterView.OnItemSelectedListener {
                override fun onNothingSelected(parent: AdapterView<*>?) {}

                override fun onItemSelected(
                    parent: AdapterView<*>?,
                    view: android.view.View?,
                    position: Int,
                    id: Long
                ) {
                    if (position > 0 && position <= favorites.size) {
                        applyFavorite(favorites[position - 1])
                    }
                }
            }

        areaInput.addTextChangedListener(
            object : TextWatcher {
                override fun beforeTextChanged(
                    s: CharSequence?,
                    start: Int,
                    count: Int,
                    after: Int
                ) {}

                override fun onTextChanged(
                    s: CharSequence?,
                    start: Int,
                    before: Int,
                    count: Int
                ) {}

                override fun afterTextChanged(s: Editable?) {
                    updateLocationStatus()
                }
            }
        )
    }

    private fun fetchRegions(
        endpoint: String,
        onSuccess: (List<Region>) -> Unit,
        onError: (String) -> Unit
    ) {
        executor.execute {
            var connection: HttpURLConnection? = null

            try {
                connection = URL("$API_BASE/$endpoint").openConnection()
                    as HttpURLConnection
                connection.connectTimeout = 15000
                connection.readTimeout = 15000
                connection.requestMethod = "GET"

                if (connection.responseCode !in 200..299) {
                    throw Exception("HTTP ${connection.responseCode}")
                }

                val response = connection.inputStream.bufferedReader().use {
                    it.readText()
                }

                val json = JSONArray(response)
                val result = mutableListOf<Region>()

                for (i in 0 until json.length()) {
                    val item = json.getJSONObject(i)
                    result.add(
                        Region(
                            item.getString("id"),
                            item.getString("name")
                        )
                    )
                }

                mainHandler.post {
                    if (isFinishing || isDestroyed) return@post
                    onSuccess(result)
                }
            } catch (e: Exception) {
                mainHandler.post {
                    if (isFinishing || isDestroyed) return@post
                    onError(e.message ?: "Koneksi gagal")
                }
            } finally {
                connection?.disconnect()
            }
        }
    }

    private fun loadProvinces() {
        val requestId = ++provinceRequestId

        locationStatus.text = "Sedang memuat data provinsi..."

        fetchRegions(
            "provinces.json",
            { result ->
                if (requestId != provinceRequestId) return@fetchRegions

                provinces = result
                setRegionItems(
                    provinceSpinner,
                    provinces,
                    "Pilih provinsi"
                )
                locationStatus.text =
                    "Data ${provinces.size} provinsi berhasil dimuat."
            },
            { error ->
                if (requestId != provinceRequestId) return@fetchRegions

                locationStatus.text =
                    "Gagal memuat provinsi: $error. Periksa internet."
                setRegionItems(
                    provinceSpinner,
                    emptyList(),
                    "Gagal memuat provinsi"
                )
            }
        )
    }

    private fun selectedProvinceId(): String? =
        provinces.getOrNull(provinceSpinner.selectedItemPosition - 1)?.id

    private fun selectedRegencyId(): String? =
        regencies.getOrNull(regencySpinner.selectedItemPosition - 1)?.id

    private fun loadRegencies(
        provinceId: String,
        selectedId: String? = null,
        onError: ((String) -> Unit)? = null,
        onLoaded: (() -> Unit)? = null
    ) {
        val requestId = ++regencyRequestId
        ++districtRequestId

        regencies = emptyList()
        districts = emptyList()

        setRegionItems(
            regencySpinner,
            emptyList(),
            "Memuat kota/kabupaten..."
        )
        setRegionItems(
            districtSpinner,
            emptyList(),
            "Pilih kota/kabupaten dahulu"
        )

        locationStatus.text = "Memuat kota/kabupaten..."

        fetchRegions(
            "regencies/$provinceId.json",
            { result ->
                if (requestId != regencyRequestId) return@fetchRegions

                if (selectedProvinceId() != provinceId) {
                    onError?.invoke("Pilihan provinsi berubah")
                    return@fetchRegions
                }

                regencies = result
                setRegionItems(
                    regencySpinner,
                    regencies,
                    "Pilih kota/kabupaten"
                )

                if (selectedId == null) {
                    updateLocationStatus()
                    onLoaded?.invoke()
                } else {
                    val index = regencies.indexOfFirst { it.id == selectedId }

                    if (index < 0) {
                        locationStatus.text =
                            "Lokasi favorit tidak ditemukan pada data kota/kabupaten."
                        onError?.invoke(
                            "Kota/kabupaten favorit tidak ditemukan"
                        )
                    } else {
                        regencySpinner.setSelection(index + 1)
                        updateLocationStatus()
                        onLoaded?.invoke()
                    }
                }
            },
            { error ->
                if (requestId != regencyRequestId) return@fetchRegions

                if (selectedProvinceId() != provinceId) {
                    onError?.invoke("Pilihan provinsi berubah")
                    return@fetchRegions
                }

                locationStatus.text =
                    "Gagal memuat kota/kabupaten: $error"
                onError?.invoke(error)
            }
        )
    }

    private fun loadDistricts(
        regencyId: String,
        selectedId: String? = null,
        onError: ((String) -> Unit)? = null,
        onLoaded: (() -> Unit)? = null
    ) {
        val provinceId = selectedProvinceId()
        val requestId = ++districtRequestId

        districts = emptyList()
        setRegionItems(
            districtSpinner,
            emptyList(),
            "Memuat kecamatan..."
        )
        locationStatus.text = "Memuat kecamatan..."

        fetchRegions(
            "districts/$regencyId.json",
            { result ->
                if (requestId != districtRequestId) return@fetchRegions

                if (selectedProvinceId() != provinceId ||
                    selectedRegencyId() != regencyId
                ) {
                    onError?.invoke("Pilihan lokasi berubah")
                    return@fetchRegions
                }

                districts = result
                setRegionItems(
                    districtSpinner,
                    districts,
                    "Pilih kecamatan (opsional)"
                )

                if (selectedId == null) {
                    updateLocationStatus()
                    onLoaded?.invoke()
                } else {
                    val index = districts.indexOfFirst { it.id == selectedId }

                    if (index < 0) {
                        locationStatus.text =
                            "Lokasi favorit tidak ditemukan pada data kecamatan."
                        onError?.invoke(
                            "Kecamatan favorit tidak ditemukan"
                        )
                    } else {
                        districtSpinner.setSelection(index + 1)
                        updateLocationStatus()
                        onLoaded?.invoke()
                    }
                }
            },
            { error ->
                if (requestId != districtRequestId) return@fetchRegions

                if (selectedProvinceId() != provinceId ||
                    selectedRegencyId() != regencyId
                ) {
                    onError?.invoke("Pilihan lokasi berubah")
                    return@fetchRegions
                }

                locationStatus.text = "Gagal memuat kecamatan: $error"
                onError?.invoke(error)
            }
        )
    }

    private fun updateLocationStatus() {
        if (!::locationStatus.isInitialized) return
        if (isFinishing || isDestroyed) return

        val province = provinces.getOrNull(
            provinceSpinner.selectedItemPosition - 1
        )
        val regency = regencies.getOrNull(
            regencySpinner.selectedItemPosition - 1
        )
        val district = districts.getOrNull(
            districtSpinner.selectedItemPosition - 1
        )

        val parts = mutableListOf<String>()
        if (district != null) parts.add(district.name)
        if (regency != null) parts.add(regency.name)
        if (province != null) parts.add(province.name)

        val area = areaInput.text.toString().trim()
        if (area.isNotEmpty()) parts.add(0, area)

        locationStatus.text = if (parts.isEmpty()) {
            "Pilih lokasi target iklan."
        } else {
            "Lokasi target: ${parts.joinToString(", ")}"
        }
    }

    private fun currentFavorite(): Favorite? {
        val province = provinces.getOrNull(
            provinceSpinner.selectedItemPosition - 1
        ) ?: return null

        val regency = regencies.getOrNull(
            regencySpinner.selectedItemPosition - 1
        ) ?: return null

        val district = districts.getOrNull(
            districtSpinner.selectedItemPosition - 1
        )

        return Favorite(
            province.id,
            province.name,
            regency.id,
            regency.name,
            district?.id ?: "",
            district?.name ?: "",
            areaInput.text.toString().trim()
        )
    }

    private fun saveFavorite() {
        val favorite = currentFavorite()

        if (favorite == null) {
            Toast.makeText(
                this,
                "Pilih provinsi dan kota/kabupaten dahulu.",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        val existing = favorites.indexOfFirst {
            it.provinceId == favorite.provinceId &&
            it.regencyId == favorite.regencyId &&
            it.districtId == favorite.districtId &&
            it.area.equals(favorite.area, ignoreCase = true)
        }

        if (existing >= 0) {
            Toast.makeText(
                this,
                "Lokasi tersebut sudah tersimpan.",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        favorites.add(favorite)
        persistFavorites()
        refreshFavoriteSpinner()

        Toast.makeText(
            this,
            "Lokasi favorit berhasil disimpan.",
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun deleteSelectedFavorite() {
        val position = favoriteSpinner.selectedItemPosition

        if (position <= 0 || position > favorites.size) {
            Toast.makeText(
                this,
                "Pilih lokasi favorit yang ingin dihapus.",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        favorites.removeAt(position - 1)
        persistFavorites()
        refreshFavoriteSpinner()

        Toast.makeText(
            this,
            "Lokasi favorit dihapus.",
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun refreshFavoriteSpinner() {
        if (!::favoriteSpinner.isInitialized) return

        val labels = listOf("Pilih lokasi favorit") +
            favorites.map {
                listOfNotNull(
                    it.area.takeIf { value -> value.isNotBlank() },
                    it.district.takeIf { value -> value.isNotBlank() },
                    it.regency,
                    it.province
                ).joinToString(", ")
            }

        favoriteSpinner.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            labels
        ).also {
            it.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item
            )
        }
    }

    private fun persistFavorites() {
        val array = JSONArray()

        favorites.forEach { favorite ->
            val item = JSONObject()
            item.put("provinceId", favorite.provinceId)
            item.put("province", favorite.province)
            item.put("regencyId", favorite.regencyId)
            item.put("regency", favorite.regency)
            item.put("districtId", favorite.districtId)
            item.put("district", favorite.district)
            item.put("area", favorite.area)
            array.put(item)
        }

        preferences.edit()
            .putString(FAVORITES_KEY, array.toString())
            .apply()
    }

    private fun loadFavorites() {
        favorites.clear()

        val saved = preferences.getString(FAVORITES_KEY, "[]") ?: "[]"

        try {
            val array = JSONArray(saved)

            for (i in 0 until array.length()) {
                val item = array.getJSONObject(i)
                favorites.add(
                    Favorite(
                        item.optString("provinceId"),
                        item.optString("province"),
                        item.optString("regencyId"),
                        item.optString("regency"),
                        item.optString("districtId"),
                        item.optString("district"),
                        item.optString("area")
                    )
                )
            }
        } catch (_: Exception) {
            favorites.clear()
        }
    }

    private fun applyFavorite(favorite: Favorite) {
        val provinceIndex = provinces.indexOfFirst {
            it.id == favorite.provinceId
        }

        if (provinceIndex < 0) {
            Toast.makeText(
                this,
                "Data provinsi belum tersedia.",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        val requestId = ++favoriteRequestId
        applyingFavorite = true
        provinceSpinner.setSelection(provinceIndex + 1)

        loadRegencies(
            favorite.provinceId,
            favorite.regencyId,
            onError = { error ->
                if (requestId == favoriteRequestId) {
                    applyingFavorite = false
                    updateLocationStatus()
                    Toast.makeText(
                        this,
                        "Gagal menerapkan lokasi favorit: $error",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        ) {
            if (requestId != favoriteRequestId) {
                return@loadRegencies
            }

            loadDistricts(
                favorite.regencyId,
                favorite.districtId.takeIf { it.isNotBlank() },
                onError = { error ->
                    if (requestId == favoriteRequestId) {
                        applyingFavorite = false
                        updateLocationStatus()
                        Toast.makeText(
                            this,
                            "Gagal menerapkan lokasi favorit: $error",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            ) {
                if (requestId == favoriteRequestId) {
                    if (selectedProvinceId() == favorite.provinceId &&
                        selectedRegencyId() == favorite.regencyId
                    ) {
                        applyingFavorite = false
                        areaInput.setText(favorite.area)
                        updateLocationStatus()
                        Toast.makeText(
                            this,
                            "Lokasi favorit berhasil dipilih.",
                            Toast.LENGTH_SHORT
                        ).show()
                    } else {
                        applyingFavorite = false
                        updateLocationStatus()
                        Toast.makeText(
                            this,
                            "Gagal menerapkan lokasi favorit: pilihan lokasi berubah.",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
        }
    }

    @Deprecated("Using legacy activity result API")
    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?
    ) {
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode == REQUEST_PHOTO && resultCode == RESULT_OK) {
            productPhoto = data?.data
            photoStatus.text =
                if (productPhoto != null) {
                    "Foto produk berhasil dipilih"
                } else {
                    "Foto tidak tersedia"
                }
        }
    }

    override fun onDestroy() {
        executor.shutdown()
        super.onDestroy()
    }
}
