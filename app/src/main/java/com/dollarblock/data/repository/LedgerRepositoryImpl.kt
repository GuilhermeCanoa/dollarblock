package com.dollarblock.data.repository

import android.util.Log
import com.dollarblock.core.analytics.Analytics
import com.dollarblock.core.analytics.analyticsEventFor
import com.dollarblock.data.local.db.dao.LedgerDao
import com.dollarblock.data.local.db.entity.LedgerEventEntity
import com.dollarblock.domain.ledger.ConfigTimeline
import com.dollarblock.domain.model.LedgerEvent
import com.dollarblock.domain.model.LedgerSource
import com.dollarblock.domain.model.LedgerType
import com.dollarblock.domain.repository.LedgerRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LedgerRepositoryImpl @Inject constructor(
    private val ledgerDao: LedgerDao,
    private val analytics: Analytics,
) : LedgerRepository {

    /** Escopo das escritas "dispare e esqueça" ([post]): não morre com a tela que pediu. */
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Serializa a checagem de guarda: o resume da tela e o Worker podem chegar juntos. */
    private val guardMutex = Mutex()

    override fun observeAll(): Flow<List<LedgerEvent>> =
        ledgerDao.observeAll().map { rows -> rows.mapNotNull { it.toDomain() } }

    override suspend fun getAll(): List<LedgerEvent> = ledgerDao.getAll().mapNotNull { it.toDomain() }

    override suspend fun getForPackage(packageName: String): List<LedgerEvent> =
        ledgerDao.getForPackage(packageName).mapNotNull { it.toDomain() }

    override suspend fun record(
        type: LedgerType,
        source: LedgerSource,
        packageName: String?,
        appLabel: String?,
        oldValue: String?,
        newValue: String?,
        usedMillisAtEvent: Long?,
        meta: String?,
    ) {
        val now = System.currentTimeMillis()
        val event = LedgerEvent(
            timestamp = now,
            epochDay = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay(),
            type = type,
            packageName = packageName,
            appLabel = appLabel,
            oldValue = oldValue,
            newValue = newValue,
            usedMillisAtEvent = usedMillisAtEvent,
            source = source,
            meta = meta,
        )
        ledgerDao.insert(LedgerEventEntity.from(event))
        Log.d(TAG, "ledger: $type pkg=$packageName $oldValue -> $newValue src=$source")
        // Métrica (E22): só a categoria da ação, nunca o app nem os valores.
        analyticsEventFor(type, oldValue, newValue)?.let(analytics::log)
    }

    override fun post(
        type: LedgerType,
        source: LedgerSource,
        packageName: String?,
        appLabel: String?,
        oldValue: String?,
        newValue: String?,
        meta: String?,
    ) {
        appScope.launch {
            runCatching {
                record(type, source, packageName, appLabel, oldValue, newValue, meta = meta)
            }.onFailure { Log.e(TAG, "ledger write failed: $type", it) }
        }
    }

    override suspend fun recordGuardState(current: Map<String, Boolean>) {
        guardMutex.withLock {
            val lastKnown = ConfigTimeline.lastGuardState(ledgerDao.getGuardEvents().mapNotNull { it.toDomain() })
            ConfigTimeline.guardChanges(lastKnown, current).forEach { (permission, granted) ->
                record(
                    type = if (granted) LedgerType.GUARD_ON else LedgerType.GUARD_OFF,
                    source = LedgerSource.SYSTEM,
                    newValue = permission,
                )
            }
        }
    }

    private companion object {
        const val TAG = "DollarBlockLedger"
    }
}
