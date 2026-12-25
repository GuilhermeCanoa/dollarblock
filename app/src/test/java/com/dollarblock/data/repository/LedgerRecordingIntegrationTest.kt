package com.dollarblock.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.dollarblock.core.analytics.LogcatAnalytics
import com.dollarblock.data.local.db.DollarBlockDatabase
import com.dollarblock.data.usage.UsageStatsProvider
import com.dollarblock.domain.model.LedgerEvent
import com.dollarblock.domain.model.LedgerSource
import com.dollarblock.domain.model.LedgerType
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Livro-razão (E28) ponta a ponta na camada de dados: o repositório de apps real grava um
 * evento por mudança **real** de configuração — e nenhum quando nada mudou.
 */
@RunWith(RobolectricTestRunner::class)
class LedgerRecordingIntegrationTest {

    private lateinit var db: DollarBlockDatabase
    private lateinit var ledger: LedgerRepositoryImpl
    private lateinit var repository: MonitoredAppRepositoryImpl

    private val pkg = "com.instagram.android"

    @Before
    fun setUp() {
        val context: Context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, DollarBlockDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        ledger = LedgerRepositoryImpl(db.ledgerDao(), LogcatAnalytics())
        repository = MonitoredAppRepositoryImpl(
            monitoredAppDao = db.monitoredAppDao(),
            dailyUsageDao = db.dailyUsageDao(),
            usageStatsProvider = UsageStatsProvider(context),
            database = db,
            ledgerRepository = ledger,
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun events(): List<LedgerEvent> = ledger.getAll()

    @Test
    fun `cada mudanca real de configuracao vira um evento`() = runTest {
        repository.setMonitored(pkg, "Instagram", true)
        repository.setMonitored(pkg, "Instagram", true) // nada mudou
        repository.setDailyLimit(pkg, 30)
        repository.setDailyLimit(pkg, 30) // nada mudou
        repository.setDailyLimit(pkg, 15, LedgerSource.FREE_PASS_DIALOG)
        repository.setDailyLimit(pkg, null)
        repository.setMonitored(pkg, "Instagram", false)
        repository.deleteMonitoredApp(pkg)
        repository.deleteMonitoredApp(pkg) // já não existe

        val list = events()
        assertEquals(
            listOf(
                LedgerType.APP_MONITORED,
                LedgerType.LIMIT_SET,
                LedgerType.LIMIT_SET,
                LedgerType.LIMIT_SET,
                LedgerType.APP_UNMONITORED,
                LedgerType.APP_REMOVED,
            ),
            list.map { it.type },
        )
        val limits = list.filter { it.type == LedgerType.LIMIT_SET }
        assertEquals(listOf(null to "30", "30" to "15", "15" to null), limits.map { it.oldValue to it.newValue })
        assertEquals(LedgerSource.FREE_PASS_DIALOG, limits[1].source)
        assertEquals("Instagram", list.last().appLabel)
    }

    @Test
    fun `remover o app apaga a configuracao mas nao o livro-razao`() = runTest {
        repository.setMonitored(pkg, "Instagram", true)
        repository.setDailyLimit(pkg, 30)
        repository.deleteMonitoredApp(pkg)

        assertNull(db.monitoredAppDao().getByPackage(pkg))
        assertEquals(3, ledger.getForPackage(pkg).size)
        assertEquals("30", ledger.getForPackage(pkg).last().oldValue)
    }

    @Test
    fun `guarda grava so transicoes`() = runTest {
        ledger.recordGuardState(mapOf("ACCESSIBILITY" to true, "USAGE_ACCESS" to true))
        ledger.recordGuardState(mapOf("ACCESSIBILITY" to true, "USAGE_ACCESS" to true))
        ledger.recordGuardState(mapOf("ACCESSIBILITY" to false, "USAGE_ACCESS" to true))
        ledger.recordGuardState(mapOf("ACCESSIBILITY" to false, "USAGE_ACCESS" to true))
        ledger.recordGuardState(mapOf("ACCESSIBILITY" to true, "USAGE_ACCESS" to true))

        assertEquals(
            listOf(
                LedgerType.GUARD_ON to "ACCESSIBILITY",
                LedgerType.GUARD_ON to "USAGE_ACCESS",
                LedgerType.GUARD_OFF to "ACCESSIBILITY",
                LedgerType.GUARD_ON to "ACCESSIBILITY",
            ),
            events().map { it.type to it.newValue },
        )
    }
}
