package com.dollarblock.data.repository

import android.util.Log
import androidx.room.withTransaction
import com.dollarblock.data.local.db.DailyUsageDao
import com.dollarblock.data.local.db.DollarBlockDatabase
import com.dollarblock.data.local.db.MonitoredAppDao
import com.dollarblock.data.local.db.MonitoredAppEntity
import com.dollarblock.data.usage.UsageStatsProvider
import com.dollarblock.domain.model.LedgerSource
import com.dollarblock.domain.model.LedgerType
import com.dollarblock.domain.model.MonitoredAppUsage
import com.dollarblock.domain.repository.LedgerRepository
import com.dollarblock.domain.repository.MonitoredAppRepository
import com.dollarblock.data.usage.localEpochDayFlow
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MonitoredAppRepositoryImpl @Inject constructor(
    private val monitoredAppDao: MonitoredAppDao,
    private val dailyUsageDao: DailyUsageDao,
    private val usageStatsProvider: UsageStatsProvider,
    private val database: DollarBlockDatabase,
    private val ledgerRepository: LedgerRepository,
) : MonitoredAppRepository {

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeMonitoredAppsUsage(): Flow<List<MonitoredAppUsage>> {
        // O dia é reativo: com o processo vivo por dias, um `today` capturado aqui
        // congelava a tela Apps/Home no dia em que o ViewModel foi criado.
        return combine(
            monitoredAppDao.observeAll(),
            localEpochDayFlow().flatMapLatest { today -> dailyUsageDao.observeForDay(today) },
        ) { apps, usageToday ->
            val usageByPackage = usageToday.associateBy { it.packageName }
            apps.map { app ->
                val rawMillis = usageByPackage[app.packageName]?.usedMillis ?: 0L
                MonitoredAppUsage(
                    packageName = app.packageName,
                    appName = app.appName,
                    isMonitored = app.isMonitored,
                    dailyLimitMinutes = app.dailyLimitMinutes,
                    usedMinutesToday = (rawMillis / 60_000L).toInt(),
                )
            }
        }
    }

    private companion object {
        const val TAG = "DollarBlockRepo"
        const val BACKFILL_DAYS = 7
    }

    override suspend fun setMonitored(packageName: String, appName: String, isMonitored: Boolean) {
        val now = System.currentTimeMillis()
        val changed = database.withTransaction {
            val existing = monitoredAppDao.getByPackage(packageName)
            if (existing != null) {
                if (existing.isMonitored == isMonitored) return@withTransaction false
                monitoredAppDao.setMonitored(packageName, isMonitored)
            } else {
                monitoredAppDao.upsert(
                    MonitoredAppEntity(
                        packageName = packageName,
                        appName = appName,
                        isMonitored = isMonitored,
                        dailyLimitMinutes = null,
                        createdAt = now,
                    ),
                )
            }
            ledgerRepository.record(
                type = if (isMonitored) LedgerType.APP_MONITORED else LedgerType.APP_UNMONITORED,
                source = LedgerSource.APPS_SCREEN,
                packageName = packageName,
                appLabel = existing?.appName ?: appName,
            )
            true
        }
        if (changed && isMonitored) backfillPastDays(packageName)
    }

    /**
     * Histórico de antes do monitoramento (E24): grava os últimos [BACKFILL_DAYS] dias que o
     * Android ainda guarda, sem sobrescrever dia já sincronizado. Só alimenta o Extrato —
     * bloqueio e cobrança olham apenas o dia de hoje.
     */
    private suspend fun backfillPastDays(packageName: String) {
        val now = System.currentTimeMillis()
        runCatching { usageStatsProvider.getPastDaysUsage(setOf(packageName), BACKFILL_DAYS) }
            .getOrDefault(emptyMap())
            .also { Log.d(TAG, "backfill $packageName: ${it.mapValues { (_, m) -> m[packageName] }}") }
            .forEach { (epochDay, byPackage) ->
                val millis = byPackage[packageName] ?: return@forEach
                dailyUsageDao.insertIfNotExists(packageName, epochDay, millis, now)
            }
    }

    override suspend fun setDailyLimit(packageName: String, dailyLimitMinutes: Int?, source: LedgerSource) {
        // Medido fora da transação: é uma leitura do sistema, não do banco.
        val usedNow = usedMillisNow(packageName)
        database.withTransaction {
            val existing = monitoredAppDao.getByPackage(packageName)
            if (existing != null) {
                if (existing.dailyLimitMinutes == dailyLimitMinutes) return@withTransaction
                monitoredAppDao.setDailyLimit(packageName, dailyLimitMinutes)
            } else {
                monitoredAppDao.upsert(
                    MonitoredAppEntity(
                        packageName = packageName,
                        appName = packageName,
                        isMonitored = false,
                        dailyLimitMinutes = dailyLimitMinutes,
                        createdAt = System.currentTimeMillis(),
                    ),
                )
            }
            ledgerRepository.record(
                type = LedgerType.LIMIT_SET,
                source = source,
                packageName = packageName,
                appLabel = existing?.appName ?: packageName,
                oldValue = existing?.dailyLimitMinutes?.toString(),
                newValue = dailyLimitMinutes?.toString(),
                usedMillisAtEvent = usedNow,
            )
        }
    }

    override suspend fun deleteMonitoredApp(packageName: String) {
        database.withTransaction {
            val existing = monitoredAppDao.getByPackage(packageName) ?: return@withTransaction
            monitoredAppDao.delete(packageName)
            ledgerRepository.record(
                type = LedgerType.APP_REMOVED,
                source = LedgerSource.APPS_SCREEN,
                packageName = packageName,
                appLabel = existing.appName,
                oldValue = existing.dailyLimitMinutes?.toString(),
            )
        }
    }

    /** Uso de hoje agora (medição do sistema); cai na última sincronização se ela falhar. */
    private suspend fun usedMillisNow(packageName: String): Long? =
        runCatching { usageStatsProvider.getTodayUsageMillisViaEvents(packageName) }.getOrNull()
            ?: dailyUsageDao.getForDay(packageName, usageStatsProvider.currentEpochDay())?.usedMillis

    override suspend fun syncTodayUsage(foregroundPackage: String?, foregroundSinceMillis: Long?) {
        val today = usageStatsProvider.currentEpochDay()
        val monitoredPackages = monitoredAppDao.getMonitoredPackages().toSet()
        if (monitoredPackages.isEmpty()) return

        val usageByPackage = usageStatsProvider.getTodayUsageMillisViaEvents(
            packages = monitoredPackages,
            ongoingPackage = foregroundPackage,
            ongoingSessionSince = foregroundSinceMillis,
        )
        Log.d(TAG, "syncTodayUsage: events=$usageByPackage fg=$foregroundPackage")
        val now = System.currentTimeMillis()
        monitoredPackages.forEach { packageName ->
            val rawMillis = usageByPackage[packageName] ?: return@forEach
            dailyUsageDao.upsertUsage(
                packageName = packageName,
                epochDay = today,
                usedMillis = rawMillis,
                updatedAt = now,
            )
        }
    }
}
