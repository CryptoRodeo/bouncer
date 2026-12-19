package io.github.cryptorodeo.bouncer.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.SimpleLightScreen
import com.thelightphone.sdk.ui.LightBarButton
import io.github.cryptorodeo.bouncer.otp.OtpAlgorithm
import io.github.cryptorodeo.bouncer.otp.OtpType

class AdvancedScreen(
    sealedActivity: SealedLightActivity,
    initial: AccountInput,
) : SimpleLightScreen<AccountInput>(sealedActivity) {

    private var input by mutableStateOf(initial)

    @Composable
    override fun Content() {
        BouncerScreen(
            title = "Advanced",
            onBack = { goBack() },
            bottomBar = listOf(LightBarButton.Text(text = "DONE", onClick = { goBack(input) })),
        ) {
            MenuRow("Algorithm: ${input.algorithm}") { input = input.copy(algorithm = input.algorithm.next()) }
            TextFieldRow("Digits:", input.digits, "6") { input = input.copy(digits = it) }
            when (input.type) {
                OtpType.TOTP -> TextFieldRow("Period (seconds):", input.period, "30") { input = input.copy(period = it) }
                OtpType.HOTP -> TextFieldRow("Counter:", input.counter, "0") { input = input.copy(counter = it) }
            }
        }
    }
}

private fun OtpAlgorithm.next() = OtpAlgorithm.entries[(ordinal + 1) % OtpAlgorithm.entries.size]
