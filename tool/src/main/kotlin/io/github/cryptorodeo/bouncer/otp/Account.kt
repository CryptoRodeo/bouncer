package io.github.cryptorodeo.bouncer.otp

data class Account(
    val issuer: String,
    val label: String,
    val secret: String,
    val type: OtpType = OtpType.TOTP,
    val algorithm: OtpAlgorithm = OtpAlgorithm.SHA1,
    val digits: Int = 6,
    val period: Int = 30,
    val counter: Long = 0,
) {
    /** Keeps secrets out of logs and crash reports. */
    override fun toString() = "Account(issuer=$issuer, label=$label, type=$type)"

    /** Null when the account can generate codes, otherwise a message for the user. */
    fun validationError(): String? = when {
        issuer.isBlank() && label.isBlank() -> "Enter an issuer or an account name."
        !Base32.isValid(secret) -> "The secret must be Base32: letters A–Z and digits 2–7."
        digits !in VALID_DIGITS -> "Digits must be 6, 7 or 8."
        type == OtpType.TOTP && period <= 0 -> "Period must be at least 1 second."
        type == OtpType.HOTP && counter < 0 -> "Counter can't be negative."
        else -> null
    }

    companion object {
        val VALID_DIGITS = 6..8
    }
}
