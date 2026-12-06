package com.muzikgroup.music.backup

import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** Password-based authenticated encryption for backup bytes. Plaintext is never stored in the frame. */
object EncryptedBackupArchive {
    private val random = SecureRandom()
    private const val MAGIC = "MUZIK-ENC-1\u0000"
    private const val ITERATIONS = 210_000
    private const val SALT_BYTES = 16
    private const val NONCE_BYTES = 12
    private const val KEY_BITS = 256
    private const val TAG_BITS = 128

    fun encrypt(plaintext: ByteArray, password: CharArray): ByteArray {
        require(password.size >= 8) { "Backup password must contain at least 8 characters" }
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val nonce = ByteArray(NONCE_BYTES).also(random::nextBytes)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        val header = MAGIC.toByteArray(Charsets.US_ASCII) + salt + nonce
        cipher.init(Cipher.ENCRYPT_MODE, derive(password, salt), GCMParameterSpec(TAG_BITS, nonce))
        cipher.updateAAD(header)
        password.fill('\u0000')
        return header + cipher.doFinal(plaintext)
    }

    fun decrypt(archive: ByteArray, password: CharArray): ByteArray {
        require(archive.size > MAGIC.length + SALT_BYTES + NONCE_BYTES + 16) { "Encrypted backup is truncated" }
        val magic = archive.copyOfRange(0, MAGIC.length).toString(Charsets.US_ASCII)
        require(magic == MAGIC) { "Unsupported encrypted backup format" }
        val saltStart = MAGIC.length
        val nonceStart = saltStart + SALT_BYTES
        val payloadStart = nonceStart + NONCE_BYTES
        val salt = archive.copyOfRange(saltStart, nonceStart)
        val nonce = archive.copyOfRange(nonceStart, payloadStart)
        val header = archive.copyOfRange(0, payloadStart)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, derive(password, salt), GCMParameterSpec(TAG_BITS, nonce))
        cipher.updateAAD(header)
        password.fill('\u0000')
        return cipher.doFinal(archive.copyOfRange(payloadStart, archive.size))
    }

    private fun derive(password: CharArray, salt: ByteArray): SecretKeySpec =
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(PBEKeySpec(password, salt, ITERATIONS, KEY_BITS))
            .encoded.let { SecretKeySpec(it, "AES") }
}
