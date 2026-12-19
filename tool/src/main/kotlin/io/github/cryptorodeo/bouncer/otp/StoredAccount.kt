package io.github.cryptorodeo.bouncer.otp

/** An account as saved on the phone, without its secret. */
data class StoredAccount(
    val id: Long,
    val issuer: String,
    val label: String,
    val type: OtpType,
    val algorithm: OtpAlgorithm,
    val digits: Int,
    val period: Int,
    val counter: Long,
) {
    val displayName: String
        get() = when {
            issuer.isNotBlank() && label.isNotBlank() -> "$issuer ($label)"
            issuer.isNotBlank() -> issuer
            label.isNotBlank() -> label
            else -> "Unknown"
        }
}
