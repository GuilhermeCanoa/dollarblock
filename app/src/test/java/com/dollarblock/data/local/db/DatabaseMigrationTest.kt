package com.dollarblock.data.local.db

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.dollarblock.domain.model.LedgerSource
import com.dollarblock.domain.model.LedgerType
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Migração real v4 → v5 (E28): cria um banco com o schema exato da v4 (copiado do
 * `DollarBlockDatabase_Impl` gerado para a versão 4), abre com o Room atual e confere:
 * - o Room aceita o schema migrado (ele valida tabela por tabela ao abrir e falha se o SQL da
 *   migração não bater com a entidade);
 * - os dados antigos continuam lá;
 * - o livro-razão nasce com a configuração que existia.
 */
@RunWith(RobolectricTestRunner::class)
class DatabaseMigrationTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val name = "migration-test.db"

    @Before
    fun setUp() {
        context.deleteDatabase(name)
        val file = context.getDatabasePath(name).apply { parentFile?.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            V4_SCHEMA.forEach(db::execSQL)
            db.execSQL("INSERT INTO monitored_apps VALUES ('com.instagram.android', 'Instagram', 1, 30, 1000)")
            db.execSQL("INSERT INTO monitored_apps VALUES ('com.zhiliaoapp.musically', 'TikTok', 0, NULL, 2000)")
            db.execSQL("INSERT INTO daily_usage (packageName, epochDay, usedMillis, updatedAt) VALUES ('com.instagram.android', 1, 600000, 1)")
            db.version = 4
        }
    }

    @After
    fun tearDown() {
        context.deleteDatabase(name)
    }

    @Test
    fun `migra de v4 para v5 preservando dados e gerando a genese`() = runTest {
        val db = Room.databaseBuilder(context, DollarBlockDatabase::class.java, name)
            .addMigrations(
                DollarBlockDatabase.MIGRATION_1_2,
                DollarBlockDatabase.MIGRATION_2_3,
                DollarBlockDatabase.MIGRATION_3_4,
                DollarBlockDatabase.MIGRATION_4_5,
            )
            .allowMainThreadQueries()
            .build()
        try {
            assertEquals(30, db.monitoredAppDao().getByPackage("com.instagram.android")?.dailyLimitMinutes)
            assertEquals(600_000L, db.dailyUsageDao().getForDay("com.instagram.android", 1)?.usedMillis)

            val ledger = db.ledgerDao().getAll().mapNotNull { it.toDomain() }
            assertTrue(ledger.all { it.source == LedgerSource.MIGRATION })
            val insta = ledger.filter { it.packageName == "com.instagram.android" }
            assertEquals(listOf(LedgerType.APP_MONITORED, LedgerType.LIMIT_SET), insta.map { it.type })
            assertEquals("30", insta[1].newValue)
            assertEquals(1000L, insta[1].timestamp)
            val tiktok = ledger.filter { it.packageName == "com.zhiliaoapp.musically" }
            assertEquals(listOf(LedgerType.APP_MONITORED, LedgerType.APP_UNMONITORED), tiktok.map { it.type })
        } finally {
            db.close()
        }
    }

    private companion object {
        /** Schema da v4 como o Room o criava (identity hash da v4). */
        val V4_SCHEMA = listOf(
            "CREATE TABLE IF NOT EXISTS `block_events` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `packageName` TEXT NOT NULL, `appLabel` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, `reason` TEXT NOT NULL)",
            "CREATE TABLE IF NOT EXISTS `unlock_events` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `packageName` TEXT NOT NULL, `appLabel` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, `amount` TEXT NOT NULL, `currency` TEXT NOT NULL, `method` TEXT NOT NULL)",
            "CREATE TABLE IF NOT EXISTS `monitored_apps` (`packageName` TEXT NOT NULL, `appName` TEXT NOT NULL, `isMonitored` INTEGER NOT NULL, `dailyLimitMinutes` INTEGER, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`packageName`))",
            "CREATE TABLE IF NOT EXISTS `daily_usage` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `packageName` TEXT NOT NULL, `epochDay` INTEGER NOT NULL, `usedMillis` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)",
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_daily_usage_packageName_epochDay` ON `daily_usage` (`packageName`, `epochDay`)",
            "CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)",
            "INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '533c5bde82c3cf479726048b710b78ba')",
        )
    }
}
