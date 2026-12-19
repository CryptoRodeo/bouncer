package io.github.cryptorodeo.bouncer.ui

import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.thelightphone.sdk.LightQrCodeScanner
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.SimpleLightScreen
import com.thelightphone.sdk.ui.LightTheme
import com.thelightphone.sdk.ui.LightThemeController
import com.thelightphone.sdk.ui.LightThemeTokens
import io.github.cryptorodeo.bouncer.otp.OtpAuthUri
import io.github.cryptorodeo.bouncer.otp.StoredAccount
import io.github.cryptorodeo.bouncer.storage.AccountRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class QrScanScreen(
    sealedActivity: SealedLightActivity,
    private val repository: AccountRepository,
) : SimpleLightScreen<Result<StoredAccount>>(sealedActivity) {

    @Composable
    override fun Content() {
        val themeColors by LightThemeController.colors.collectAsState()
        var scanned by remember { mutableStateOf<String?>(null) }

        LightTheme(colors = themeColors) {
            LightQrCodeScanner(
                title = "Scan QR Code",
                onScanned = { scanned = it },
                onBack = { goBack() },
                modifier = Modifier.background(LightThemeTokens.colors.background),
            )
        }

        LaunchedEffect(scanned) {
            val text = scanned ?: return@LaunchedEffect
            val result = OtpAuthUri.parse(text).mapCatching { account ->
                withContext(Dispatchers.IO) { repository.add(account) }
            }
            goBack(result)
        }
    }
}
