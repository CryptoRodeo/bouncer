package io.github.cryptorodeo.bouncer.otp

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

class AccountTest {
    private val valid = Account(issuer = "GitHub", label = "me", secret = "JBSWY3DPEHPK3PXP") // not a secret

    @Test
    fun validAccountHasNoError() {
        assertNull(valid.validationError())
    }

    @Test
    fun needsIssuerOrLabel() {
        assertEquals(
            "Enter an issuer or an account name.",
            valid.copy(issuer = " ", label = "").validationError(),
        )
        assertNull(valid.copy(issuer = "").validationError())
    }

    @Test
    fun rejectsBadSecret() {
        assertEquals(
            "The secret must be Base32: letters A–Z and digits 2–7.",
            valid.copy(secret = "not base32!").validationError(),
        )
    }

    @Test
    fun digitsMustBeSixToEight() {
        assertEquals("Digits must be 6, 7 or 8.", valid.copy(digits = 5).validationError())
        assertEquals("Digits must be 6, 7 or 8.", valid.copy(digits = 9).validationError())
        assertNull(valid.copy(digits = 8).validationError())
    }

    @Test
    fun periodOnlyMattersForTotp() {
        assertEquals("Period must be at least 1 second.", valid.copy(period = 0).validationError())
        assertNull(valid.copy(type = OtpType.HOTP, period = 0).validationError())
    }

    @Test
    fun counterOnlyMattersForHotp() {
        assertEquals(
            "Counter can't be negative.",
            valid.copy(type = OtpType.HOTP, counter = -1).validationError(),
        )
        assertNull(valid.copy(counter = -1).validationError())
    }

    @Test
    fun toStringHidesSecret() {
        assertFalse("JBSWY3DPEHPK3PXP" in valid.toString())
    }
}
