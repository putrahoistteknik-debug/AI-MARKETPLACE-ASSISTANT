package com.devan.marketplace

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/**
 * Saves and shares the four generated promo cards.
 *
 * Saving uses MediaStore on Android 10+ (no storage permission) and the
 * public Pictures directory on Android 6-9 (runtime WRITE_EXTERNAL_STORAGE).
 * Sharing uses a small read-only content provider so no broad storage
 * permission is needed.
 */
object PromoExporter {

    fun saveImages(
        context: Context,
        images: List<Bitmap>,
        baseName: String
    ): PromoExportOutcome {
        if (images.isEmpty()) return PromoExportOutcome(0, 0)

        var saved = 0
        var failed = 0
        val timestamp = System.currentTimeMillis()

        images.forEachIndexed { index, bitmap ->
            val fileName = PromoFileNaming.fileName(baseName, index, timestamp)
            val success = try {
                if (PromoExportPolicy.usesMediaStore(Build.VERSION.SDK_INT)) {
                    saveWithMediaStore(context, bitmap, fileName)
                } else {
                    saveToPublicPictures(context, bitmap, fileName)
                }
            } catch (_: Exception) {
                false
            }

            if (success) saved++ else failed++
        }

        return PromoExportOutcome(saved, failed)
    }

    private fun saveWithMediaStore(
        context: Context,
        bitmap: Bitmap,
        fileName: String
    ): Boolean {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, "image/png")
            put(
                MediaStore.MediaColumns.RELATIVE_PATH,
                "${Environment.DIRECTORY_PICTURES}/${PromoExportPolicy.GALLERY_FOLDER}"
            )
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }

        val uri = resolver.insert(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            values
        ) ?: return false

        try {
            val stream = resolver.openOutputStream(uri)
                ?: throw IOException("Output stream tidak tersedia")
            stream.use { output ->
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) {
                    throw IOException("Kompresi gambar gagal")
                }
            }

            val finished = ContentValues().apply {
                put(MediaStore.MediaColumns.IS_PENDING, 0)
            }
            resolver.update(uri, finished, null, null)
            return true
        } catch (error: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            throw error
        }
    }

    @Suppress("DEPRECATION")
    private fun saveToPublicPictures(
        context: Context,
        bitmap: Bitmap,
        fileName: String
    ): Boolean {
        val directory = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
            PromoExportPolicy.GALLERY_FOLDER
        )
        if (!directory.exists() && !directory.mkdirs()) {
            return false
        }

        val file = File(directory, fileName)
        FileOutputStream(file).use { output ->
            if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) {
                return false
            }
        }

        MediaScannerConnection.scanFile(
            context,
            arrayOf(file.absolutePath),
            arrayOf("image/png"),
            null
        )
        return true
    }

    fun createShareUris(
        context: Context,
        images: List<Bitmap>,
        baseName: String
    ): List<Uri> {
        if (images.isEmpty()) return emptyList()

        val directory = File(context.cacheDir, CACHE_FOLDER)
        if (!directory.exists() && !directory.mkdirs()) {
            return emptyList()
        }

        removeOldCacheFiles(directory)

        val authority = "${context.packageName}.promofiles"
        val timestamp = System.currentTimeMillis()
        val uris = mutableListOf<Uri>()

        images.forEachIndexed { index, bitmap ->
            try {
                val file = File(
                    directory,
                    PromoFileNaming.fileName(baseName, index, timestamp)
                )
                FileOutputStream(file).use { output ->
                    if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) {
                        throw IOException("Kompresi gambar gagal")
                    }
                }

                uris.add(
                    Uri.Builder()
                        .scheme("content")
                        .authority(authority)
                        .appendPath(CACHE_FOLDER)
                        .appendPath(file.name)
                        .build()
                )
            } catch (_: Exception) {
                // Skip the failed card; the remaining cards can still be shared.
            }
        }

        return uris
    }

    fun launchShare(
        context: Context,
        uris: List<Uri>,
        title: String
    ): Boolean {
        if (uris.isEmpty()) return false

        return try {
            val intent = if (uris.size == 1) {
                Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(Intent.EXTRA_STREAM, uris.first())
                }
            } else {
                Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                    type = "image/png"
                    putParcelableArrayListExtra(
                        Intent.EXTRA_STREAM,
                        ArrayList(uris)
                    )
                }
            }

            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (title.isNotBlank()) {
                intent.putExtra(Intent.EXTRA_SUBJECT, title)
                intent.putExtra(Intent.EXTRA_TEXT, title)
            }

            val clip = ClipData.newRawUri("Gambar promosi", uris.first())
            uris.drop(1).forEach { uri ->
                clip.addItem(ClipData.Item(uri))
            }
            intent.clipData = clip

            val chooser = Intent.createChooser(intent, "Bagikan gambar promosi")
            chooser.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (context !is Activity) {
                chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun copyText(context: Context, label: String, value: String?): Boolean {
        if (value.isNullOrBlank()) return false

        val manager = context.getSystemService(Context.CLIPBOARD_SERVICE)
            as? ClipboardManager ?: return false

        return try {
            manager.setPrimaryClip(ClipData.newPlainText(label, value))
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun removeOldCacheFiles(directory: File) {
        val cutoff = System.currentTimeMillis() - CACHE_MAX_AGE_MS
        runCatching {
            directory.listFiles()
                ?.filter { it.isFile && it.lastModified() < cutoff }
                ?.forEach { it.delete() }
        }
    }

    private const val CACHE_FOLDER = "promo"
    private const val CACHE_MAX_AGE_MS = 24L * 60L * 60L * 1000L
}
