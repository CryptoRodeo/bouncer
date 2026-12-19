package io.github.cryptorodeo.bouncer.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewModelScope
import com.thelightphone.sdk.LightScreen
import com.thelightphone.sdk.LightViewModel
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.ui.LightBarButton
import io.github.cryptorodeo.bouncer.otp.OtpType
import io.github.cryptorodeo.bouncer.otp.StoredAccount
import io.github.cryptorodeo.bouncer.storage.AccountRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AccountFormViewModel(
    private val repository: AccountRepository,
    private val accountId: Long?,
) : LightViewModel<StoredAccount>() {
    private val _input = MutableStateFlow(AccountInput())
    val input = _input.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message = _message.asStateFlow()

    /** The stored secret when editing; null if there isn't one or it can't be read. */
    private var keptSecret: String? = null

    init {
        if (accountId != null) {
            viewModelScope.launch(Dispatchers.IO) {
                repository.get(accountId)?.let { _input.value = AccountInput.from(it) }
                keptSecret = runCatching { repository.secret(accountId) }.getOrNull()
            }
        }
    }

    fun edit(change: AccountInput.() -> AccountInput) {
        _input.update { it.change() }
    }

    fun dismissMessage() {
        _message.value = null
    }

    private var saving = false

    /** Ignores taps while a save is in flight, so [onSaved] runs at most once. */
    fun save(onSaved: (StoredAccount) -> Unit) {
        if (saving) return
        val account = _input.value.validate(keptSecret).getOrElse {
            _message.value = it.message
            return
        }
        saving = true
        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) {
                when {
                    accountId != null -> repository.update(accountId, account)
                    repository.exists(account.issuer, account.label) -> Result.failure(
                        IllegalArgumentException("An account with this issuer and name already exists. Edit it instead."),
                    )
                    else -> Result.success(repository.add(account))
                }
            }
            saved.fold(onSuccess = onSaved, onFailure = {
                saving = false
                _message.value = it.message
            })
        }
    }
}

class AccountFormScreen(
    sealedActivity: SealedLightActivity,
    private val repository: AccountRepository,
    private val accountId: Long?,
) : LightScreen<StoredAccount, AccountFormViewModel>(sealedActivity) {

    override val viewModelClass = AccountFormViewModel::class.java
    override fun createViewModel() = AccountFormViewModel(repository, accountId)

    @Composable
    override fun Content() {
        val input by viewModel.input.collectAsState()
        val message by viewModel.message.collectAsState()

        BouncerScreen(
            title = if (accountId == null) "New account" else "Edit account",
            onBack = { goBack() },
            bottomBar = listOf(LightBarButton.Text(text = "SAVE", onClick = { viewModel.save { goBack(it) } })),
            message = message,
            onDismissMessage = viewModel::dismissMessage,
        ) {
            TextFieldRow("Issuer:", input.issuer, "e.g. GitHub") { viewModel.edit { copy(issuer = it) } }
            TextFieldRow("Account:", input.label, "e.g. you@example.com") { viewModel.edit { copy(label = it) } }
            TextFieldRow(
                label = "Secret:",
                value = input.secret,
                placeholder = if (accountId == null) "from the service's setup page" else "unchanged",
                password = true,
            ) { viewModel.edit { copy(secret = it) } }
            MenuRow("Type: ${input.type}") { viewModel.edit { copy(type = type.toggled()) } }
            MenuRow("Advanced") { openAdvanced(input) }
        }
    }

    private fun openAdvanced(input: AccountInput) {
        navigateTo(screenFactory = { AdvancedScreen(it, input) }) { updated -> viewModel.edit { updated } }
    }
}

private fun OtpType.toggled() = if (this == OtpType.TOTP) OtpType.HOTP else OtpType.TOTP
