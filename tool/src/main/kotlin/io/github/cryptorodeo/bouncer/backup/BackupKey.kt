package io.github.cryptorodeo.bouncer.backup

import java.nio.ByteBuffer
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** An AES key derived from the backup password, plus what's needed to derive it again. */
class BackupKey(val salt: ByteArray, val iterations: Int, val aesKey: ByteArray) {

    fun toBytes(): ByteArray =
        ByteBuffer.allocate(4 + SALT_SIZE + KEY_SIZE).putInt(iterations).put(salt).put(aesKey).array()

    companion object {
        const val DEFAULT_ITERATIONS = 600_000
        const val SALT_SIZE = 16
        const val MIN_PASSWORD_LENGTH = 8
        private const val KEY_SIZE = 32

        fun create(password: String, iterations: Int = DEFAULT_ITERATIONS): BackupKey =
            derive(password, randomBytes(SALT_SIZE), iterations)

        fun derive(password: String, salt: ByteArray, iterations: Int): BackupKey {
            val spec = PBEKeySpec(password.toCharArray(), salt, iterations, KEY_SIZE * 8)
            try {
                val key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
                return BackupKey(salt, iterations, key)
            } finally {
                spec.clearPassword()
            }
        }

        fun fromBytes(bytes: ByteArray): BackupKey {
            require(bytes.size == 4 + SALT_SIZE + KEY_SIZE) { "Stored backup key is damaged." }
            val buffer = ByteBuffer.wrap(bytes)
            val iterations = buffer.int
            val salt = ByteArray(SALT_SIZE).also { buffer.get(it) }
            val key = ByteArray(KEY_SIZE).also { buffer.get(it) }
            return BackupKey(salt, iterations, key)
        }
    }
}

internal fun randomBytes(size: Int): ByteArray = ByteArray(size).also { SecureRandom().nextBytes(it) }
