package io.github.cryptorodeo.bouncer.backup

import io.github.cryptorodeo.bouncer.otp.Account
import io.github.cryptorodeo.bouncer.otp.OtpType
import java.nio.ByteBuffer
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class BackupFileTest {
    private val password = "correct horse"
    private val key = BackupKey.create(password, iterations = 1_000)
    private val accounts = listOf(
        Account("GitHub", "me", "JBSWY3DPEHPK3PXP"),
        Account("Corp", "has:colon", "GEZDGNBVGY3TQOJQ", type = OtpType.HOTP, counter = 9),
    )
    private val wrongOrDamaged = "Wrong password or damaged file."

    @Test
    fun roundTrips() {
        val restored = BackupFile.decode(BackupFile.encode(accounts, key), password)

        assertEquals(accounts, restored.accounts)
        assertContentEquals(key.aesKey, restored.key.aesKey)
    }

    @Test
    fun roundTripsNoAccounts() {
        assertEquals(emptyList(), BackupFile.decode(BackupFile.encode(emptyList(), key), password).accounts)
    }

    @Test
    fun startsWithMagic() {
        assertContentEquals("BNCR".toByteArray(), BackupFile.encode(accounts, key).copyOfRange(0, 4))
    }

    @Test
    fun wrongPasswordFails() {
        val error = assertFailsWith<BackupException> {
            BackupFile.decode(BackupFile.encode(accounts, key), "wrong password")
        }
        assertEquals(wrongOrDamaged, error.message)
    }

    @Test
    fun changedHeaderOrBodyFails() {
        val bytes = BackupFile.encode(accounts, key)
        listOf(12, bytes.lastIndex).forEach { index ->
            val tampered = bytes.copyOf().also { it[index] = (it[index] + 1).toByte() }
            val error = assertFailsWith<BackupException> { BackupFile.decode(tampered, password) }
            assertEquals(wrongOrDamaged, error.message)
        }
    }

    @Test
    fun hugeIterationCountIsRejectedWithoutDeriving() {
        val bytes = BackupFile.encode(accounts, key)
        ByteBuffer.wrap(bytes).putInt(5, Int.MAX_VALUE)

        val error = assertFailsWith<BackupException> { BackupFile.decode(bytes, password) }
        assertEquals(wrongOrDamaged, error.message)
    }

    @Test
    fun truncatedOrForeignFilesFail() {
        listOf(ByteArray(0), "BNCR".toByteArray(), "hello world, not a backup at all".toByteArray()).forEach {
            assertFailsWith<BackupException> { BackupFile.decode(it, password) }
        }
    }

    @Test
    fun headerWithoutTagFails() {
        val headerSize = 37 // magic 4 + version 1 + iterations 4 + salt 16 + iv 12
        val truncated = BackupFile.encode(accounts, key).copyOf(headerSize + 5)

        val error = assertFailsWith<BackupException> { BackupFile.decode(truncated, password) }
        assertEquals(wrongOrDamaged, error.message)
    }

    @Test
    fun unknownVersionIsRejected() {
        val bytes = BackupFile.encode(accounts, key).also { it[4] = 2 }

        val error = assertFailsWith<BackupException> { BackupFile.decode(bytes, password) }
        assertEquals("This backup needs a newer version of Bouncer.", error.message)
    }
}
