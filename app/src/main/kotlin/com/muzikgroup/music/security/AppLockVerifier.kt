package com.muzikgroup.music.security

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** Portable verifier for PINs; callers should store only the encoded verifier. */
object AppLockVerifier {
    private const val ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val ITERATIONS = 120_000
    private const val KEY_BITS = 256
    private const val SALT_BYTES = 16

    fun create(pin: CharArray, random: SecureRandom = SecureRandom()): String {
        require(pin.size in 4..12) { "PIN must contain 4 to 12 digits" }
        require(pin.all(Char::isDigit)) { "PIN must contain digits only" }
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val digest = derive(pin, salt)
        pin.fill('\u0000')
        return "v1:$ITERATIONS:${salt.toHex()}:${digest.toHex()}"
    }

    fun verify(pin: CharArray, encoded: String): Boolean = runCatching {
        val parts = encoded.split(':')
        require(parts.size == 4 && parts[0] == "v1")
        val iterations = parts[1].toInt()
        val salt = parts[2].fromHex()
        val expected = parts[3].fromHex()
        val actual = derive(pin, salt, iterations)
        pin.fill('\u0000')
        MessageDigest.isEqual(expected, actual)
    }.getOrDefault(false)

    private fun derive(pin: CharArray, salt: ByteArray, iterations: Int = ITERATIONS): ByteArray =
        SecretKeyFactory.getInstance(ALGORITHM)
            .generateSecret(PBEKeySpec(pin, salt, iterations, KEY_BITS))
            .encoded

    private fun ByteArray.toHex() = joinToString("") { "%02x".format(it) }

    private fun String.fromHex(): ByteArray {
        require(length % 2 == 0)
        return chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    }
}
