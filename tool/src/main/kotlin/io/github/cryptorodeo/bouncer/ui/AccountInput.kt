package io.github.cryptorodeo.bouncer.ui

import io.github.cryptorodeo.bouncer.otp.Account
import io.github.cryptorodeo.bouncer.otp.Base32
import io.github.cryptorodeo.bouncer.otp.OtpAlgorithm
import io.github.cryptorodeo.bouncer.otp.OtpType
import io.github.cryptorodeo.bouncer.otp.StoredAccount

/** What the user has typed into the account form. Numbers stay text until [validate]. */
data class AccountInput(
    val issuer: String = "",
    val label: String = "",
    val secret: String = "",
    val type: OtpType = OtpType.TOTP,
    val algorithm: OtpAlgorithm = OtpAlgorithm.SHA1,
    val digits: String = "6",
    val period: String = "30",
    val counter: String = "0",
) {
    /** Keeps the typed secret out of logs and crash reports. */
    override fun toString() = "AccountInput(issuer=$issuer, label=$label, type=$type)"

    /** When editing, a blank [secret] means "keep [keptSecret]". */
    fun validate(keptSecret: String? = null): Result<Account> {
        val digits = digits.trim().toIntOrNull() ?: return failure("Digits must be a number.")
        val period = if (type == OtpType.TOTP) {
            period.trim().toIntOrNull() ?: return failure("Period must be a number.")
        } else {
            DEFAULT_PERIOD
        }
        val counter = if (type == OtpType.HOTP) {
            counter.trim().toLongOrNull() ?: return failure("Counter must be a number.")
        } else {
            0L
        }

        val account = Account(
            issuer = issuer.trim(),
            label = label.trim(),
            secret = Base32.normalize(secret.ifBlank { keptSecret.orEmpty() }),
            type = type,
            algorithm = algorithm,
            digits = digits,
            period = period,
            counter = counter,
        )
        return account.validationError()?.let(::failure) ?: Result.success(account)
    }

    companion object {
        private const val DEFAULT_PERIOD = 30

        fun from(account: StoredAccount) = AccountInput(
            issuer = account.issuer,
            label = account.label,
            type = account.type,
            algorithm = account.algorithm,
            digits = account.digits.toString(),
            period = account.period.toString(),
            counter = account.counter.toString(),
        )
    }
}

private fun failure(message: String) = Result.failure<Account>(IllegalArgumentException(message))
