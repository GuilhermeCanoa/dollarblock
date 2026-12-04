package com.dollarblock.data.local.db.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.dollarblock.domain.model.LedgerEvent
import com.dollarblock.domain.model.LedgerSource
import com.dollarblock.domain.model.LedgerType

/**
 * Livro-razão (E28): append-only. Nenhum DAO faz UPDATE ou DELETE aqui — só o reset de dados
 * do usuário apaga a tabela inteira. `type`/`source` são texto (o `name` do enum) para um valor
 * novo nunca exigir migração.
 */
@Entity(
    tableName = "ledger_events",
    indices = [Index(value = ["packageName", "timestamp"]), Index(value = ["type"])],
)
data class LedgerEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val epochDay: Long,
    val type: String,
    val packageName: String?,
    val appLabel: String?,
    val oldValue: String?,
    val newValue: String?,
    val usedMillisAtEvent: Long?,
    val source: String,
    val meta: String?,
) {
    /** Null quando o tipo não existe mais nesta versão do app: o evento é ignorado. */
    fun toDomain(): LedgerEvent? {
        val type = LedgerType.entries.firstOrNull { it.name == type } ?: return null
        return LedgerEvent(
            id = id,
            timestamp = timestamp,
            epochDay = epochDay,
            type = type,
            packageName = packageName,
            appLabel = appLabel,
            oldValue = oldValue,
            newValue = newValue,
            usedMillisAtEvent = usedMillisAtEvent,
            source = LedgerSource.entries.firstOrNull { it.name == source } ?: LedgerSource.SYSTEM,
            meta = meta,
        )
    }

    companion object {
        fun from(event: LedgerEvent) = LedgerEventEntity(
            id = event.id,
            timestamp = event.timestamp,
            epochDay = event.epochDay,
            type = event.type.name,
            packageName = event.packageName,
            appLabel = event.appLabel,
            oldValue = event.oldValue,
            newValue = event.newValue,
            usedMillisAtEvent = event.usedMillisAtEvent,
            source = event.source.name,
            meta = event.meta,
        )
    }
}
