package org.iseroff.flowssh.data.backup

import org.iseroff.flowssh.domain.model.ProfileBackupException
import java.nio.charset.StandardCharsets
import java.security.GeneralSecurityException
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class EncryptedBlob(
    val kdf: String,
    val iterations: Int,
    val saltBase64: String,
    val ivBase64: String,
    val ciphertextBase64: String
)

object BackupCrypto {

    const val KDF_ALGORITHM = "PBKDF2WithHmacSHA256"
    const val DEFAULT_ITERATIONS = 100_000
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val KEY_BITS = 256
    private const val GCM_TAG_BITS = 128
    private const val CIPHER_TRANSFORMATION = "AES/GCM/NoPadding"

    private val secureRandom = SecureRandom()

    fun encrypt(plaintext: String, password: String): EncryptedBlob {
        require(password.isNotEmpty()) { "Мастер-пароль не может быть пустым" }
        val salt = ByteArray(SALT_BYTES).also { secureRandom.nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { secureRandom.nextBytes(it) }
        val key = deriveKey(password, salt, DEFAULT_ITERATIONS)

        val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val ciphertext = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))

        val encoder = Base64.getEncoder()
        return EncryptedBlob(
            kdf = KDF_ALGORITHM,
            iterations = DEFAULT_ITERATIONS,
            saltBase64 = encoder.encodeToString(salt),
            ivBase64 = encoder.encodeToString(iv),
            ciphertextBase64 = encoder.encodeToString(ciphertext)
        )
    }

    fun decrypt(blob: EncryptedBlob, password: String): String {
        if (password.isEmpty()) {
            throw ProfileBackupException.WrongPassword("Введите мастер-пароль для расшифровки файла")
        }
        return try {
            val decoder = Base64.getDecoder()
            val salt = decoder.decode(blob.saltBase64)
            val iv = decoder.decode(blob.ivBase64)
            val ciphertext = decoder.decode(blob.ciphertextBase64)

            val key = deriveKey(password, salt, blob.iterations)
            val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            val plainBytes = cipher.doFinal(ciphertext)
            String(plainBytes, StandardCharsets.UTF_8)
        } catch (e: GeneralSecurityException) {
            throw ProfileBackupException.WrongPassword(cause = e)
        } catch (e: IllegalArgumentException) {
            throw ProfileBackupException.InvalidFormat("Повреждённые зашифрованные данные", e)
        }
    }

    private fun deriveKey(password: String, salt: ByteArray, iterations: Int): SecretKeySpec {
        val factory = SecretKeyFactory.getInstance(KDF_ALGORITHM)
        val spec = PBEKeySpec(password.toCharArray(), salt, iterations, KEY_BITS)
        return try {
            val keyBytes = factory.generateSecret(spec).encoded
            SecretKeySpec(keyBytes, "AES")
        } finally {
            spec.clearPassword()
        }
    }
}
