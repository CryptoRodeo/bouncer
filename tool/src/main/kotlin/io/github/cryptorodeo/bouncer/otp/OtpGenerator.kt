package io.github.cryptorodeo.bouncer.otp

import java.nio.ByteBuffer
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.math.pow

data class TotpCode(val code: String, val remainingSeconds: Int)

object OtpGenerator {
    /** RFC 4226. */
    fun hotp(secret: String, counter: Long, digits: Int, algorithm: OtpAlgorithm): String {
        val mac = Mac.getInstance(algorithm.macName)
        mac.init(SecretKeySpec(Base32.decode(secret), algorithm.macName))
        val hash = mac.doFinal(ByteBuffer.allocate(8).putLong(counter).array())

        val offset = hash.last().toInt() and 0x0F
        val truncated = ByteBuffer.wrap(hash, offset, 4).int and 0x7FFFFFFF
        val code = truncated % 10.0.pow(digits).toInt()
        return code.toString().padStart(digits, '0')
    }

    /** RFC 6238: HOTP with the counter taken from the clock. */
    fun totp(
        secret: String,
        period: Int,
        digits: Int,
        algorithm: OtpAlgorithm,
        unixTime: Long = System.currentTimeMillis() / 1000,
    ): TotpCode = TotpCode(
        code = hotp(secret, unixTime / period, digits, algorithm),
        remainingSeconds = period - (unixTime % period).toInt(),
    )
}
