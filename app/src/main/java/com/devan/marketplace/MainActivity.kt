package com.devan.marketplace

import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Typeface
import android.net.Uri
import android.text.Editable
import android.text.InputType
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
    private lateinit var photoPreview: ImageView
    private lateinit var apiKeyInput: EditText
    private lateinit var apiStatus: TextView
    private lateinit var generateButton: Button
    private lateinit var resultTitle: TextView
    private lateinit var resultMeta: TextView
    private lateinit var resultDescription: TextView
    private lateinit var resultKeywords: TextView
    private lateinit var resultHashtags: TextView
    private lateinit var promoRow: LinearLayout

    private var productPhoto: Uri? = null
    private var provinces = listOf<Region>()
    private var regencies = listOf<Region>()
    private var districts = listOf<Region>()
    private val favorites = mutableListOf<Favorite>()
    private val promoImages = mutableListOf<Bitmap>()
    private var pendingLocation: Favorite? = null
    private var applyingFavorite = false
    @Volatile private var favoriteRequestId = 0
    @Volatile private var provinceRequestId = 0
    @Volatile private var regencyRequestId = 0
    @Volatile private var districtRequestId = 0

    private val executor = Executors.newFixedThreadPool(3)
    private val mainHandler = Handler(Looper.getMainLooper())

    companion object {
        private const val REQUEST_PHOTO = 1001
        private const val PREFS_NAME = "ai_marketplace_preferences"
        private const val FAVORITES_KEY = "favorite_locations"
        private const val GEMINI_KEY = "gemini_api_key"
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

        photoPreview = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            visibility = ImageView.GONE
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(180)
            )
            setPadding(0, dp(10), 0, 0)
        }
        root.addView(photoPreview)

        photoStatus = TextView(this).apply {
            text = "Belum ada foto produk"
            textSize = 13f
        }
        root.addView(photoStatus)

        heading("4. AI CONTENT GENERATOR")
        root.addView(TextView(this).apply {
            text = "Dapatkan API key gratis di aistudio.google.com/apikey, lalu " +
                "tempel di bawah. Tanpa key, engine lokal tetap dipakai."
            textSize = 13f
            setPadding(0, 0, 0, 8)
        })

        apiKeyInput = field("API key Gemini (opsional)")
        apiKeyInput.inputType =
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        apiKeyInput.setText(preferences.getString(GEMINI_KEY, ""))

        addButton("SIMPAN API KEY") { saveApiKey() }

        apiStatus = TextView(this).apply {
            textSize = 13f
            setPadding(0, 8, 0, 8)
        }
        root.addView(apiStatus)
        updateApiStatus()

        generateButton = Button(this).apply {
            text = "GENERATE KONTEN AI"
            setOnClickListener { generateContent() }
        }
        root.addView(generateButton)

        root.addView(TextView(this).apply {
            text = "Gemini membuat judul, deskripsi, kata kunci, dan hashtag. " +
                "4 kartu promo digambar lokal dari data produk."
            textSize = 13f
            setPadding(0, 12, 0, 12)
        })

        heading("5. HASIL GENERASI")
        resultTitle = TextView(this).apply {
            text = "Judul SEO akan tampil di sini."
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
        }
        root.addView(resultTitle)

        resultMeta = TextView(this).apply {
            text = "Isi data produk lalu tekan GENERATE KONTEN AI."
            textSize = 13f
            setPadding(0, 8, 0, 8)
        }
        root.addView(resultMeta)

        resultDescription = TextView(this).apply {
            textSize = 14f
            setTextIsSelectable(true)
        }
        root.addView(resultDescription)

        resultKeywords = TextView(this).apply {
            textSize = 13f
            setPadding(0, 10, 0, 4)
        }
        root.addView(resultKeywords)

        resultHashtags = TextView(this).apply {
            textSize = 13f
            setPadding(0, 4, 0, 10)
        }
        root.addView(resultHashtags)

        root.addView(TextView(this).apply {
            text = "4 gambar promosi"
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            setPadding(0, 6, 0, 6)
        })

        promoRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        val promoScroll = HorizontalScrollView(this)
        promoScroll.addView(promoRow)
        root.addView(promoScroll)

        setupLocationListeners()
        restoreState(savedInstanceState)
        setContentView(scroll)
        loadProvinces()
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun restoreState(state: Bundle?) {
        if (state == null) return

        productName.setText(state.getString("productName", ""))
        productPrice.setText(state.getString("productPrice", ""))
        category.setSelection(state.getInt("categoryIndex", 0))
        areaInput.setText(state.getString("area", ""))

        val photo = state.getString("photoUri")
        if (!photo.isNullOrBlank()) {
            showPhoto(Uri.parse(photo))
        }

        val provinceId = state.getString("locationProvinceId")
        val regencyId = state.getString("locationRegencyId")
        if (!provinceId.isNullOrBlank() && !regencyId.isNullOrBlank()) {
            pendingLocation = Favorite(
                provinceId,
                "",
                regencyId,
                "",
                state.getString("locationDistrictId") ?: "",
                "",
                state.getString("area", "") ?: ""
            )
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)

        if (!::productName.isInitialized) return

        outState.putString("productName", productName.text.toString())
        outState.putString("productPrice", productPrice.text.toString())
        outState.putInt("categoryIndex", category.selectedItemPosition)
        outState.putString("area", areaInput.text.toString())
        productPhoto?.let { outState.putString("photoUri", it.toString()) }

        val favorite = currentFavorite()
        if (favorite != null) {
            outState.putString("locationProvinceId", favorite.provinceId)
            outState.putString("locationRegencyId", favorite.regencyId)
            outState.putString("locationDistrictId", favorite.districtId)
        }
    }

    private fun showPhoto(uri: Uri) {
        productPhoto = uri
        val bitmap = decodeBitmap(uri, 512)

        if (bitmap == null) {
            photoPreview.setImageDrawable(null)
            photoPreview.visibility = ImageView.GONE
            photoStatus.text = "Foto tidak bisa dibaca"
            return
        }

        photoPreview.setImageBitmap(bitmap)
        photoPreview.visibility = ImageView.VISIBLE
        photoStatus.text = "Foto produk berhasil dipilih"
    }

    private fun decodeBitmap(uri: Uri, maxSize: Int): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }

            var sample = 1
            while (bounds.outWidth > 0 && bounds.outHeight > 0 &&
                (bounds.outWidth / sample > maxSize || bounds.outHeight / sample > maxSize)
            ) {
                sample *= 2
            }

            val options = BitmapFactory.Options().apply { inSampleSize = sample }
            contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, options)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun locationLabel(): String {
        val province = provinces.getOrNull(provinceSpinner.selectedItemPosition - 1)
        val regency = regencies.getOrNull(regencySpinner.selectedItemPosition - 1)
        val district = districts.getOrNull(districtSpinner.selectedItemPosition - 1)

        val parts = mutableListOf<String>()
        val area = areaInput.text.toString().trim()
        if (area.isNotEmpty()) parts.add(area)
        if (district != null) parts.add(district.name)
        if (regency != null) parts.add(regency.name)
        if (province != null) parts.add(province.name)

        return if (parts.isEmpty()) "Seluruh Indonesia" else parts.joinToString(", ")
    }

    private fun generateContent() {
        val name = productName.text.toString().trim()
        if (name.isEmpty()) {
            Toast.makeText(this, "Isi nama produk dahulu.", Toast.LENGTH_SHORT).show()
            return
        }

        val input = ProductInput(
            name = name,
            price = productPrice.text.toString().trim(),
            category = category.selectedItem?.toString() ?: "Lainnya",
            location = locationLabel()
        )
        val apiKey = preferences.getString(GEMINI_KEY, "").orEmpty().trim()

        generateButton.isEnabled = false
        resultMeta.text = if (apiKey.isEmpty()) {
            "Membuat konten dengan engine lokal..."
        } else {
            "Menghubungi Gemini API..."
        }

        val photo = productPhoto
        executor.execute {
            val localContent = ContentGenerator.generate(input)
            var content = localContent
            var note = "Konten dibuat dengan engine lokal (tanpa API key)."

            if (apiKey.isNotEmpty()) {
                content = try {
                    val generated = GeminiContentEngine(apiKey).generate(input)
                    note = "Konten dibuat dengan Gemini API."
                    generated
                } catch (error: Exception) {
                    note = "Gemini gagal: ${shortError(error)}. Memakai engine lokal."
                    localContent
                }
            }

            val priceLine = ContentGenerator.formatPrice(input.price) ?: ""
            val source = photo?.let { decodeBitmap(it, 640) }
            val images = PromoImageFactory.createSet(
                headlines = content.promoHeadlines,
                productName = input.name,
                priceLine = priceLine,
                locationLine = input.location,
                photo = source
            )

            mainHandler.post {
                if (isFinishing || isDestroyed) return@post
                generateButton.isEnabled = true
                renderContent(content, images, note)
            }
        }
    }

    private fun shortError(error: Exception): String {
        val message = error.message ?: error.javaClass.simpleName
        return if (message.length <= 120) message else message.take(117) + "\u2026"
    }

    private fun saveApiKey() {
        val key = apiKeyInput.text.toString().trim()
        preferences.edit().putString(GEMINI_KEY, key).apply()
        updateApiStatus()

        Toast.makeText(
            this,
            if (key.isEmpty()) "API key dihapus." else "API key disimpan.",
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun updateApiStatus() {
        if (!::apiStatus.isInitialized) return

        val key = preferences.getString(GEMINI_KEY, "").orEmpty().trim()
        apiStatus.text = if (key.isEmpty()) {
            "Belum ada API key. Engine lokal dipakai sebagai cadangan."
        } else {
            "API key tersimpan (${maskedKey(key)}). Gemini dipakai saat generate."
        }
    }

    private fun maskedKey(key: String): String {
        if (key.length <= 8) return "\u2022\u2022\u2022\u2022"
        return key.take(4) + "\u2022\u2022\u2022\u2022" + key.takeLast(4)
    }

    private fun renderContent(
        content: GeneratedContent,
        images: List<Bitmap>,
        note: String
    ) {
        resultTitle.text = content.title
        resultMeta.text = note
        resultDescription.text = content.description
        resultKeywords.text = "Kata kunci: " + content.keywords.joinToString(", ")
        resultHashtags.text = "Hashtag: " + content.hashtags.joinToString(" ")

        promoImages.clear()
        promoRow.removeAllViews()

        images.forEachIndexed { index, bitmap ->
            promoImages.add(bitmap)
            promoRow.addView(ImageView(this).apply {
                setImageBitmap(bitmap)
                scaleType = ImageView.ScaleType.CENTER_CROP
                contentDescription = "Gambar promosi ${index + 1}"
                layoutParams = LinearLayout.LayoutParams(dp(150), dp(150)).apply {
                    setMargins(0, 0, dp(10), 0)
                }
            })
        }

        Toast.makeText(this, "Konten berhasil dibuat.", Toast.LENGTH_SHORT).show()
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
        isStale: () -> Boolean,
        onSuccess: (List<Region>) -> Unit,
        onError: (String) -> Unit
    ) {
        executor.execute {
            if (isStale()) return@execute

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
                    if (isStale()) return@post
                    onSuccess(result)
                }
            } catch (e: Exception) {
                mainHandler.post {
                    if (isFinishing || isDestroyed) return@post
                    if (isStale()) return@post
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
            { requestId != provinceRequestId },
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

                pendingLocation?.let { favorite ->
                    pendingLocation = null
                    applyFavorite(favorite, silent = true)
                }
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
            { requestId != regencyRequestId },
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
            { requestId != districtRequestId },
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

    private fun applyFavorite(favorite: Favorite, silent: Boolean = false) {
        val provinceIndex = provinces.indexOfFirst {
            it.id == favorite.provinceId
        }

        if (provinceIndex < 0) {
            resetFavoriteSelection()
            if (!silent) {
                Toast.makeText(
                    this,
                    "Data provinsi belum tersedia.",
                    Toast.LENGTH_SHORT
                ).show()
            }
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
                    finishFavoriteApplication(
                        "Gagal menerapkan lokasi favorit: $error",
                        silent
                    )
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
                        finishFavoriteApplication(
                            "Gagal menerapkan lokasi favorit: $error",
                            silent
                        )
                    }
                }
            ) {
                if (requestId == favoriteRequestId) {
                    if (selectedProvinceId() == favorite.provinceId &&
                        selectedRegencyId() == favorite.regencyId
                    ) {
                        areaInput.setText(favorite.area)
                        finishFavoriteApplication(
                            "Lokasi favorit berhasil dipilih.",
                            silent
                        )
                    } else {
                        finishFavoriteApplication(
                            "Gagal menerapkan lokasi favorit: pilihan lokasi berubah.",
                            silent
                        )
                    }
                }
            }
        }
    }

    private fun finishFavoriteApplication(message: String, silent: Boolean) {
        applyingFavorite = false
        updateLocationStatus()
        resetFavoriteSelection()

        if (!silent) {
            Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
        }
    }

    private fun resetFavoriteSelection() {
        if (::favoriteSpinner.isInitialized) {
            favoriteSpinner.setSelection(0)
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
            val uri = data?.data
            if (uri == null) {
                productPhoto = null
                photoPreview.setImageDrawable(null)
                photoPreview.visibility = ImageView.GONE
                photoStatus.text = "Foto tidak tersedia"
            } else {
                showPhoto(uri)
            }
        }
    }

    override fun onDestroy() {
        executor.shutdown()
        super.onDestroy()
    }
}
