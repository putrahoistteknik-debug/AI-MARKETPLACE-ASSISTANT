package com.devan.marketplace

import android.Manifest
import android.app.Activity
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Typeface
import android.net.Uri
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.widget.*
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

class MainActivity : Activity() {

    data class Region(val id: String, val name: String)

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
    private lateinit var secureKeyStore: SecureKeyStore

    private var productPhoto: Uri? = null
    private var provinces = listOf<Region>()
    private var regencies = listOf<Region>()
    private var districts = listOf<Region>()
    private val favorites = mutableListOf<FavoriteLocation>()
    private val promoImages = mutableListOf<Bitmap>()
    private var lastContent: GeneratedContent? = null
    private var pendingLocation: FavoriteLocation? = null
    private var pendingNational = false
    private var applyingFavorite = false
    private var provinceLoadFinished = false
    private var regencyLoadFinished = true
    private var districtLoadFinished = true
    private val favoriteRequests = RequestGate()
    private val provinceRequests = RequestGate()
    private val regencyRequests = RequestGate()
    private val districtRequests = RequestGate()

    private val executor = Executors.newFixedThreadPool(3)
    private val mainHandler = Handler(Looper.getMainLooper())

    companion object {
        private const val REQUEST_PHOTO = 1001
        private const val REQUEST_WRITE_STORAGE = 1002
        private const val PREFS_NAME = "ai_marketplace_preferences"
        private const val FAVORITES_KEY = "favorite_locations"
        private const val NATIONAL_LABEL = "Seluruh Indonesia (nasional)"
        private const val API_BASE =
            "https://www.emsifa.com/api-wilayah-indonesia/api"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        preferences = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        secureKeyStore = SecureKeyStore(preferences)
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
        setProvinceItems("Memuat provinsi...")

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

        apiKeyInput = field("API key Gemini baru (opsional)")
        apiKeyInput.inputType =
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD

        addButton("SIMPAN API KEY") { saveApiKey() }
        addButton("HAPUS API KEY") { clearApiKey() }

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

        heading("6. SIMPAN & BAGIKAN")
        addButton("SIMPAN 4 GAMBAR") { savePromoImages() }
        addButton("BAGIKAN GAMBAR") { sharePromoImages() }
        addButton("SALIN JUDUL") { copyLastText("Judul") { it.title } }
        addButton("SALIN DESKRIPSI") { copyLastText("Deskripsi") { it.description } }
        addButton("SALIN KATA KUNCI") {
            copyLastText("Kata kunci") { PromoShareText.keywords(it) }
        }
        addButton("SALIN HASHTAG") {
            copyLastText("Hashtag") { PromoShareText.hashtags(it) }
        }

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

        pendingNational = state.getBoolean("locationNational", false)

        val provinceId = state.getString("locationProvinceId")
        val regencyId = state.getString("locationRegencyId")
        if (!provinceId.isNullOrBlank() && !regencyId.isNullOrBlank()) {
            pendingLocation = FavoriteLocation(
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
        outState.putBoolean("locationNational", isNationalSelected())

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

    private fun currentLocationState(): LocationState {
        val national = isNationalSelected()
        val province = if (national) null else selectedProvince()
        val regency = if (national) null else selectedRegency()
        val district = if (national) null else selectedDistrict()

        return LocationState(
            provinceLoading = !provinceLoadFinished,
            regencyLoading = !national && !regencyLoadFinished,
            districtLoading = !national && !districtLoadFinished,
            national = national,
            provinceName = province?.name,
            regencyName = regency?.name,
            districtName = district?.name,
            area = areaInput.text.toString().trim()
        )
    }

    private fun generateContent() {
        val name = productName.text.toString().trim()
        if (name.isEmpty()) {
            Toast.makeText(this, "Isi nama produk dahulu.", Toast.LENGTH_SHORT).show()
            return
        }

        val locationState = currentLocationState()
        val location = when (val validation = LocationValidator.validate(locationState)) {
            is LocationValidation.Loading -> {
                Toast.makeText(this, validation.message, Toast.LENGTH_SHORT).show()
                locationStatus.text = validation.message
                return
            }
            is LocationValidation.Incomplete -> {
                Toast.makeText(this, validation.message, Toast.LENGTH_SHORT).show()
                locationStatus.text = validation.message
                return
            }
            is LocationValidation.Ready -> validation.label
        }

        val priceRaw = productPrice.text.toString().trim()
        val normalizedPrice = if (priceRaw.isEmpty()) {
            ""
        } else {
            when (val parsed = PriceParser.parse(priceRaw)) {
                is PriceParseResult.Valid -> PriceParser.format(parsed.amount)
                is PriceParseResult.Invalid -> {
                    productPrice.error = parsed.reason
                    val message = "Harga tidak valid: ${parsed.reason}"
                    resultMeta.text = message
                    Toast.makeText(this, message, Toast.LENGTH_LONG).show()
                    return
                }
            }
        }
        productPrice.error = null

        val input = ProductInput(
            name = name,
            price = normalizedPrice,
            category = category.selectedItem?.toString() ?: "Lainnya",
            location = location
        )
        val apiKey = secureKeyStore.getApiKey().trim()

        generateButton.isEnabled = false
        resultMeta.text = if (apiKey.isEmpty()) {
            "Membuat konten dengan engine lokal..."
        } else {
            "Menghubungi Gemini API..."
        }

        val photo = productPhoto
        executor.execute {
            val outcome = ContentPipeline.generate(input, apiKey) {
                GeminiContentEngine(apiKey).generate(it)
            }
            val content = outcome.content

            val priceLine = ContentGenerator.formatPrice(input.price) ?: ""
            val source = photo?.let { decodeBitmap(it, 640) }
            val images = try {
                PromoImageFactory.createSet(
                    headlines = content.promoHeadlines,
                    productName = input.name,
                    priceLine = priceLine,
                    locationLine = input.location,
                    photo = source
                )
            } catch (_: Exception) {
                emptyList()
            }

            mainHandler.post {
                if (isFinishing || isDestroyed) return@post
                generateButton.isEnabled = true

                if (!GenerationGuard.isStillValid(locationState, currentLocationState())) {
                    val message =
                        "Lokasi berubah saat konten dibuat. Silakan generate ulang."
                    resultMeta.text = message
                    Toast.makeText(this, message, Toast.LENGTH_LONG).show()
                    return@post
                }

                renderContent(content, images, outcome.note)
            }
        }
    }

    private fun saveApiKey() {
        val key = apiKeyInput.text.toString().trim()

        if (key.isEmpty()) {
            val message = if (secureKeyStore.hasApiKey()) {
                "API key tidak diubah. Tekan HAPUS API KEY untuk menghapus."
            } else {
                "Masukkan API key terlebih dahulu."
            }
            Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
            return
        }

        val saved = secureKeyStore.saveApiKey(key)
        if (saved) {
            apiKeyInput.setText("")
        }
        updateApiStatus()

        Toast.makeText(
            this,
            if (saved) {
                "API key disimpan terenkripsi (Android Keystore)."
            } else {
                "Gagal menyimpan API key dengan aman. Engine lokal tetap dipakai."
            },
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun clearApiKey() {
        secureKeyStore.saveApiKey("")
        apiKeyInput.setText("")
        updateApiStatus()
        Toast.makeText(this, "API key dihapus.", Toast.LENGTH_SHORT).show()
    }

    private fun updateApiStatus() {
        if (!::apiStatus.isInitialized) return

        apiStatus.text = if (secureKeyStore.hasApiKey()) {
            "API key tersimpan terenkripsi dengan Android Keystore. " +
                "Gemini dipakai saat generate."
        } else {
            "Belum ada API key. Engine lokal dipakai sebagai cadangan."
        }
    }

    private fun renderContent(
        content: GeneratedContent,
        images: List<Bitmap>,
        note: String
    ) {
        lastContent = content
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

    private fun setProvinceItems(placeholder: String) {
        val names = listOf(placeholder, NATIONAL_LABEL) + provinces.map { it.name }
        provinceSpinner.adapter = ArrayAdapter(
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
        provinceSpinner.setOnTouchListener { _, _ ->
            cancelFavoriteForUser()
            false
        }
        regencySpinner.setOnTouchListener { _, _ ->
            cancelFavoriteForUser()
            false
        }
        districtSpinner.setOnTouchListener { _, _ ->
            cancelFavoriteForUser()
            false
        }
        favoriteSpinner.setOnTouchListener { _, _ ->
            cancelFavoriteForUser()
            false
        }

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
                    if (!provinceLoadFinished) return

                    if (position == 0) {
                        regencyRequests.invalidate()
                        districtRequests.invalidate()
                        regencies = emptyList()
                        districts = emptyList()
                        regencyLoadFinished = true
                        districtLoadFinished = true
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

                    if (position == 1) {
                        regencyRequests.invalidate()
                        districtRequests.invalidate()
                        regencies = emptyList()
                        districts = emptyList()
                        regencyLoadFinished = true
                        districtLoadFinished = true
                        setRegionItems(
                            regencySpinner,
                            emptyList(),
                            "Tidak perlu untuk lokasi nasional"
                        )
                        setRegionItems(
                            districtSpinner,
                            emptyList(),
                            "Tidak perlu untuk lokasi nasional"
                        )
                        updateLocationStatus()
                        return
                    }

                    val province = provinces.getOrNull(position - 2)
                    if (province == null) {
                        updateLocationStatus()
                        return
                    }

                    loadRegencies(province.id)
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
                        districtRequests.invalidate()
                        districts = emptyList()
                        districtLoadFinished = true
                        setRegionItems(
                            districtSpinner,
                            emptyList(),
                            "Pilih kota/kabupaten dahulu"
                        )
                        updateLocationStatus()
                        return
                    }

                    val regency = regencies.getOrNull(position - 1)
                    if (regency == null) {
                        updateLocationStatus()
                        return
                    }

                    loadDistricts(regency.id)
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

        productPrice.addTextChangedListener(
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
                    productPrice.error = null
                }
            }
        )
    }

    private fun cancelFavoriteForUser() {
        if (applyingFavorite) {
            favoriteRequests.invalidate()
            applyingFavorite = false
        }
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
        val requestId = provinceRequests.begin()
        provinceLoadFinished = false

        locationStatus.text = "Sedang memuat data provinsi..."

        fetchRegions(
            "provinces.json",
            { !provinceRequests.isCurrent(requestId) },
            { result ->
                if (!provinceRequests.isCurrent(requestId)) return@fetchRegions

                val keepNational = pendingNational || isNationalSelected()
                provinces = result
                provinceLoadFinished = true
                setProvinceItems("Pilih provinsi")

                if (keepNational) {
                    provinceSpinner.setSelection(1)
                }
                pendingNational = false

                locationStatus.text =
                    "Data ${provinces.size} provinsi berhasil dimuat."

                pendingLocation?.let { favorite ->
                    pendingLocation = null
                    applyFavorite(favorite, silent = true)
                    return@fetchRegions
                }

                updateLocationStatus()
            },
            { error ->
                if (!provinceRequests.isCurrent(requestId)) return@fetchRegions

                provinces = emptyList()
                provinceLoadFinished = true
                setProvinceItems("Gagal memuat provinsi")
                locationStatus.text =
                    "Gagal memuat provinsi: $error. Periksa internet."

                if (pendingNational) {
                    provinceSpinner.setSelection(1)
                    pendingNational = false
                }
                updateLocationStatus()
            }
        )
    }

    private fun selectedProvince(): Region? =
        provinces.getOrNull(provinceSpinner.selectedItemPosition - 2)

    private fun selectedRegency(): Region? =
        regencies.getOrNull(regencySpinner.selectedItemPosition - 1)

    private fun selectedDistrict(): Region? =
        districts.getOrNull(districtSpinner.selectedItemPosition - 1)

    private fun isNationalSelected(): Boolean =
        provinceSpinner.selectedItemPosition == 1

    private fun selectedProvinceId(): String? = selectedProvince()?.id

    private fun selectedRegencyId(): String? = selectedRegency()?.id

    private fun loadRegencies(
        provinceId: String,
        selectedId: String? = null,
        onError: ((String) -> Unit)? = null,
        onLoaded: (() -> Unit)? = null
    ) {
        val requestId = regencyRequests.begin()
        districtRequests.invalidate()
        regencyLoadFinished = false
        districtLoadFinished = true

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
            { !regencyRequests.isCurrent(requestId) },
            { result ->
                if (!regencyRequests.isCurrent(requestId)) return@fetchRegions

                if (selectedProvinceId() != provinceId ||
                    isNationalSelected()
                ) {
                    regencyLoadFinished = true
                    onError?.invoke("Pilihan provinsi berubah")
                    return@fetchRegions
                }

                regencies = result
                regencyLoadFinished = true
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
                if (!regencyRequests.isCurrent(requestId)) return@fetchRegions

                if (selectedProvinceId() != provinceId ||
                    isNationalSelected()
                ) {
                    regencyLoadFinished = true
                    onError?.invoke("Pilihan provinsi berubah")
                    return@fetchRegions
                }

                regencies = emptyList()
                regencyLoadFinished = true
                setRegionItems(
                    regencySpinner,
                    emptyList(),
                    "Gagal memuat kota/kabupaten"
                )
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
        val requestId = districtRequests.begin()
        districtLoadFinished = false

        districts = emptyList()
        setRegionItems(
            districtSpinner,
            emptyList(),
            "Memuat kecamatan..."
        )
        locationStatus.text = "Memuat kecamatan..."

        fetchRegions(
            "districts/$regencyId.json",
            { !districtRequests.isCurrent(requestId) },
            { result ->
                if (!districtRequests.isCurrent(requestId)) return@fetchRegions

                if (selectedProvinceId() != provinceId ||
                    selectedRegencyId() != regencyId ||
                    isNationalSelected()
                ) {
                    districtLoadFinished = true
                    onError?.invoke("Pilihan lokasi berubah")
                    return@fetchRegions
                }

                districts = result
                districtLoadFinished = true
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
                if (!districtRequests.isCurrent(requestId)) return@fetchRegions

                if (selectedProvinceId() != provinceId ||
                    selectedRegencyId() != regencyId ||
                    isNationalSelected()
                ) {
                    districtLoadFinished = true
                    onError?.invoke("Pilihan lokasi berubah")
                    return@fetchRegions
                }

                districts = emptyList()
                districtLoadFinished = true
                setRegionItems(
                    districtSpinner,
                    emptyList(),
                    "Kecamatan gagal dimuat (opsional)"
                )
                locationStatus.text = "Gagal memuat kecamatan: $error"
                onError?.invoke(error)
            }
        )
    }

    private fun updateLocationStatus() {
        if (!::locationStatus.isInitialized) return
        if (isFinishing || isDestroyed) return

        locationStatus.text = when (val validation =
            LocationValidator.validate(currentLocationState())
        ) {
            is LocationValidation.Loading -> validation.message
            is LocationValidation.Incomplete -> validation.message
            is LocationValidation.Ready -> "Lokasi target: ${validation.label}"
        }
    }

    private fun currentFavorite(): FavoriteLocation? {
        val province = selectedProvince() ?: return null
        val regency = selectedRegency() ?: return null
        val district = selectedDistrict()

        return FavoriteLocation(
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

        if (FavoriteRules.isDuplicate(favorites, favorite)) {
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
            favorites.map { it.label() }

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
        preferences.edit()
            .putString(FAVORITES_KEY, FavoriteCodec.encode(favorites))
            .apply()
    }

    private fun loadFavorites() {
        val saved = preferences.getString(FAVORITES_KEY, "[]") ?: "[]"
        favorites.clear()
        favorites.addAll(FavoriteCodec.decode(saved))
    }

    private fun applyFavorite(favorite: FavoriteLocation, silent: Boolean = false) {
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

        val requestId = favoriteRequests.begin()
        applyingFavorite = true
        provinceSpinner.setSelection(provinceIndex + 2)

        loadRegencies(
            favorite.provinceId,
            favorite.regencyId,
            onError = { error ->
                if (favoriteRequests.isCurrent(requestId)) {
                    finishFavoriteApplication(
                        "Gagal menerapkan lokasi favorit: $error",
                        silent
                    )
                }
            }
        ) {
            if (!favoriteRequests.isCurrent(requestId)) {
                return@loadRegencies
            }

            loadDistricts(
                favorite.regencyId,
                favorite.districtId.takeIf { it.isNotBlank() },
                onError = { error ->
                    if (favoriteRequests.isCurrent(requestId)) {
                        if (selectedProvinceId() == favorite.provinceId &&
                            selectedRegencyId() == favorite.regencyId
                        ) {
                            areaInput.setText(favorite.area)
                            finishFavoriteApplication(
                                "Lokasi favorit diterapkan tanpa kecamatan: $error",
                                silent
                            )
                        } else {
                            finishFavoriteApplication(
                                "Gagal menerapkan lokasi favorit: $error",
                                silent
                            )
                        }
                    }
                }
            ) {
                if (favoriteRequests.isCurrent(requestId)) {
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

    private fun savePromoImages() {
        if (promoImages.isEmpty()) {
            Toast.makeText(
                this,
                "Buat konten dan gambar promosi terlebih dahulu.",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        if (Build.VERSION.SDK_INT <= 28 &&
            checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(
                arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE),
                REQUEST_WRITE_STORAGE
            )
            return
        }

        performSavePromoImages()
    }

    private fun performSavePromoImages() {
        val images = promoImages.toList()
        if (images.isEmpty()) return

        val baseName = lastContent?.title ?: productName.text.toString()
        Toast.makeText(this, "Menyimpan gambar...", Toast.LENGTH_SHORT).show()

        executor.execute {
            val outcome = PromoExporter.saveImages(this, images, baseName)
            mainHandler.post {
                if (isFinishing || isDestroyed) return@post
                Toast.makeText(
                    this,
                    outcome.message(),
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun sharePromoImages() {
        if (promoImages.isEmpty()) {
            Toast.makeText(
                this,
                "Buat konten dan gambar promosi terlebih dahulu.",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        val images = promoImages.toList()
        val baseName = lastContent?.title ?: productName.text.toString()
        val title = lastContent?.title ?: ""

        executor.execute {
            val uris = PromoExporter.createShareUris(this, images, baseName)
            mainHandler.post {
                if (isFinishing || isDestroyed) return@post

                if (uris.isEmpty()) {
                    Toast.makeText(
                        this,
                        "Gambar gagal disiapkan untuk dibagikan.",
                        Toast.LENGTH_SHORT
                    ).show()
                    return@post
                }

                if (!PromoExporter.launchShare(this, uris, title)) {
                    Toast.makeText(
                        this,
                        "Tidak ada aplikasi yang bisa membagikan gambar.",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    private fun copyLastText(
        label: String,
        selector: (GeneratedContent) -> String
    ) {
        val content = lastContent
        if (content == null) {
            Toast.makeText(
                this,
                "Buat konten terlebih dahulu.",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        val value = selector(content)
        val copied = PromoExporter.copyText(this, label, value)
        Toast.makeText(
            this,
            if (copied) "$label disalin." else "$label tidak bisa disalin.",
            Toast.LENGTH_SHORT
        ).show()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)

        if (requestCode == REQUEST_WRITE_STORAGE) {
            val granted = grantResults.isNotEmpty() &&
                grantResults[0] == PackageManager.PERMISSION_GRANTED
            if (granted) {
                performSavePromoImages()
            } else {
                Toast.makeText(
                    this,
                    "Izin penyimpanan ditolak. Gambar tidak bisa disimpan ke Galeri.",
                    Toast.LENGTH_LONG
                ).show()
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
