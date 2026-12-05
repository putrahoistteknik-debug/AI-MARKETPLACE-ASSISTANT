package com.devan.marketplace

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.view.Gravity
import android.widget.*

class MainActivity : Activity() {

    private lateinit var productName: EditText
    private lateinit var productPrice: EditText
    private lateinit var productLocation: EditText
    private lateinit var category: Spinner
    private lateinit var photoStatus: TextView

    private var productPhoto: Uri? = null

    companion object {
        private const val REQUEST_PHOTO = 1001
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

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
                singleLine = true
            }
            root.addView(edit)
            return edit
        }

        heading("AI MARKETPLACE", 27f)

        root.addView(TextView(this).apply {
            text = "UNIVERSAL PRODUCT CONTENT STUDIO"
            textSize = 12f
        })

        heading("1. INFORMASI PRODUK")

        productName = field("Nama produk")
        productPrice = field("Harga produk")
        productLocation = field("Kota target")

        heading("Kategori Produk")

        category = Spinner(this)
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
        root.addView(category)

        heading("2. FOTO PRODUK")

        root.addView(Button(this).apply {
            text = "PILIH FOTO PRODUK"
            setOnClickListener {
                val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
                    type = "image/*"
                }
                startActivityForResult(intent, REQUEST_PHOTO)
            }
        })

        photoStatus = TextView(this).apply {
            text = "Belum ada foto produk"
            textSize = 13f
        }
        root.addView(photoStatus)

        heading("3. AI CONTENT GENERATOR")

        root.addView(Button(this).apply {
            text = "GENERATE KONTEN AI"
            isEnabled = false
        })

        root.addView(TextView(this).apply {
            text = "AI Engine dan Image Generator belum diintegrasikan."
            textSize = 13f
            setPadding(0, 12, 0, 12)
        })

        heading("4. HASIL GENERASI")

        root.addView(TextView(this).apply {
            text = "Judul SEO\nDeskripsi produk\nKata kunci\nHashtag\n4 gambar promosi"
            textSize = 14f
        })

        setContentView(scroll)
    }

    @Deprecated("Using legacy activity result API")
    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?
    ) {
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode == REQUEST_PHOTO &&
            resultCode == RESULT_OK
        ) {
            productPhoto = data?.data
            photoStatus.text =
                if (productPhoto != null)
                    "Foto produk berhasil dipilih"
                else
                    "Foto tidak tersedia"
        }
    }
}
