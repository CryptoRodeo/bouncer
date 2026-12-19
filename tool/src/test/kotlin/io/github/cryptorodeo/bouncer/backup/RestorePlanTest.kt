package io.github.cryptorodeo.bouncer.backup

import io.github.cryptorodeo.bouncer.otp.Account
import io.github.cryptorodeo.bouncer.otp.OtpAlgorithm
import io.github.cryptorodeo.bouncer.otp.OtpType
import io.github.cryptorodeo.bouncer.otp.StoredAccount
import kotlin.test.Test
import kotlin.test.assertEquals

class RestorePlanTest {
    private fun stored(issuer: String, label: String, type: OtpType = OtpType.TOTP, counter: Long = 0, id: Long = 1) =
        StoredAccount(id, issuer, label, type, OtpAlgorithm.SHA1, 6, 30, counter)

    private fun hotp(issuer: String, label: String, counter: Long) =
        Account(issuer, label, "JBSWY3DPEHPK3PXP", type = OtpType.HOTP, counter = counter)

    @Test
    fun newAccountIsSaved() {
        val restored = listOf(Account("GitHub", "me", "JBSWY3DPEHPK3PXP"))
        assertEquals(RestorePlan(restored, emptyMap(), kept = 0), planRestore(emptyList(), restored, emptySet()))
    }

    @Test
    fun readableMatchIsKept() {
        val restored = listOf(Account("GitHub", "me", "JBSWY3DPEHPK3PXP"))
        val plan = planRestore(listOf(stored("GitHub", "me")), restored, emptySet())
        assertEquals(RestorePlan(emptyList(), emptyMap(), kept = 1), plan)
    }

    @Test
    fun matchIsCaseInsensitive() {
        val restored = listOf(Account("GitHub", "me", "JBSWY3DPEHPK3PXP"))
        assertEquals(1, planRestore(listOf(stored("github", "ME")), restored, emptySet()).kept)
    }

    @Test
    fun readableHotpMatchTakesHigherBackupCounter() {
        val plan = planRestore(listOf(stored("Corp", "me", OtpType.HOTP, counter = 3, id = 7)), listOf(hotp("Corp", "me", 9)), emptySet())
        assertEquals(RestorePlan(emptyList(), mapOf(7L to 9L), kept = 1), plan)
    }

    @Test
    fun readableHotpMatchKeepsHigherPhoneCounter() {
        val plan = planRestore(listOf(stored("Corp", "me", OtpType.HOTP, counter = 20)), listOf(hotp("Corp", "me", 5)), emptySet())
        assertEquals(RestorePlan(emptyList(), emptyMap(), kept = 1), plan)
    }

    @Test
    fun unreadableMatchIsSavedWithHigherHotpCounter() {
        val plan = planRestore(listOf(stored("Corp", "me", OtpType.HOTP, counter = 20)), listOf(hotp("Corp", "me", 5)), setOf(1L))
        assertEquals(RestorePlan(listOf(hotp("Corp", "me", 20)), emptyMap(), kept = 0), plan)
    }

    @Test
    fun unreadableMatchWithOtherTypeTakesBackupAsIs() {
        val restored = listOf(hotp("Corp", "me", 1))
        val plan = planRestore(listOf(stored("Corp", "me", OtpType.TOTP, counter = 50)), restored, setOf(1L))
        assertEquals(RestorePlan(restored, emptyMap(), kept = 0), plan)
    }
}
