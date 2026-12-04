package com.dollarblock.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.dollarblock.data.local.db.entity.LedgerEventEntity
import kotlinx.coroutines.flow.Flow

/** Livro-razão (E28): só insere e lê. Não adicione UPDATE nem DELETE de linha. */
@Dao
interface LedgerDao {

    @Insert
    suspend fun insert(event: LedgerEventEntity): Long

    @Query("SELECT * FROM ledger_events ORDER BY timestamp ASC, id ASC")
    fun observeAll(): Flow<List<LedgerEventEntity>>

    @Query("SELECT * FROM ledger_events ORDER BY timestamp ASC, id ASC")
    suspend fun getAll(): List<LedgerEventEntity>

    @Query("SELECT * FROM ledger_events WHERE packageName = :packageName ORDER BY timestamp ASC, id ASC")
    suspend fun getForPackage(packageName: String): List<LedgerEventEntity>

    @Query("SELECT * FROM ledger_events WHERE type IN ('GUARD_ON', 'GUARD_OFF') ORDER BY timestamp ASC, id ASC")
    suspend fun getGuardEvents(): List<LedgerEventEntity>
}
