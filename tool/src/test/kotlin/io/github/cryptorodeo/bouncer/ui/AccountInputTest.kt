package io.github.cryptorodeo.bouncer.ui

import io.github.cryptorodeo.bouncer.otp.Account
import io.github.cryptorodeo.bouncer.otp.OtpAlgorithm
import io.github.cryptorodeo.bouncer.otp.OtpType
import io.github.cryptorodeo.bouncer.otp.StoredAccount
import kotlin.test.Test
import kotlin.test.assertEquals

class AccountInputTest {
    private val input = AccountInput(issuer = " GitHub ", label = "me ", secret = "jbsw y3dp ehpk 3pxp")

    private fun AccountInput.error(keptSecret: String? = null) =
        validate(keptSecret).exceptionOrNull()?.message

    @Test
    fun buildsTrimmedNormalizedAccount() {
        assertEquals(
            Account("GitHub", "me", "JBSWY3DPEHPK3PXP"),
            input.validate().getOrThrow(),
        )
    }

    @Test
    fun usesKeptSecretWhenSecretLeftBlank() {
        assertEquals("ABCDEFGH", input.copy(secret = "").validate(keptSecret = "ABCDEFGH").getOrThrow().secret)
    }

    @Test
    fun blankSecretWithoutKeptSecretFails() {
        assertEquals("The secret must be Base32: letters A–Z and digits 2–7.", input.copy(secret = "").error())
    }

    @Test
    fun reportsNonNumericFields() {
        assertEquals("Digits must be a number.", input.copy(digits = "six").error())
        assertEquals("Period must be a number.", input.copy(period = "").error())
        assertEquals(
            "Counter must be a number.",
            input.copy(type = OtpType.HOTP, counter = "x").error(),
        )
    }

    @Test
    fun ignoresFieldsOfTheOtherType() {
        val hotp = input.copy(type = OtpType.HOTP, period = "abc", counter = "5").validate().getOrThrow()
        assertEquals(5, hotp.counter)

        val totp = input.copy(type = OtpType.TOTP, period = "60", counter = "abc").validate().getOrThrow()
        assertEquals(60, totp.period)
        assertEquals(0, totp.counter)
    }

    @Test
    fun passesThroughAccountRules() {
        assertEquals("Digits must be 6, 7 or 8.", input.copy(digits = "10").error())
    }

    @Test
    fun fromStoredAccountLeavesSecretBlank() {
        val stored = StoredAccount(3, "Corp", "me", OtpType.HOTP, OtpAlgorithm.SHA256, 8, 30, 12)

        assertEquals(
            AccountInput("Corp", "me", "", OtpType.HOTP, OtpAlgorithm.SHA256, "8", "30", "12"),
            AccountInput.from(stored),
        )
    }
}
