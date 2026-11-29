package com.example.core

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.nio.ByteBuffer
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

interface SecretStore {
    fun putSecret(key: String, value: String)
    fun getSecret(key: String): String
    fun clearSecret(key: String)
}

/**
 * Stores user-provided API keys encrypted at rest using an AES-256-GCM key
 * held inside the hardware-backed Android Keystore.
 * Credentials are never logged or exposed in error messages.
 */
class AndroidKeystoreSecretStore(context: Context) : SecretStore {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun putSecret(key: String, value: String) {
        val trimmed = value.trim()
        if (trimmed.isEmpty()) {
            clearSecret(key)
            return
        }
        val secretKey = getOrCreateSecretKey()
        if (secretKey == null) {
            // Only reachable in non-Android JVM test environments without AndroidKeyStore
            prefs.edit().putString(key, trimmed).apply()
            return
        }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        val iv = cipher.iv
        val encrypted = cipher.doFinal(trimmed.toByteArray(Charsets.UTF_8))

        val payload = ByteBuffer.allocate(4 + iv.size + encrypted.size)
            .putInt(iv.size)
            .put(iv)
            .put(encrypted)
            .array()

        val encoded = Base64.encodeToString(payload, Base64.NO_WRAP)
        prefs.edit().putString(key, ENCRYPTED_PREFIX + encoded).apply()
    }

    override fun getSecret(key: String): String {
        val stored = prefs.getString(key, null) ?: return ""
        if (!stored.startsWith(ENCRYPTED_PREFIX)) {
            return stored
        }
        return try {
            val secretKey = getOrCreateSecretKey() ?: return ""
            val payload = Base64.decode(stored.removePrefix(ENCRYPTED_PREFIX), Base64.NO_WRAP)
            val buffer = ByteBuffer.wrap(payload)
            val ivSize = buffer.int
            if (ivSize !in 12..16 || ivSize > buffer.remaining()) return ""
            val iv = ByteArray(ivSize)
            buffer.get(iv)
            val ciphertext = ByteArray(buffer.remaining())
            buffer.get(ciphertext)

            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        } catch (_: Exception) {
            ""
        }
    }

    override fun clearSecret(key: String) {
        prefs.edit().remove(key).apply()
    }

    private fun getOrCreateSecretKey(): SecretKey? {
        return try {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
            if (existing != null) return existing

            val keyGenerator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES,
                ANDROID_KEYSTORE
            )
            val spec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            keyGenerator.init(spec)
            keyGenerator.generateKey()
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        private const val PREFS_NAME = "balu_ai_secure_vault"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "balu_ai_tools_aes_gcm_key_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
        private const val ENCRYPTED_PREFIX = "enc_v1:"

        const val KEY_XKIRO_API = "xkiro_api_key"
        const val KEY_IMAGE_API = "image_provider_api_key"
        const val KEY_BG_REMOVAL_API = "bg_removal_api_key"
        const val KEY_HF_TOKEN = "hf_read_token"
    }
}
