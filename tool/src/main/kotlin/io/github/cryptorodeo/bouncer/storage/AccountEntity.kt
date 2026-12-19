package io.github.cryptorodeo.bouncer.storage

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import io.github.cryptorodeo.bouncer.otp.OtpAlgorithm
import io.github.cryptorodeo.bouncer.otp.OtpType
import io.github.cryptorodeo.bouncer.otp.StoredAccount

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val issuer: String,
    val label: String,
    val type: OtpType,
    val algorithm: OtpAlgorithm,
    val digits: Int,
    val period: Int,
    val counter: Long,
    @ColumnInfo(name = "encrypted_secret") val encryptedSecret: ByteArray,
) {
    fun toStored() = StoredAccount(id, issuer, label, type, algorithm, digits, period, counter)
}
