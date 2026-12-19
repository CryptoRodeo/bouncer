package io.github.cryptorodeo.bouncer.ui

import androidx.compose.runtime.Composable
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.SimpleLightScreen
import io.github.cryptorodeo.bouncer.otp.StoredAccount
import io.github.cryptorodeo.bouncer.storage.AccountRepository

/** Passes the added account (or why adding failed) back to the home screen. */
class AddChoiceScreen(
    sealedActivity: SealedLightActivity,
    private val repository: AccountRepository,
) : SimpleLightScreen<Result<StoredAccount>>(sealedActivity) {

    @Composable
    override fun Content() {
        BouncerScreen(title = "Add account", onBack = { goBack() }) {
            MenuRow("Scan QR code") {
                navigateTo(screenFactory = { QrScanScreen(it, repository) }) { result -> goBack(result) }
            }
            MenuRow("Enter manually") {
                navigateTo(screenFactory = { AccountFormScreen(it, repository, accountId = null) }) { saved ->
                    goBack(Result.success(saved))
                }
            }
        }
    }
}
