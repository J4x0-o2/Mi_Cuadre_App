package com.micuadre.app.data.backup

import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

class EncryptedBytes(val iterations: Int, val salt: ByteArray, val iv: ByteArray, val data: ByteArray)

/** Password encryption: PBKDF2-HMAC-SHA256 derives the key, AES-256-GCM encrypts and authenticates. */
object BackupCrypto {
    const val ITERATIONS = 600_000

    /** Bounds for the count read from a file, so a crafted one cannot hang the app. */
    val ACCEPTED_ITERATIONS = 100_000..2_000_000

    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val KEY_BITS = 256
    private const val TAG_BITS = 128

    fun encrypt(plain: ByteArray, password: String): EncryptedBytes {
        val random = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val iv = ByteArray(IV_BYTES).also(random::nextBytes)
        val cipher = cipher(Cipher.ENCRYPT_MODE, key(password, salt, ITERATIONS), iv)
        return EncryptedBytes(ITERATIONS, salt, iv, cipher.doFinal(plain))
    }

    /** Throws a [java.security.GeneralSecurityException] when the password is wrong or the data was altered. */
    fun decrypt(encrypted: EncryptedBytes, password: String): ByteArray =
        cipher(Cipher.DECRYPT_MODE, key(password, encrypted.salt, encrypted.iterations), encrypted.iv)
            .doFinal(encrypted.data)

    private fun cipher(mode: Int, key: SecretKey, iv: ByteArray): Cipher =
        Cipher.getInstance("AES/GCM/NoPadding").apply { init(mode, key, GCMParameterSpec(TAG_BITS, iv)) }

    private fun key(password: String, salt: ByteArray, iterations: Int): SecretKey {
        val spec = PBEKeySpec(password.toCharArray(), salt, iterations, KEY_BITS)
        try {
            val derived = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec)
            return SecretKeySpec(derived.encoded, "AES")
        } finally {
            spec.clearPassword()
        }
    }
}
