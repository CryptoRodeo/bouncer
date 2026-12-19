package io.github.cryptorodeo.bouncer.otp

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class OtpAuthUriTest {
    private fun parse(text: String) = OtpAuthUri.parse(text).getOrThrow()

    @Test
    fun parsesStandardTotp() {
        val account = parse("otpauth://totp/Google:user@example.com?secret=JBSWY3DPEHPK3PXP&issuer=Google")

        assertEquals("Google", account.issuer)
        assertEquals("user@example.com", account.label)
        assertEquals("JBSWY3DPEHPK3PXP", account.secret)
        assertEquals(OtpType.TOTP, account.type)
        assertEquals(OtpAlgorithm.SHA1, account.algorithm)
        assertEquals(6, account.digits)
        assertEquals(30, account.period)
    }

    @Test
    fun takesIssuerFromPathWhenParamMissing() {
        val account = parse("otpauth://totp/AWS:admin?secret=JBSWY3DPEHPK3PXP&digits=8&period=60")

        assertEquals("AWS", account.issuer)
        assertEquals("admin", account.label)
        assertEquals(8, account.digits)
        assertEquals(60, account.period)
    }

    @Test
    fun acceptsEncodedColonInPath() {
        val account = parse("otpauth://totp/Google%3Ame?secret=JBSWY3DPEHPK3PXP")

        assertEquals("Google", account.issuer)
        assertEquals("me", account.label)
    }

    @Test
    fun parsesHotpWithCounter() {
        val account = parse("otpauth://hotp/Corp:me?secret=JBSWY3DPEHPK3PXP&counter=42&algorithm=sha256")

        assertEquals(OtpType.HOTP, account.type)
        assertEquals(42, account.counter)
        assertEquals(OtpAlgorithm.SHA256, account.algorithm)
    }

    @Test
    fun hotpCounterDefaultsToZero() {
        assertEquals(0, parse("otpauth://hotp/Corp:me?secret=JBSWY3DPEHPK3PXP").counter)
    }

    @Test
    fun normalizesSecret() {
        assertEquals("JBSWY3DPEHPK3PXP", parse("otpauth://totp/x?secret=jbswy3dpehpk3pxp%3D%3D").secret)
    }

    @Test
    fun keepsLiteralPlusInLabel() {
        assertEquals("user+tag@example.com", parse("otpauth://totp/Corp:user+tag@example.com?secret=JBSWY3DPEHPK3PXP").label)
    }

    @Test
    fun malformedEscapeHasPlainMessage() {
        assertEquals(
            "This QR code isn't a valid link.",
            OtpAuthUri.parse("otpauth://totp/x%ZZ?secret=JBSWY3DPEHPK3PXP").exceptionOrNull()?.message,
        )
    }

    @Test
    fun roundTripsTotpAndHotp() {
        val totp = Account("GitHub", "me@example.com", "JBSWY3DPEHPK3PXP", digits = 8, period = 60)
        val hotp = Account("Corp", "me", "JBSWY3DPEHPK3PXP", OtpType.HOTP, OtpAlgorithm.SHA512, counter = 7)

        assertEquals(totp, parse(OtpAuthUri.format(totp)))
        assertEquals(hotp, parse(OtpAuthUri.format(hotp)))
    }

    @Test
    fun roundTripsAwkwardNames() {
        val accounts = listOf(
            Account("Acme: EU", "first last+tag@example.com", "JBSWY3DPEHPK3PXP"),
            Account("", "has:colon", "JBSWY3DPEHPK3PXP"),
            Account("Café", "日本", "JBSWY3DPEHPK3PXP"),
            Account("100% Legit & Co", "a=b?c", "JBSWY3DPEHPK3PXP"),
        )
        accounts.forEach { assertEquals(it, parse(OtpAuthUri.format(it))) }
    }

    @Test
    fun rejectsBadInput() {
        listOf(
            "https://example.com",
            "",
            "otpauth://totp/x",
            "otpauth://totp/x?secret=JBSWY3DPEHPK3PXP&digits=5",
            "otpauth://totp/x?secret=JBSWY3DPEHPK3PXP&digits=abc",
            "otpauth://totp/x?secret=JBSWY3DPEHPK3PXP&digits=4294967302",
            "otpauth://totp/x?secret=JBSWY3DPEHPK3PXP&period=0",
            "otpauth://hotp/x?secret=JBSWY3DPEHPK3PXP&counter=-1",
            "otpauth://steam/x?secret=JBSWY3DPEHPK3PXP",
            "otpauth://totp/x?secret=JBSWY3DPEHPK3PXP&algorithm=MD5",
            "otpauth://totp/has space?secret=JBSWY3DPEHPK3PXP",
        ).forEach { assertTrue(OtpAuthUri.parse(it).isFailure, "should reject: $it") }
    }
}
