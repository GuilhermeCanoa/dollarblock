package com.dollarblock.domain.ledger

import com.dollarblock.domain.model.LedgerSource
import com.dollarblock.domain.model.LedgerType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset

/** Ponto de partida do livro-razão na migração v4 → v5 (E28). */
class LedgerGenesisTest {

    private val zone = ZoneOffset.UTC
    private val day = 86_400_000L
    private val now = 20 * day

    @Test
    fun `app monitorado com limite vira monitorado e limite no createdAt`() {
        val events = LedgerGenesis.eventsFor(
            listOf(GenesisApp("insta", "Instagram", isMonitored = true, dailyLimitMinutes = 30, createdAt = 10 * day)),
            now,
            zone,
        )
        assertEquals(listOf(LedgerType.APP_MONITORED, LedgerType.LIMIT_SET), events.map { it.type })
        assertTrue(events.all { it.timestamp == 10 * day && it.epochDay == 10L })
        assertTrue(events.all { it.source == LedgerSource.MIGRATION && it.meta == LedgerGenesis.APPROXIMATE_META })
        assertEquals("30", events[1].newValue)
    }

    @Test
    fun `app desativado ganha o desligamento datado na migracao`() {
        val events = LedgerGenesis.eventsFor(
            listOf(GenesisApp("tiktok", "TikTok", isMonitored = false, dailyLimitMinutes = null, createdAt = 5 * day)),
            now,
            zone,
        )
        assertEquals(listOf(LedgerType.APP_MONITORED, LedgerType.APP_UNMONITORED), events.map { it.type })
        assertEquals(now, events.last().timestamp)

        // Os dias em que ele contou continuam contando.
        val history = AppConfigHistory(events, zone)
        assertTrue(history.monitoredOn(10))
        assertFalse(history.monitoredOn(21))
    }

    @Test
    fun `a historia reconstruida reproduz a configuracao atual`() {
        val events = LedgerGenesis.eventsFor(
            listOf(GenesisApp("insta", "Instagram", isMonitored = true, dailyLimitMinutes = 45, createdAt = 10 * day)),
            now,
            zone,
        )
        val history = AppConfigHistory(events, zone)
        assertEquals(45, history.limitOn(20))
        assertEquals(45, history.limitOn(3)) // backfill: "teria pagado" com o limite que existia
    }
}
