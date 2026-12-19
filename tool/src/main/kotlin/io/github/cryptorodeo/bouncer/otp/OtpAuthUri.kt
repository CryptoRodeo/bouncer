package io.github.cryptorodeo.bouncer.otp

import java.net.URI
import java.net.URISyntaxException
import java.net.URLDecoder
import java.net.URLEncoder
import kotlin.text.Charsets.UTF_8

object OtpAuthUri {
    fun parse(text: String): Result<Account> = runCatching {
        val uri = try {
            URI(text.trim())
        } catch (e: URISyntaxException) {
            throw IllegalArgumentException("This QR code isn't a valid link.")
        }
        require(uri.scheme.equals("otpauth", ignoreCase = true)) { "This isn't an authenticator QR code." }

        val type = when (uri.host?.lowercase()) {
            "totp" -> OtpType.TOTP
            "hotp" -> OtpType.HOTP
            else -> throw IllegalArgumentException("Unsupported code type: ${uri.host}")
        }
        val query = parseQuery(uri.rawQuery)
        val (issuer, label) = issuerAndLabel(
            path = decode(uri.rawPath.orEmpty().removePrefix("/").replace("+", "%2B")),
            issuerParam = query["issuer"].orEmpty().trim(),
        )
        val algorithm = query["algorithm"]?.let {
            OtpAlgorithm.fromName(it) ?: throw IllegalArgumentException("Unsupported algorithm: $it")
        }

        val account = Account(
            issuer = issuer,
            label = label,
            secret = Base32.normalize(query["secret"].orEmpty()),
            type = type,
            algorithm = algorithm ?: OtpAlgorithm.SHA1,
            digits = query.number("digits", String::toIntOrNull) ?: 6,
            period = query.number("period", String::toIntOrNull) ?: 30,
            counter = query.number("counter", String::toLongOrNull) ?: 0,
        )
        account.validationError()?.let { throw IllegalArgumentException(it) }
        account
    }

    /** The issuer is always written before the ':' (even when empty), so labels may contain ':'. */
    fun format(account: Account): String = buildString {
        append("otpauth://").append(account.type.name.lowercase()).append('/')
        append(encode(account.issuer)).append(':').append(encode(account.label))
        append("?secret=").append(account.secret)
        if (account.issuer.isNotEmpty()) append("&issuer=").append(encode(account.issuer))
        append("&algorithm=").append(account.algorithm.name)
        append("&digits=").append(account.digits)
        when (account.type) {
            OtpType.TOTP -> append("&period=").append(account.period)
            OtpType.HOTP -> append("&counter=").append(account.counter)
        }
    }

    private fun issuerAndLabel(path: String, issuerParam: String): Pair<String, String> = when {
        issuerParam.isNotEmpty() && path.startsWith("$issuerParam:") ->
            issuerParam to path.removePrefix("$issuerParam:")
        ':' in path -> issuerParam.ifEmpty { path.substringBefore(':') } to path.substringAfter(':')
        else -> issuerParam to path
    }.let { (issuer, label) -> issuer.trim() to label.trim() }

    private fun parseQuery(rawQuery: String?): Map<String, String> =
        rawQuery.orEmpty().split('&')
            .filter { '=' in it }
            .associate { decode(it.substringBefore('=')) to decode(it.substringAfter('=')) }

    private fun <T : Any> Map<String, String>.number(name: String, parse: (String) -> T?): T? =
        get(name)?.let { parse(it.trim()) ?: throw IllegalArgumentException("Invalid $name: $it") }

    private fun decode(text: String): String = try {
        URLDecoder.decode(text, UTF_8)
    } catch (e: IllegalArgumentException) {
        throw IllegalArgumentException("This QR code isn't a valid link.")
    }

    private fun encode(text: String): String = URLEncoder.encode(text, UTF_8).replace("+", "%20")
}
