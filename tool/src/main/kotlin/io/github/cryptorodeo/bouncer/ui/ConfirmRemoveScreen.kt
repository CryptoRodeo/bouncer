package io.github.cryptorodeo.bouncer.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.SimpleLightScreen
import com.thelightphone.sdk.ui.LightBarButton
import io.github.cryptorodeo.bouncer.otp.StoredAccount
import io.github.cryptorodeo.bouncer.storage.AccountRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ConfirmRemoveScreen(
    sealedActivity: SealedLightActivity,
    private val account: StoredAccount,
    private val repository: AccountRepository,
) : SimpleLightScreen<Boolean>(sealedActivity) {

    @Composable
    override fun Content() {
        val scope = rememberCoroutineScope()
        var removing by remember { mutableStateOf(false) }

        BouncerScreen(
            title = account.displayName,
            onBack = { goBack(false) },
            bottomBar = listOf(
                LightBarButton.Text(
                    text = "CONFIRM",
                    onClick = {
                        if (!removing) {
                            removing = true
                            scope.launch {
                                withContext(Dispatchers.IO) { repository.delete(account.id) }
                                goBack(true)
                            }
                        }
                    },
                ),
            ),
        ) {
            Paragraph("Are you sure you'd like to remove this account?")
        }
    }
}
