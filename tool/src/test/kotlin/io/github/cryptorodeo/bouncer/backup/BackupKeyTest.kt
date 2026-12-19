package io.github.cryptorodeo.bouncer.backup

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class BackupKeyTest {
    @Test
    fun sameInputsDeriveSameKey() {
        val key = BackupKey.create("correct horse", iterations = 1_000)
        val again = BackupKey.derive("correct horse", key.salt, key.iterations)

        assertContentEquals(key.aesKey, again.aesKey)
        assertEquals(32, key.aesKey.size)
    }

    @Test
    fun newKeysGetFreshSalt() {
        val a = BackupKey.create("same password", iterations = 1_000)
        val b = BackupKey.create("same password", iterations = 1_000)

        assertFalse(a.salt.contentEquals(b.salt))
    }

    @Test
    fun survivesStorageRoundTrip() {
        val key = BackupKey.create("correct horse", iterations = 1_000)
        val restored = BackupKey.fromBytes(key.toBytes())

        assertContentEquals(key.salt, restored.salt)
        assertEquals(key.iterations, restored.iterations)
        assertContentEquals(key.aesKey, restored.aesKey)
    }
}
