package io.github.cryptorodeo.bouncer.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewModelScope
import com.thelightphone.sdk.InitialScreen
import com.thelightphone.sdk.LightScreen
import com.thelightphone.sdk.LightViewModel
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.SimpleLightScreen
import com.thelightphone.sdk.ui.LightBarButton
import io.github.cryptorodeo.bouncer.otp.StoredAccount
import io.github.cryptorodeo.bouncer.storage.AccountRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class HomeViewModel(private val repository: AccountRepository) : LightViewModel<Unit>() {
    private val _accounts = MutableStateFlow<List<StoredAccount>>(emptyList())
    val accounts = _accounts.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message = _message.asStateFlow()

    // The initial screen gets no onScreenShow on launch, only when returned to.
    init {
        reload()
    }

    override fun onScreenShow(screen: SimpleLightScreen<Unit>) = reload()

    fun showMessage(text: String) {
        _message.value = text
    }

    fun dismissMessage() {
        _message.value = null
    }

    private fun reload() {
        viewModelScope.launch(Dispatchers.IO) { _accounts.value = repository.list() }
    }
}

@InitialScreen
class HomeScreen(sealedActivity: SealedLightActivity) : LightScreen<Unit, HomeViewModel>(sealedActivity) {
    private val repository = AccountRepository.get(lightContext)

    override val viewModelClass = HomeViewModel::class.java
    override fun createViewModel() = HomeViewModel(repository)

    @Composable
    override fun Content() {
        val accounts by viewModel.accounts.collectAsState()
        val message by viewModel.message.collectAsState()

        BouncerScreen(
            title = "Bouncer",
            bottomBar = listOf(
                LightBarButton.Text(text = "ADD", onClick = ::openAdd),
                LightBarButton.Text(text = "BACKUP", onClick = ::openBackup),
            ),
            message = message,
            onDismissMessage = viewModel::dismissMessage,
        ) {
            if (accounts.isEmpty()) Paragraph("No accounts yet.")
            accounts.forEach { account -> AccountListRow(account) { openCode(account.id) } }
        }
    }

    private fun openCode(id: Long) {
        navigateTo(screenFactory = { CodeScreen(it, id, repository) })
    }

    private fun openBackup() {
        navigateTo(screenFactory = { BackupScreen(it, repository) })
    }

    private fun openAdd() {
        navigateTo(screenFactory = { AddChoiceScreen(it, repository) }) { result ->
            result.fold(
                onSuccess = { openCode(it.id) },
                onFailure = { viewModel.showMessage(it.message ?: "Couldn't add the account.") },
            )
        }
    }
}
