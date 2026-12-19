package io.github.cryptorodeo.bouncer.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import com.thelightphone.sdk.LightScreen
import com.thelightphone.sdk.LightViewModel
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.SimpleLightScreen
import com.thelightphone.sdk.textentry.LightTextEditResult
import io.github.cryptorodeo.bouncer.backup.BackupFile
import io.github.cryptorodeo.bouncer.backup.BackupKey
import io.github.cryptorodeo.bouncer.storage.AccountRepository
import io.github.cryptorodeo.bouncer.storage.RestoreResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class BackupViewModel(private val repository: AccountRepository) : LightViewModel<Unit>() {
    data class State(
        val isOn: Boolean = false,
        val importFile: String? = null,
        val working: Boolean = false,
        val message: String? = null,
    )

    private val _state = MutableStateFlow(State())
    val state = _state.asStateFlow()
    val lastError = repository.backup.lastError

    init {
        refresh()
    }

    override fun onScreenShow(screen: SimpleLightScreen<Unit>) = refresh()

    fun dismissMessage() {
        _state.update { it.copy(message = null) }
    }

    fun setPassword(password: String, confirmation: String) {
        when {
            password.length < BackupKey.MIN_PASSWORD_LENGTH ->
                show("Use at least ${BackupKey.MIN_PASSWORD_LENGTH} characters.")
            password != confirmation -> show("The passwords don't match.")
            else -> work {
                repository.turnOnBackup(BackupKey.create(password))
                repository.backup.lastError.value
                    ?.let { "Backup is on, but the first backup failed: $it" }
                    ?: "Backup is on. Turn it on for Bouncer in Settings > Backups > Sources so it reaches your cloud storage."
            }
        }
    }

    fun turnOff() = work {
        repository.turnOffBackup()
        "Backup is off. Copies already in your cloud storage stay there."
    }

    fun restore(password: String) {
        val path = _state.value.importFile ?: return
        work {
            val bytes = repository.backup.readImport(path) ?: error("The import file is gone.")
            val restored = BackupFile.decode(bytes, password)
            val result = repository.restore(restored.accounts, restored.key)
            repository.backup.deleteImport(path)
            restoreMessage(result)
        }
    }

    /** Runs [task] off the main thread and shows the message it returns, or its error. Ignored while busy. */
    private fun work(task: () -> String) {
        if (_state.value.working) return
        _state.update { it.copy(working = true) }
        viewModelScope.launch {
            val (message, status) = withContext(Dispatchers.IO) {
                val message = runCatching(task).getOrElse { it.message ?: "Something went wrong." }
                message to readStatus()
            }
            _state.update { it.copy(isOn = status.first, importFile = status.second, working = false, message = message) }
        }
    }

    private fun restoreMessage(result: RestoreResult): String {
        val restored = "Restored ${accounts(result.restored)}."
        return if (result.kept > 0) "$restored Kept ${result.kept} already on this phone." else restored
    }

    private fun accounts(count: Int) = if (count == 1) "1 account" else "$count accounts"

    private fun show(message: String) {
        _state.update { it.copy(message = message) }
    }

    private fun readStatus(): Pair<Boolean, String?> {
        val backup = repository.backup
        return backup.isOn to backup.importFile()
    }

    private fun refresh() {
        viewModelScope.launch(Dispatchers.IO) {
            val (isOn, importFile) = readStatus()
            _state.update { it.copy(isOn = isOn, importFile = importFile) }
        }
    }
}


class BackupScreen(
    sealedActivity: SealedLightActivity,
    private val repository: AccountRepository,
) : LightScreen<Unit, BackupViewModel>(sealedActivity) {

    override val viewModelClass = BackupViewModel::class.java
    override fun createViewModel() = BackupViewModel(repository)

    /** The first password entry, waiting for this screen to be shown again before asking to confirm it. */
    private var passwordToConfirm by mutableStateOf<String?>(null)

    @Composable
    override fun Content() {
        val state by viewModel.state.collectAsState()
        val lastError by viewModel.lastError.collectAsState()

        // Asking from here, rather than straight from the first prompt's result, gives the confirm prompt
        // its own empty field: back-to-back SDK editors otherwise share one, or the second gets closed.
        LaunchedEffect(passwordToConfirm) {
            val password = passwordToConfirm ?: return@LaunchedEffect
            passwordToConfirm = null
            askForPassword("Confirm password") { confirmation -> viewModel.setPassword(password, confirmation) }
        }

        BouncerScreen(
            title = "Backup",
            onBack = { goBack() },
            message = state.message,
            onDismissMessage = viewModel::dismissMessage,
        ) {
            when {
                state.working -> Paragraph("Working…")
                state.isOn -> {
                    Paragraph("Backup is on. Bouncer saves an encrypted copy of your accounts after every change.")
                    lastError?.let { Paragraph("Last backup failed: $it") }
                    MenuRow("Change password", ::askForNewPassword)
                    MenuRow("Turn off backup", viewModel::turnOff)
                }
                else -> {
                    Paragraph("Backup is off.")
                    MenuRow("Turn on backup", ::askForNewPassword)
                }
            }
            if (!state.working) {
                if (state.importFile != null) MenuRow("Restore from import", ::askForRestorePassword)
                Paragraph(RESTORE_STEPS)
            }
        }
    }

    private fun askForNewPassword() {
        askForPassword("Backup password (can't be recovered)") { passwordToConfirm = it }
    }

    private fun askForRestorePassword() {
        askForPassword("Backup password", viewModel::restore)
    }

    private fun askForPassword(title: String, onSubmit: (String) -> Unit) {
        editText(title = title, text = "", singleLine = true, autoCapitalize = false, password = true) { result ->
            if (result is LightTextEditResult.Submitted) onSubmit(result.text)
        }
    }

    private companion object {
        const val RESTORE_STEPS =
            "To restore on a new phone, do it before turning on backup: download accounts.bouncer from the " +
                "newest backup folder that still has your accounts, upload it to Bouncer's Import folder with " +
                "the Tool Manager, then tap Restore from import."
    }
}
