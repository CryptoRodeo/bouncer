package io.github.cryptorodeo.bouncer.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewModelScope
import com.thelightphone.sdk.LightScreen
import com.thelightphone.sdk.LightViewModel
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.SimpleLightScreen
import com.thelightphone.sdk.ui.LightBarButton
import io.github.cryptorodeo.bouncer.otp.OtpType
import io.github.cryptorodeo.bouncer.otp.StoredAccount
import io.github.cryptorodeo.bouncer.storage.AccountRepository
import io.github.cryptorodeo.bouncer.storage.MissingKeyException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class CodeViewModel(
    private val repository: AccountRepository,
    private val accountId: Long,
) : LightViewModel<Unit>() {
    data class State(
        val account: StoredAccount? = null,
        val secret: String? = null,
        val unreadable: String? = null,
    )

    private val _state = MutableStateFlow(State())
    val state = _state.asStateFlow()

    init {
        load()
    }

    override fun onScreenShow(screen: SimpleLightScreen<Unit>) = load()

    /** HOTP only: moves to the next code. Viewing a code never uses one up. */
    fun next() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.advanceCounter(accountId)?.let { advanced -> _state.update { it.copy(account = advanced) } }
        }
    }

    private fun load() {
        viewModelScope.launch(Dispatchers.IO) {
            val account = repository.get(accountId)
            _state.value = try {
                State(account = account, secret = repository.secret(accountId))
            } catch (e: MissingKeyException) {
                State(account = account, unreadable = e.message)
            }
        }
    }
}

class CodeScreen(
    sealedActivity: SealedLightActivity,
    private val accountId: Long,
    private val repository: AccountRepository,
) : LightScreen<Unit, CodeViewModel>(sealedActivity) {

    override val viewModelClass = CodeViewModel::class.java
    override fun createViewModel() = CodeViewModel(repository, accountId)

    @Composable
    override fun Content() {
        val state by viewModel.state.collectAsState()
        val account = state.account
        val secret = state.secret
        val unreadable = state.unreadable

        BouncerScreen(
            title = account?.issuer?.ifBlank { null } ?: "Bouncer",
            onBack = { goBack() },
            bottomBar = if (account == null) emptyList() else actions(account, canShowCode = secret != null),
        ) {
            when {
                unreadable != null -> Paragraph(unreadable)
                account != null && secret != null -> CodeDisplay(account, secret)
                else -> Paragraph("Loading…")
            }
        }
    }

    private fun actions(account: StoredAccount, canShowCode: Boolean) = listOfNotNull(
        LightBarButton.Text(text = "NEXT", onClick = viewModel::next)
            .takeIf { account.type == OtpType.HOTP && canShowCode },
        LightBarButton.Text(text = "EDIT", onClick = { edit(account) }),
        LightBarButton.Text(text = "REMOVE", onClick = { confirmRemove(account) }),
    )

    private fun edit(account: StoredAccount) {
        navigateTo(screenFactory = { AccountFormScreen(it, repository, account.id) })
    }

    private fun confirmRemove(account: StoredAccount) {
        navigateTo(screenFactory = { ConfirmRemoveScreen(it, account, repository) }) { removed ->
            if (removed) goBack()
        }
    }
}
