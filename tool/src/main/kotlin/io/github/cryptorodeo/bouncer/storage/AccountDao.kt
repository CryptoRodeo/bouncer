package io.github.cryptorodeo.bouncer.storage

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update

@Dao
interface AccountDao {
    @Query("SELECT * FROM accounts ORDER BY issuer COLLATE NOCASE, label COLLATE NOCASE")
    fun list(): List<AccountEntity>

    @Query("SELECT * FROM accounts WHERE id = :id")
    fun get(id: Long): AccountEntity?

    @Query("SELECT * FROM accounts WHERE issuer = :issuer COLLATE NOCASE AND label = :label COLLATE NOCASE LIMIT 1")
    fun find(issuer: String, label: String): AccountEntity?

    @Insert
    fun insert(account: AccountEntity): Long

    @Update
    fun update(account: AccountEntity): Int

    @Query("DELETE FROM accounts WHERE id = :id")
    fun delete(id: Long): Int
}
