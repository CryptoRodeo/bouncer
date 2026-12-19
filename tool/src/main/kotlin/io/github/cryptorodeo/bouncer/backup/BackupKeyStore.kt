package io.github.cryptorodeo.bouncer.backup

import io.github.cryptorodeo.bouncer.storage.SecretCipher
import java.io.File

/** Keeps the backup key on this phone, sealed by the Keystore, so backups run without the password. */
class BackupKeyStore(filesDir: File, private val cipher: SecretCipher) {
    private val file = File(filesDir, "backup_key.bin")

    fun exists(): Boolean = file.isFile

    fun load(): BackupKey = BackupKey.fromBytes(cipher.decrypt(file.readBytes()))

    fun save(key: BackupKey) {
        val temp = File(file.parentFile, "${file.name}.tmp")
        temp.writeBytes(cipher.encrypt(key.toBytes()))
        check(temp.renameTo(file)) { "Couldn't save the backup key." }
    }

    fun delete() {
        file.delete()
    }
}
