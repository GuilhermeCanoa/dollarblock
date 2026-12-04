package com.dollarblock.domain.ledger

import com.dollarblock.domain.model.LedgerEvent
import com.dollarblock.domain.model.LedgerSource
import com.dollarblock.domain.model.LedgerType
import java.time.Instant
import java.time.ZoneId

/** Um app como existia em `monitored_apps` antes do livro-razão. */
data class GenesisApp(
    val packageName: String,
    val appName: String,
    val isMonitored: Boolean,
    val dailyLimitMinutes: Int?,
    val createdAt: Long,
)

/**
 * Ponto de partida do livro-razão (E28, migração v4 → v5): transforma a configuração atual em
 * eventos, marcados com [LedgerSource.MIGRATION] e `meta` aproximado.
 *
 * - Todo app começa monitorado no `createdAt` (é assim que ele nasce na tela Apps).
 * - O limite atual vale desde o `createdAt` — a mesma suposição que o Extrato fazia antes.
 * - App hoje desativado ganha um [LedgerType.APP_UNMONITORED] em [now]: não se sabe quando ele
 *   foi desligado, e datar no `createdAt` apagaria do Extrato os dias em que ele contou.
 */
object LedgerGenesis {

    const val APPROXIMATE_META = """{"approximate":true}"""

    fun eventsFor(apps: List<GenesisApp>, now: Long, zone: ZoneId): List<LedgerEvent> =
        apps.sortedBy { it.createdAt }.flatMap { app ->
            val day = epochDay(app.createdAt, zone)
            buildList {
                add(
                    LedgerEvent(
                        timestamp = app.createdAt,
                        epochDay = day,
                        type = LedgerType.APP_MONITORED,
                        packageName = app.packageName,
                        appLabel = app.appName,
                        source = LedgerSource.MIGRATION,
                        meta = APPROXIMATE_META,
                    ),
                )
                if (app.dailyLimitMinutes != null) {
                    add(
                        LedgerEvent(
                            timestamp = app.createdAt,
                            epochDay = day,
                            type = LedgerType.LIMIT_SET,
                            packageName = app.packageName,
                            appLabel = app.appName,
                            newValue = app.dailyLimitMinutes.toString(),
                            source = LedgerSource.MIGRATION,
                            meta = APPROXIMATE_META,
                        ),
                    )
                }
                if (!app.isMonitored) {
                    add(
                        LedgerEvent(
                            timestamp = now,
                            epochDay = epochDay(now, zone),
                            type = LedgerType.APP_UNMONITORED,
                            packageName = app.packageName,
                            appLabel = app.appName,
                            source = LedgerSource.MIGRATION,
                            meta = APPROXIMATE_META,
                        ),
                    )
                }
            }
        }

    private fun epochDay(ms: Long, zone: ZoneId): Long =
        Instant.ofEpochMilli(ms).atZone(zone).toLocalDate().toEpochDay()
}
