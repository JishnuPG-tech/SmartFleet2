package com.example.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class SecureSession(
    val userId: String,
    val role: String,
    val accessToken: String,
    val issuedAtMs: Long,
    val expiresAtMs: Long,
) {
    fun isExpired(nowMs: Long = System.currentTimeMillis()): Boolean = nowMs >= expiresAtMs
}

/**
 * Hardware-backed Android Keystore session vault encrypting JWT tokens and active
 * session identity with AES-256-GCM and a fresh random 12-byte IV per write.
 */
class KeystoreSessionVault(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    val isHardwareKeystoreAvailable: Boolean
        get() = runCatching {
            KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            true
        }.getOrDefault(false)

    @Volatile
    private var memorySession: SecureSession? = null

    fun saveSession(session: SecureSession) {
        memorySession = session
        val payload = JSONObject().apply {
            put("userId", session.userId)
            put("role", session.role)
            put("accessToken", session.accessToken)
            put("issuedAtMs", session.issuedAtMs)
            put("expiresAtMs", session.expiresAtMs)
        }.toString()

        val encrypted = encrypt(payload.toByteArray(Charsets.UTF_8))
        if (encrypted != null) {
            prefs.edit().putString(KEY_SESSION_BLOB, encrypted).apply()
        }
    }

    fun readSession(): SecureSession? {
        memorySession?.let { cached ->
            if (!cached.isExpired()) return cached
            clearSession()
            return null
        }

        val blob = prefs.getString(KEY_SESSION_BLOB, null) ?: return null
        val decrypted = decrypt(blob) ?: run {
            clearSession()
            return null
        }

        val parsed = runCatching {
            val json = JSONObject(String(decrypted, Charsets.UTF_8))
            SecureSession(
                userId = json.getString("userId"),
                role = json.getString("role"),
                accessToken = json.optString("accessToken", ""),
                issuedAtMs = json.optLong("issuedAtMs", 0L),
                expiresAtMs = json.optLong("expiresAtMs", Long.MAX_VALUE),
            )
        }.getOrNull() ?: run {
            clearSession()
            return null
        }

        if (parsed.isExpired()) {
            clearSession()
            return null
        }
        memorySession = parsed
        return parsed
    }

    fun getActiveBearerToken(): String? = readSession()?.accessToken?.takeIf { it.isNotBlank() }

    fun clearSession() {
        memorySession = null
        prefs.edit().remove(KEY_SESSION_BLOB).commit()
    }

    private fun getOrCreateKey(): SecretKey? = runCatching {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey) ?: run {
            val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            val spec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            keyGenerator.init(spec)
            keyGenerator.generateKey()
        }
    }.getOrNull()

    private fun encrypt(plainBytes: ByteArray): String? = runCatching {
        val key = getOrCreateKey() ?: return null
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        val cipherText = cipher.doFinal(plainBytes)
        val combined = ByteArray(1 + iv.size + cipherText.size)
        combined[0] = iv.size.toByte()
        System.arraycopy(iv, 0, combined, 1, iv.size)
        System.arraycopy(cipherText, 0, combined, 1 + iv.size, cipherText.size)
        Base64.encodeToString(combined, Base64.NO_WRAP)
    }.getOrNull()

    private fun decrypt(encoded: String): ByteArray? = runCatching {
        val key = getOrCreateKey() ?: return null
        val combined = Base64.decode(encoded, Base64.NO_WRAP)
        if (combined.size < 14) return null
        val ivLen = combined[0].toInt() and 0xFF
        if (ivLen != 12 || combined.size <= 1 + ivLen) return null
        val iv = combined.copyOfRange(1, 1 + ivLen)
        val cipherText = combined.copyOfRange(1 + ivLen, combined.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        cipher.doFinal(cipherText)
    }.getOrNull()

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "smartfleet_vahan_session_aes256_gcm"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
        private const val PREFS_NAME = "smartfleet_secure_vault"
        private const val KEY_SESSION_BLOB = "encrypted_session_v2"
    }
}
