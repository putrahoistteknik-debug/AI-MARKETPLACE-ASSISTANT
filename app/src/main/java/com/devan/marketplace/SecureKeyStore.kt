package com.devan.marketplace

import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Stores the Gemini API key encrypted with a key held by Android Keystore.
 *
 * The ciphertext and IV live in SharedPreferences; the encryption key never
 * leaves the Keystore. A legacy plain-text value is migrated once and then
 * removed. If decryption fails (for example the Keystore entry was
 * invalidated), the stored value is cleared and the app falls back to the
 * local engine instead of exposing or guessing a key.
 */
class SecureKeyStore(private val preferences: SharedPreferences) {

    @Synchronized
    fun getApiKey(): String {
        val encrypted = preferences.getString(KEY_CIPHERTEXT, null)
        val iv = preferences.getString(KEY_IV, null)

        if (!encrypted.isNullOrBlank() && !iv.isNullOrBlank()) {
            try {
                val cipher = Cipher.getInstance(TRANSFORMATION)
                val spec = GCMParameterSpec(GCM_TAG_BITS, Base64.decode(iv, Base64.NO_WRAP))
                cipher.init(
                    Cipher.DECRYPT_MODE,
                    getOrCreateSecretKey(),
                    spec
                )
                val plain = cipher.doFinal(Base64.decode(encrypted, Base64.NO_WRAP))
                return String(plain, Charsets.UTF_8)
            } catch (_: Exception) {
                clearEncrypted()
            }
        }

        val legacy = preferences.getString(LEGACY_KEY, null)
        if (!legacy.isNullOrBlank()) {
            val trimmed = legacy.trim()
            val saved = saveApiKey(trimmed)
            // Never leave the old plain-text value on disk, even when the
            // Keystore is unavailable. The user can re-enter the key.
            preferences.edit().remove(LEGACY_KEY).apply()
            return if (saved) trimmed else ""
        }

        return ""
    }

    @Synchronized
    fun saveApiKey(rawKey: String): Boolean {
        val key = rawKey.trim()

        if (key.isEmpty()) {
            preferences.edit()
                .remove(LEGACY_KEY)
                .remove(KEY_CIPHERTEXT)
                .remove(KEY_IV)
                .apply()
            return true
        }

        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
            val encrypted = cipher.doFinal(key.toByteArray(Charsets.UTF_8))

            preferences.edit()
                .putString(
                    KEY_CIPHERTEXT,
                    Base64.encodeToString(encrypted, Base64.NO_WRAP)
                )
                .putString(
                    KEY_IV,
                    Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
                )
                .remove(LEGACY_KEY)
                .apply()
            true
        } catch (_: Exception) {
            false
        }
    }

    @Synchronized
    fun hasApiKey(): Boolean = getApiKey().isNotEmpty()

    private fun clearEncrypted() {
        preferences.edit()
            .remove(KEY_CIPHERTEXT)
            .remove(KEY_IV)
            .apply()
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val entry = keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry
        if (entry != null) {
            return entry.secretKey
        }

        val generator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            ANDROID_KEYSTORE
        )
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "ai_marketplace_gemini_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128

        private const val KEY_CIPHERTEXT = "gemini_api_key_ciphertext"
        private const val KEY_IV = "gemini_api_key_iv"
        const val LEGACY_KEY = "gemini_api_key"
    }
}
