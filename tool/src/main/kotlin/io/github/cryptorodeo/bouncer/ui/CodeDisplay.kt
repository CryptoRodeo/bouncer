package io.github.cryptorodeo.bouncer.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.gridUnitsAsDp
import io.github.cryptorodeo.bouncer.otp.OtpGenerator
import io.github.cryptorodeo.bouncer.otp.OtpType
import io.github.cryptorodeo.bouncer.otp.StoredAccount
import kotlinx.coroutines.delay

@Composable
fun CodeDisplay(account: StoredAccount, secret: String) {
    LightText(
        text = account.issuer.ifBlank { "Unknown" },
        variant = LightTextVariant.Copy,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(top = 1.5f.gridUnitsAsDp()),
    )
    LightText(
        text = "(${account.label.ifBlank { "—" }})",
        variant = LightTextVariant.Copy,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
    when (account.type) {
        OtpType.TOTP -> TotpCode(account, secret)
        OtpType.HOTP -> HotpCode(account, secret)
    }
}

@Composable
private fun TotpCode(account: StoredAccount, secret: String) {
    val now by produceState(initialValue = unixTime()) {
        while (true) {
            value = unixTime()
            delay(1000)
        }
    }
    val totp = remember(now, account, secret) {
        OtpGenerator.totp(secret, account.period, account.digits, account.algorithm, now)
    }
    CodeText(totp.code)
    Detail("Expires in: ${formatCountdown(totp.remainingSeconds)}")
}

@Composable
private fun HotpCode(account: StoredAccount, secret: String) {
    val code = remember(account, secret) {
        OtpGenerator.hotp(secret, account.counter, account.digits, account.algorithm)
    }
    CodeText(code)
    Detail("Counter: ${account.counter}")
}

@Composable
private fun CodeText(code: String) {
    LightText(
        text = code,
        variant = LightTextVariant.Title,
        modifier = Modifier.padding(top = 0.5f.gridUnitsAsDp()),
    )
}

@Composable
private fun Detail(text: String) {
    LightText(
        text = text,
        variant = LightTextVariant.Copy,
        modifier = Modifier.padding(top = 0.5f.gridUnitsAsDp()),
    )
}

private fun unixTime() = System.currentTimeMillis() / 1000

internal fun formatCountdown(totalSeconds: Int): String =
    "${totalSeconds / 60}:${(totalSeconds % 60).toString().padStart(2, '0')}"
