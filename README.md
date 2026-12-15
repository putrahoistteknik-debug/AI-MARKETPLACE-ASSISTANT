# AI Marketplace Assistant

Aplikasi Android untuk menyiapkan materi iklan produk: judul SEO, deskripsi,
kata kunci, hashtag, dan 4 kartu gambar promosi — semuanya dibuat otomatis dari
data produk dan target lokasi.

## Fitur

- Form produk: nama, harga, dan 11 kategori
- Target lokasi bertingkat: provinsi → kota/kabupaten → kecamatan (opsional)
  memakai API [emsifa/api-wilayah-indonesia](https://www.emsifa.com/api-wilayah-indonesia/),
  dengan pilihan nasional eksplisit dan validasi lokasi sebelum generate
- Lokasi favorit: simpan, terapkan ulang, dan hapus (tersimpan di SharedPreferences)
- Pemilihan foto produk dengan pratinjau
- Validasi harga ketat: `Rp15.000`, `27.000`, `1,5 juta`; input ambigu ditolak
  dengan pesan yang jelas dan nominal tidak diubah diam-diam
- Generate konten via **Gemini API** (tier gratis Google AI Studio): judul SEO,
  deskripsi, kata kunci, hashtag. Otomatis kembali ke engine lokal bila API key
  belum diisi, permintaan gagal, atau jawaban Gemini memuat klaim tanpa data
- Engine lokal hanya memakai data yang diisi pengguna; tidak mengarang klaim
  garansi, keamanan, kesehatan, legalitas, kualitas, hasil, promo, atau stok
- Generate 4 kartu gambar promo (gradien + foto produk) siap dipakai untuk unggahan
- Simpan 4 gambar ke Galeri, bagikan lewat Android Sharesheet, dan salin judul,
  deskripsi, kata kunci, serta hashtag
- Pilihan lokasi dan data form tetap tersimpan saat layar diputar

## Arsitektur

| Berkas | Peran |
|---|---|
| `MainActivity.kt` | Semua UI (programatik) dan alur data |
| `ContentGenerator.kt` | Content engine lokal, murni Kotlin tanpa dependensi Android |
| `ClaimGuard.kt` | Menolak klaim Gemini yang tidak ada pada data produk |
| `ContentPipeline.kt` | Memilih Gemini atau engine lokal dan meredaksi rahasia dari error |
| `PriceParser.kt` | Parser/validator harga rupiah yang ketat |
| `LocationSupport.kt` | Validasi lokasi, request id, dan codec lokasi favorit |
| `PromoImageFactory.kt` | Menggambar kartu promo ke `Bitmap` dengan Canvas |
| `PromoExporter.kt` | Simpan ke Galeri, Sharesheet, dan clipboard |
| `PromoFileProvider.kt` | Content provider baca-saja untuk berbagi gambar |
| `SecureKeyStore.kt` | Enkripsi API key dengan Android Keystore |

Alur generate: bila API key tersimpan, `GeminiContentEngine` dipanggil. Jika gagal
(key salah, kuota habis, jaringan putus), aplikasi memakai `ContentGenerator`
dan memberi tahu penyebabnya di bagian hasil.

## API Key Gemini

1. Buka <https://aistudio.google.com/apikey> dan buat API key (tier gratis).
2. Tempel di kolom **API key Gemini** pada aplikasi, lalu tekan **SIMPAN API KEY**.
3. Tekan **GENERATE KONTEN AI**. Status pemakaian Gemini/engine lokal muncul di
   bagian "Hasil Generasi".

Model yang dicoba berurutan: `gemini-2.5-flash`, lalu `gemini-2.0-flash`.

Catatan keamanan: API key disimpan terenkripsi dengan kunci AES-GCM di Android
Keystore. Hanya ciphertext dan IV yang masuk SharedPreferences; nilai lama yang
masih plain text dimigrasikan otomatis lalu dihapus. Jika Keystore tidak tersedia,
nilai plain text lama tetap dihapus dan pengguna perlu memasukkan key kembali.
Aplikasi tidak menampilkan key lengkap, tidak menulisnya ke log, dan meredaksi key
dari pesan error. Untuk distribusi publik yang lebih ketat, pindahkan pemanggilan
Gemini ke backend agar key tidak berada di perangkat pengguna sama sekali.

## Build

Prasyarat: JDK 17 dan Android SDK (platform 35, build-tools 35.0.0).

```bash
./gradlew assembleDebug
```

Hasil APK: `app/build/outputs/apk/debug/app-debug.apk`

Jalankan unit test:

```bash
./gradlew testDebugUnitTest
```

## CI

`.github/workflows/build-apk.yml` menjalankan unit test lalu membangun APK debug
pada setiap push ke `main`, dan mengunggah artifact bernama
`AI-MARKETPLACE-ASSISTANT-DEBUG`.

## Batasan saat ini

- Kualitas konten Gemini bergantung pada kuota dan model yang tersedia untuk key Anda.
- Gambar promo digambar lokal (bukan AI image generator).
- CI hanya menjalankan unit test dan build APK. Penyimpanan ke Galeri, Sharesheet,
  izin Android 6-9, dan tampilan UI tetap perlu diuji manual di perangkat/emulator.
- API key tetap berada di perangkat (terenkripsi). Perangkat yang sudah di-root
  atau dikuasai penyerang masih berpotensi menyalahgunakan key; backend proxy
  tetap disarankan untuk distribusi publik.
