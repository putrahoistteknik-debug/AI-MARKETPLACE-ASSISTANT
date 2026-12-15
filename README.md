# AI Marketplace Assistant

Aplikasi Android untuk menyiapkan materi iklan produk: judul SEO, deskripsi,
kata kunci, hashtag, dan 4 kartu gambar promosi — semuanya dibuat otomatis dari
data produk dan target lokasi.

## Fitur

- Form produk: nama, harga, dan 11 kategori
- Target lokasi bertingkat: provinsi → kota/kabupaten → kecamatan (opsional)
  memakai API [emsifa/api-wilayah-indonesia](https://www.emsifa.com/api-wilayah-indonesia/)
- Lokasi favorit: simpan, terapkan ulang, dan hapus (tersimpan di SharedPreferences)
- Pemilihan foto produk dengan pratinjau
- Generate konten via **Gemini API** (tier gratis Google AI Studio): judul SEO,
  deskripsi, kata kunci, hashtag. Otomatis kembali ke engine lokal bila API key
  belum diisi atau permintaan gagal
- Generate 4 kartu gambar promo (gradien + foto produk) siap dipakai untuk unggahan
- Pilihan lokasi dan data form tetap tersimpan saat layar diputar

## Arsitektur

| Berkas | Peran |
|---|---|
| `MainActivity.kt` | Semua UI (programatik) dan alur data |
| `ContentGenerator.kt` | Content engine lokal, murni Kotlin tanpa dependensi Android |
| `GeminiContentEngine.kt` | Klien REST Gemini (`generateContent`) dengan `responseSchema` JSON |
| `PromoImageFactory.kt` | Menggambar kartu promo ke `Bitmap` dengan Canvas |

Alur generate: bila API key tersimpan, `GeminiContentEngine` dipanggil. Jika gagal
(key salah, kuota habis, jaringan putus), aplikasi memakai `ContentGenerator`
dan memberi tahu penyebabnya di bagian hasil.

## API Key Gemini

1. Buka <https://aistudio.google.com/apikey> dan buat API key (tier gratis).
2. Tempel di kolom **API key Gemini** pada aplikasi, lalu tekan **SIMPAN API KEY**.
3. Tekan **GENERATE KONTEN AI**. Status pemakaian Gemini/engine lokal muncul di
   bagian "Hasil Generasi".

Model yang dicoba berurutan: `gemini-2.5-flash`, lalu `gemini-2.0-flash`.

Catatan keamanan: API key disimpan di SharedPreferences biasa (bukan terenkripsi)
karena aplikasi ini belum memakai AndroidX Security. Untuk distribusi publik,
pindahkan key ke backend agar tidak bisa diambil dari APK.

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

- Kualitas konten bergantung pada kuota dan model Gemini yang tersedia untuk key Anda.
- Gambar promo digambar lokal (bukan AI image generator).
- Hasil generate belum bisa dibagikan langsung ke aplikasi lain.
- API key disimpan tanpa enkripsi di perangkat.
