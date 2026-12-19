package io.github.cryptorodeo.bouncer.backup

import io.github.cryptorodeo.bouncer.otp.Account
import io.github.cryptorodeo.bouncer.otp.OtpAuthUri
import java.nio.ByteBuffer
import java.security.GeneralSecurityException
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

class BackupException(message: String) : Exception(message)

/**
 * "BNCR" | version | iterations | salt | iv | AES-GCM(one otpauth link per line).
 * Everything before the ciphertext is authenticated too, so a changed header fails to decrypt.
 */
object BackupFile {
    data class Restored(val accounts: List<Account>, val key: BackupKey)

    private val MAGIC = "BNCR".toByteArray(Charsets.US_ASCII)
    private const val VERSION: Byte = 1
    private const val IV_SIZE = 12
    private const val TAG_BITS = 128
    private const val MAX_ITERATIONS = 2_000_000
    private val HEADER_SIZE = MAGIC.size + 1 + 4 + BackupKey.SALT_SIZE + IV_SIZE

    private const val WRONG_PASSWORD_OR_DAMAGED = "Wrong password or damaged file."

    fun encode(accounts: List<Account>, key: BackupKey): ByteArray {
        val iv = randomBytes(IV_SIZE)
        val header = ByteBuffer.allocate(HEADER_SIZE)
            .put(MAGIC).put(VERSION).putInt(key.iterations).put(key.salt).put(iv)
            .array()
        val plaintext = accounts.joinToString("\n") { OtpAuthUri.format(it) }.toByteArray(Charsets.UTF_8)
        return header + cipher(Cipher.ENCRYPT_MODE, key, iv, header).doFinal(plaintext)
    }

    /** Also returns the key derived from [password], so a restored phone can keep backing up with it. */
    fun decode(bytes: ByteArray, password: String): Restored {
        if (bytes.size < HEADER_SIZE + TAG_BITS / 8 || !bytes.copyOfRange(0, MAGIC.size).contentEquals(MAGIC)) {
            throw BackupException(WRONG_PASSWORD_OR_DAMAGED)
        }
        val buffer = ByteBuffer.wrap(bytes, MAGIC.size, HEADER_SIZE - MAGIC.size)
        if (buffer.get() != VERSION) throw BackupException("This backup needs a newer version of Bouncer.")
        val iterations = buffer.int
        if (iterations !in 1..MAX_ITERATIONS) throw BackupException(WRONG_PASSWORD_OR_DAMAGED)
        val salt = ByteArray(BackupKey.SALT_SIZE).also { buffer.get(it) }
        val iv = ByteArray(IV_SIZE).also { buffer.get(it) }

        val key = BackupKey.derive(password, salt, iterations)
        val header = bytes.copyOfRange(0, HEADER_SIZE)
        val plaintext = try {
            cipher(Cipher.DECRYPT_MODE, key, iv, header).doFinal(bytes, HEADER_SIZE, bytes.size - HEADER_SIZE)
        } catch (e: GeneralSecurityException) {
            throw BackupException(WRONG_PASSWORD_OR_DAMAGED)
        }

        val accounts = String(plaintext, Charsets.UTF_8).lines()
            .filter { it.isNotBlank() }
            .map { line -> OtpAuthUri.parse(line).getOrElse { throw BackupException(WRONG_PASSWORD_OR_DAMAGED) } }
        return Restored(accounts, key)
    }

    private fun cipher(mode: Int, key: BackupKey, iv: ByteArray, header: ByteArray): Cipher =
        Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(mode, SecretKeySpec(key.aesKey, "AES"), GCMParameterSpec(TAG_BITS, iv))
            updateAAD(header)
        }
}
