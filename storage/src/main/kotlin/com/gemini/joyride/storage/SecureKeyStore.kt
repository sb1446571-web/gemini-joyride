package com.gemini.joyride.storage

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.gemini.joyride.core.Redactor
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Android Keystore-backed AES-GCM credential storage.
 *
 * Only ciphertext + IV are persisted in SharedPreferences. The key never leaves
 * the AndroidKeyStore and is never written to assets, logs or screenshots.
 * Data does NOT survive uninstall or "Clear data" (manifest sets allowBackup=false).
 */
class SecureKeyStore(context: Context) {
    private val prefs = context.getSharedPreferences("joyride_secure", Context.MODE_PRIVATE)
    private val alias = "gemini_api_key_aes_gcm"

    private fun secretKey(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getEntry(alias, null) as? KeyStore.SecretKeyEntry)?.secretKey?.let { return it }
        val spec = KeyGenParameterSpec.Builder(
            alias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(spec)
        return generator.generateKey()
    }

    fun saveApiKey(apiKey: String) {
        require(apiKey.isNotBlank()) { "API key must not be blank" }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(apiKey.trim().toByteArray(Charsets.UTF_8))
        val encoded = b64(iv) + "." + b64(ciphertext)
        prefs.edit().putString(KEY, encoded).apply()
    }

    fun loadApiKey(): String? {
        val stored = prefs.getString(KEY, null) ?: return null
        return try {
            val parts = stored.split('.')
            require(parts.size == 2) { "malformed ciphertext" }
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val ciphertext = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        } catch (e: Exception) {
            // Tampered or lost key: clear it rather than looping on a bad value.
            clearApiKey()
            null
        }
    }

    fun clearApiKey() = prefs.edit().remove(KEY).apply()
    fun hasApiKey(): Boolean = !loadApiKey().isNullOrBlank()
    fun maskedApiKey(): String = Redactor.mask(loadApiKey())

    private fun b64(bytes: ByteArray): String =
        Base64.encodeToString(bytes, Base64.NO_WRAP)

    private companion object { const val KEY = "enc_api_key" }
}
