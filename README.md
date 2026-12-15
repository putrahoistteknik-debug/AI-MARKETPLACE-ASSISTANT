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
- Generate konten: judul SEO, deskripsi, kata kunci, hashtag
- Generate 4 kartu gambar promo (gradien + foto produk) siap dipakai untuk unggahan
- Pilihan lokasi dan data form tetap tersimpan saat layar diputar

## Arsitektur

| Berkas | Peran |
|---|---|
| `MainActivity.kt` | Semua UI (programatik) dan alur data |
| `ContentGenerator.kt` | Content engine murni Kotlin, tanpa dependensi Android (mudah diuji) |
| `PromoImageFactory.kt` | Menggambar kartu promo ke `Bitmap` dengan Canvas |

`ContentGenerator` bersifat deterministik dan luring (tidak butuh API key). Pola
`generate(ProductInput): GeneratedContent` sengaja dipisah supaya bisa diganti
dengan panggilan LLM di kemudian hari tanpa mengubah UI.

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

- Content engine masih berbasis aturan/template, bukan LLM.
- Gambar promo digambar lokal (bukan AI image generator).
- Hasil generate belum bisa dibagikan langsung ke aplikasi lain.
