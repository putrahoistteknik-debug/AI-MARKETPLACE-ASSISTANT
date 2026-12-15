package com.devan.marketplace

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import java.io.File
import java.io.FileNotFoundException

/**
 * Read-only provider for promo images placed in cacheDir/promo.
 *
 * This avoids WRITE_EXTERNAL_STORAGE for sharing and does not need a
 * dependency on AndroidX FileProvider.
 */
class PromoFileProvider : ContentProvider() {

    override fun onCreate(): Boolean = true

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        if (!mode.startsWith("r")) {
            throw FileNotFoundException("Hanya mode baca yang didukung")
        }

        val name = uri.lastPathSegment ?: throw FileNotFoundException("Nama file kosong")
        if (name.contains('/') || name.contains('\\') || name.contains("..")) {
            throw FileNotFoundException("Nama file tidak valid")
        }

        val context = context ?: throw FileNotFoundException("Context tidak tersedia")
        val directory = File(context.cacheDir, CACHE_FOLDER)
        val file = File(directory, name)

        if (!file.exists() || !file.isFile) {
            throw FileNotFoundException("File tidak ditemukan")
        }

        val canonicalDirectory = directory.canonicalPath + File.separator
        if (!file.canonicalPath.startsWith(canonicalDirectory)) {
            throw FileNotFoundException("Path tidak valid")
        }

        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor? {
        val context = context ?: return null
        val name = uri.lastPathSegment ?: return null
        if (name.contains('/') || name.contains('\\') || name.contains("..")) {
            return null
        }

        val directory = File(context.cacheDir, CACHE_FOLDER)
        val file = File(directory, name)
        if (!file.exists() || !file.isFile) return null

        val canonicalDirectory = directory.canonicalPath + File.separator
        if (!file.canonicalPath.startsWith(canonicalDirectory)) return null

        val columns = projection ?: arrayOf(
            OpenableColumns.DISPLAY_NAME,
            OpenableColumns.SIZE
        )
        val cursor = MatrixCursor(columns, 1)
        val row = columns.map { column ->
            when (column) {
                OpenableColumns.DISPLAY_NAME -> file.name
                OpenableColumns.SIZE -> file.length()
                else -> null
            }
        }
        cursor.addRow(row)
        return cursor
    }

    override fun getType(uri: Uri): String = "image/png"

    override fun insert(uri: Uri, values: ContentValues?): Uri? =
        throw UnsupportedOperationException("Provider hanya untuk membaca")

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int =
        throw UnsupportedOperationException("Provider hanya untuk membaca")

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?
    ): Int = throw UnsupportedOperationException("Provider hanya untuk membaca")

    companion object {
        private const val CACHE_FOLDER = "promo"
    }
}
