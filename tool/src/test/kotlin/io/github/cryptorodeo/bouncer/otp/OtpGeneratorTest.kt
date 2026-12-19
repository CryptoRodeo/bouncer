package io.github.cryptorodeo.bouncer.otp

import kotlin.test.Test
import kotlin.test.assertEquals

class OtpGeneratorTest {
    private val sha1Seed = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ"
    private val sha256Seed = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQGEZA"
    private val sha512Seed =
        "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ" +
            "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQGEZDGNA"

    @Test
    fun hotpMatchesRfc4226() {
        val expected = listOf(
            "755224", "287082", "359152", "969429", "338314",
            "254676", "287922", "162583", "399871", "520489",
        )
        expected.forEachIndexed { counter, code ->
            assertEquals(code, OtpGenerator.hotp(sha1Seed, counter.toLong(), 6, OtpAlgorithm.SHA1))
        }
    }

    @Test
    fun totpMatchesRfc6238() {
        fun totp(seed: String, algorithm: OtpAlgorithm, time: Long) =
            OtpGenerator.totp(seed, period = 30, digits = 8, algorithm = algorithm, unixTime = time).code

        assertEquals("94287082", totp(sha1Seed, OtpAlgorithm.SHA1, 59))
        assertEquals("46119246", totp(sha256Seed, OtpAlgorithm.SHA256, 59))
        assertEquals("90693936", totp(sha512Seed, OtpAlgorithm.SHA512, 59))
        assertEquals("07081804", totp(sha1Seed, OtpAlgorithm.SHA1, 1_111_111_109))
        assertEquals("68084774", totp(sha256Seed, OtpAlgorithm.SHA256, 1_111_111_109))
        assertEquals("25091201", totp(sha512Seed, OtpAlgorithm.SHA512, 1_111_111_109))
    }

    @Test
    fun totpMatchesExampleVectors() {
        fun totp(time: Long) = OtpGenerator.totp("JBSWY3DPEHPK3PXP", 30, 6, OtpAlgorithm.SHA1, time).code

        assertEquals("282760", totp(0))
        assertEquals("996554", totp(59))
        assertEquals("742275", totp(1_234_567_890))
    }

    @Test
    fun countdownCoversTheWholePeriod() {
        fun remaining(time: Long) =
            OtpGenerator.totp("JBSWY3DPEHPK3PXP", 30, 6, OtpAlgorithm.SHA1, time).remainingSeconds

        assertEquals(30, remaining(60))
        assertEquals(1, remaining(89))
    }
}
