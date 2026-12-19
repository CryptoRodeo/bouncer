package io.github.cryptorodeo.bouncer.otp

enum class OtpAlgorithm(val macName: String) {
    SHA1("HmacSHA1"),
    SHA256("HmacSHA256"),
    SHA512("HmacSHA512");

    companion object {
        fun fromName(name: String): OtpAlgorithm? =
            entries.firstOrNull { it.name.equals(name.trim(), ignoreCase = true) }
    }
}
