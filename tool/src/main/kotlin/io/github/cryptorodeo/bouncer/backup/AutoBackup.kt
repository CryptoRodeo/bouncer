package io.github.cryptorodeo.bouncer.backup

import com.thelightphone.sdk.LightFileShare
import io.github.cryptorodeo.bouncer.otp.Account
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Rewrites the encrypted backup file after every change. LightOS uploads it when the user has
 * backups on, because the file lives in a Tool Manager folder flagged `canBeBackedUp`.
 */
class AutoBackup(
    private val keyStore: BackupKeyStore,
    private val fileShare: LightFileShare,
) {
    private val _lastError = MutableStateFlow<String?>(null)

    /** Why the most recent write failed; cleared by the next successful one. */
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    val isOn: Boolean get() = keyStore.exists()

    /** Never throws: a failed backup must not undo the account change that triggered it. */
    fun write(accounts: () -> List<Account>) {
        if (!isOn) return
        runCatching { fileShare.writeBytes(BACKUP_FILE, BackupFile.encode(accounts(), keyStore.load())) }
            .onSuccess { _lastError.value = null }
            .onFailure(::recordFailure)
    }

    /** Writes nothing while there are no accounts, so a new phone can't bury the real backup with an empty one. */
    fun turnOn(key: BackupKey, accounts: () -> List<Account>) {
        keyStore.save(key)
        runCatching(accounts)
            .onSuccess { current -> if (current.isEmpty()) _lastError.value = null else write { current } }
            .onFailure(::recordFailure)
    }

    fun turnOff() {
        keyStore.delete()
        fileShare.delete(BACKUP_FILE)
        _lastError.value = null
    }

    fun importFile(): String? =
        fileShare.list(IMPORT_DIR)
            .filter { it.isFile && it.name.endsWith(EXTENSION) }
            .maxByOrNull { it.lastModified }
            ?.let { "$IMPORT_DIR/${it.name}" }

    fun readImport(path: String): ByteArray? = fileShare.readStream(path) { it.readBytes() }

    fun deleteImport(path: String) {
        fileShare.delete(path)
    }

    private fun recordFailure(error: Throwable) {
        _lastError.value = error.message ?: "Backup failed"
    }

    companion object {
        const val BACKUP_DIR = "backup"
        const val IMPORT_DIR = "import"
        const val EXTENSION = ".bouncer"
        const val BACKUP_FILE = "$BACKUP_DIR/accounts$EXTENSION"
    }
}
