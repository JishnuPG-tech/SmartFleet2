package com.example.security

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * OWASP MASVS-CRYPTO compliant password/PIN hasher using salted PBKDF2-HMAC-SHA256
 * with constant-time verification. Plaintext comparison fallback is strictly prohibited.
 */
object CredentialHasher {
    private const val ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val ITERATIONS = 120_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16
    private const val FORMAT_PREFIX = "pbkdf2_sha256"

    private val secureRandom = SecureRandom()

    fun hash(secret: String): String {
        require(secret.isNotEmpty()) { "Secret must not be empty" }
        val salt = ByteArray(SALT_BYTES).also { secureRandom.nextBytes(it) }
        val derived = deriveKey(secret.toCharArray(), salt, ITERATIONS)
        return "$FORMAT_PREFIX$$ITERATIONS$${salt.toHex()}$${derived.toHex()}"
    }

    fun verify(secret: String, encodedHash: String): Boolean {
        if (secret.isEmpty() || encodedHash.isBlank()) return false
        val parts = encodedHash.split("$")
        if (parts.size != 4 || parts[0] != FORMAT_PREFIX) return false
        val iterations = parts[1].toIntOrNull() ?: return false
        if (iterations < 10_000) return false
        val salt = parts[2].fromHexOrNull() ?: return false
        val expected = parts[3].fromHexOrNull() ?: return false
        val actual = deriveKey(secret.toCharArray(), salt, iterations)
        return MessageDigest.isEqual(actual, expected)
    }

    private fun deriveKey(chars: CharArray, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(chars, salt, iterations, KEY_LENGTH_BITS)
        return try {
            SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

    private fun String.fromHexOrNull(): ByteArray? {
        if (length % 2 != 0) return null
        return runCatching {
            ByteArray(length / 2) { idx ->
                substring(idx * 2, idx * 2 + 2).toInt(16).toByte()
            }
        }.getOrNull()
    }
}
