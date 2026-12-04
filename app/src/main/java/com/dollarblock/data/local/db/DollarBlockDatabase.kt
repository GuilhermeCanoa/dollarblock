package com.dollarblock.data.local.db

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.dollarblock.data.local.db.dao.EventDao
import com.dollarblock.data.local.db.dao.LedgerDao
import com.dollarblock.data.local.db.entity.BlockEventEntity
import com.dollarblock.data.local.db.entity.LedgerEventEntity
import com.dollarblock.data.local.db.entity.UnlockEventEntity
import com.dollarblock.domain.ledger.GenesisApp
import com.dollarblock.domain.ledger.LedgerGenesis
import java.time.ZoneId

@Database(
    entities = [
        BlockEventEntity::class,
        UnlockEventEntity::class,
        MonitoredAppEntity::class,
        DailyUsageEntity::class,
        LedgerEventEntity::class,
    ],
    version = 5,
    exportSchema = true,
)
abstract class DollarBlockDatabase : RoomDatabase() {
    abstract fun eventDao(): EventDao
    abstract fun monitoredAppDao(): MonitoredAppDao
    abstract fun dailyUsageDao(): DailyUsageDao
    abstract fun ledgerDao(): LedgerDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE monitored_apps ADD COLUMN usageBaselineMillis INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE block_events ADD COLUMN reason TEXT NOT NULL DEFAULT 'DAILY_LIMIT'")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE monitored_apps DROP COLUMN usageBaselineMillis")
            }
        }
        /**
         * Livro-razão (E28): cria `ledger_events` e grava o ponto de partida a partir da
         * configuração atual ([LedgerGenesis]). O SQL tem de bater com o que o Room gera para
         * [LedgerEventEntity] — o `DatabaseMigrationTest` valida isso abrindo o banco migrado.
         */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `ledger_events` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`timestamp` INTEGER NOT NULL, `epochDay` INTEGER NOT NULL, `type` TEXT NOT NULL, " +
                        "`packageName` TEXT, `appLabel` TEXT, `oldValue` TEXT, `newValue` TEXT, " +
                        "`usedMillisAtEvent` INTEGER, `source` TEXT NOT NULL, `meta` TEXT)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_ledger_events_packageName_timestamp` " +
                        "ON `ledger_events` (`packageName`, `timestamp`)",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_ledger_events_type` ON `ledger_events` (`type`)")

                val apps = buildList {
                    db.query("SELECT packageName, appName, isMonitored, dailyLimitMinutes, createdAt FROM monitored_apps")
                        .use { c ->
                            while (c.moveToNext()) {
                                add(
                                    GenesisApp(
                                        packageName = c.getString(0),
                                        appName = c.getString(1),
                                        isMonitored = c.getInt(2) != 0,
                                        dailyLimitMinutes = if (c.isNull(3)) null else c.getInt(3),
                                        createdAt = c.getLong(4),
                                    ),
                                )
                            }
                        }
                }
                LedgerGenesis.eventsFor(apps, System.currentTimeMillis(), ZoneId.systemDefault()).forEach { event ->
                    val row = LedgerEventEntity.from(event)
                    val values = ContentValues().apply {
                        put("timestamp", row.timestamp)
                        put("epochDay", row.epochDay)
                        put("type", row.type)
                        put("packageName", row.packageName)
                        put("appLabel", row.appLabel)
                        put("oldValue", row.oldValue)
                        put("newValue", row.newValue)
                        put("usedMillisAtEvent", row.usedMillisAtEvent)
                        put("source", row.source)
                        put("meta", row.meta)
                    }
                    db.insert("ledger_events", SQLiteDatabase.CONFLICT_NONE, values)
                }
            }
        }
    }
}
