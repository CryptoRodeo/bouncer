package io.github.cryptorodeo.bouncer.storage

import com.thelightphone.sdk.SealedLightContext
import com.thelightphone.sdk.buildDatabase
import io.github.cryptorodeo.bouncer.backup.AutoBackup
import io.github.cryptorodeo.bouncer.backup.BackupKey
import io.github.cryptorodeo.bouncer.backup.BackupKeyStore
import io.github.cryptorodeo.bouncer.backup.planRestore
import io.github.cryptorodeo.bouncer.otp.Account
import io.github.cryptorodeo.bouncer.otp.StoredAccount
import java.io.File

data class RestoreResult(val restored: Int, val kept: Int)

/**
 * The single place accounts change. Every change is followed by a backup.
 * Changes are synchronized so backups are written in the same order as the changes.
 * All methods block: call them off the main thread.
 */
class AccountRepository(
    private val dao: AccountDao,
    private val cipher: SecretCipher,
    val backup: AutoBackup,
) {
    fun list(): List<StoredAccount> = dao.list().map { it.toStored() }

    fun get(id: Long): StoredAccount? = dao.get(id)?.toStored()

    fun secret(id: Long): String? = dao.get(id)?.let(::decryptSecret)

    fun exists(issuer: String, label: String): Boolean = dao.find(issuer, label) != null

    /** Replaces an existing account with the same issuer and name, like re-scanning a QR code should. */
    @Synchronized
    fun add(account: Account): StoredAccount {
        val id = save(account)
        backUp()
        return checkNotNull(get(id))
    }

    @Synchronized
    fun update(id: Long, account: Account): Result<StoredAccount> {
        val clash = dao.find(account.issuer, account.label)
        if (clash != null && clash.id != id) {
            return Result.failure(IllegalArgumentException("Another account already uses this issuer and name."))
        }
        dao.update(account.toEntity(id))
        backUp()
        return Result.success(checkNotNull(get(id)))
    }

    @Synchronized
    fun delete(id: Long) {
        dao.delete(id)
        backUp()
    }

    @Synchronized
    fun advanceCounter(id: Long): StoredAccount? {
        val entity = dao.get(id) ?: return null
        val advanced = entity.copy(counter = entity.counter + 1)
        dao.update(advanced)
        backUp()
        return advanced.toStored()
    }

    /** Keeps an existing backup key; adopts [keyIfBackupOff] otherwise. */
    @Synchronized
    fun restore(restored: List<Account>, keyIfBackupOff: BackupKey): RestoreResult {
        val existing = list()
        val unreadableIds = existing.filter { runCatching { secret(it.id) }.isFailure }.map { it.id }.toSet()
        val plan = planRestore(existing, restored, unreadableIds)
        plan.toSave.forEach { save(it) }
        plan.counterRaises.forEach { (id, counter) -> setCounter(id, counter) }
        if (backup.isOn) backUp() else backup.turnOn(keyIfBackupOff, ::allAccounts)
        return RestoreResult(restored = plan.toSave.size, kept = plan.kept)
    }

    @Synchronized
    fun turnOnBackup(key: BackupKey) {
        backup.turnOn(key, ::allAccounts)
    }

    @Synchronized
    fun turnOffBackup() {
        backup.turnOff()
    }

    private fun save(account: Account): Long {
        val existing = dao.find(account.issuer, account.label)
        return if (existing == null) {
            dao.insert(account.toEntity(id = 0))
        } else {
            dao.update(account.toEntity(existing.id))
            existing.id
        }
    }

    private fun setCounter(id: Long, counter: Long) {
        dao.get(id)?.let { dao.update(it.copy(counter = counter)) }
    }

    private fun backUp() = backup.write(::allAccounts)

    private fun allAccounts(): List<Account> = dao.list().map { it.toAccount() }

    private fun decryptSecret(entity: AccountEntity): String =
        String(cipher.decrypt(entity.encryptedSecret), Charsets.UTF_8)

    private fun Account.toEntity(id: Long) = AccountEntity(
        id = id,
        issuer = issuer,
        label = label,
        type = type,
        algorithm = algorithm,
        digits = digits,
        period = period,
        counter = counter,
        encryptedSecret = cipher.encrypt(secret.toByteArray(Charsets.UTF_8)),
    )

    private fun AccountEntity.toAccount() =
        Account(issuer, label, decryptSecret(this), type, algorithm, digits, period, counter)

    companion object {
        @Volatile
        private var instance: AccountRepository? = null

        fun get(context: SealedLightContext): AccountRepository =
            instance ?: synchronized(this) { instance ?: create(context).also { instance = it } }

        private fun create(context: SealedLightContext): AccountRepository {
            val cipher = SecretCipher()
            val database = context.buildDatabase(AccountDatabase::class.java, "accounts.db")
            val backup = AutoBackup(BackupKeyStore(context.filesDir, cipher), context.fileShare)
            createSharedFolders(context.filesDir)
            return AccountRepository(database.accountDao(), cipher, backup)
        }

        /** The Tool Manager shows these folders, so they must exist before the first backup or import. */
        private fun createSharedFolders(filesDir: File) {
            listOf(AutoBackup.BACKUP_DIR, AutoBackup.IMPORT_DIR).forEach { File(filesDir, "$SHARED_DIR/$it").mkdirs() }
        }

        /** LightFileShare's root; the SDK's own constant (`LightFileProvider.SHARED_DIR`) is internal. */
        private const val SHARED_DIR = "shared"
    }
}
