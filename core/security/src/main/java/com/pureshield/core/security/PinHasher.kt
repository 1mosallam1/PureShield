package com.pureshield.core.security

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

/**
 * Computes salted SHA-256 hashes for the 6-digit accountability Partner PIN
 * with constant-time comparison to avoid leaking prefix matches.
 */
object PinHasher {

    private const val SALT_BYTES = 16
    private const val HASH_ALGORITHM = "SHA-256"

    fun generateSalt(): String {
        val bytes = ByteArray(SALT_BYTES)
        SecureRandom().nextBytes(bytes)
        return Base64.getEncoder().encodeToString(bytes)
    }

    fun hashPin(pin: String, saltBase64: String): String {
        val salt = Base64.getDecoder().decode(saltBase64)
        val digest = MessageDigest.getInstance(HASH_ALGORITHM)
        digest.update(salt)
        val hashed = digest.digest(pin.toByteArray(Charsets.UTF_8))
        return Base64.getEncoder().encodeToString(hashed)
    }

    fun verifyPin(candidatePin: String, saltBase64: String, expectedHashBase64: String): Boolean {
        val actual = Base64.getDecoder().decode(hashPin(candidatePin, saltBase64))
        val expected = Base64.getDecoder().decode(expectedHashBase64)
        return MessageDigest.isEqual(actual, expected)
    }
}
