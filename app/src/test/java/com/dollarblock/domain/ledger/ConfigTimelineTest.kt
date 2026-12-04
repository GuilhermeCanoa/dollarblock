package com.dollarblock.domain.ledger

import com.dollarblock.domain.model.LedgerEvent
import com.dollarblock.domain.model.LedgerSource
import com.dollarblock.domain.model.LedgerType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset

/** Regras de reconstrução do livro-razão (E28): qual limite e qual estado valem em cada dia. */
class ConfigTimelineTest {

    private val zone = ZoneOffset.UTC
    private val pkg = "insta"
    private var nextId = 1L

    private fun at(day: Long, hour: Int = 12) = day * 86_400_000L + hour * 3_600_000L

    private fun event(type: LedgerType, day: Long, hour: Int = 12, old: Int? = null, new: Int? = null, used: Long? = null) =
        LedgerEvent(
            id = nextId++,
            timestamp = at(day, hour),
            epochDay = day,
            type = type,
            packageName = pkg,
            appLabel = "Instagram",
            oldValue = old?.toString(),
            newValue = new?.toString(),
            usedMillisAtEvent = used,
            source = LedgerSource.APPS_SCREEN,
        )

    private fun history(vararg events: LedgerEvent) = AppConfigHistory(events.toList(), zone)

    @Test
    fun `trocar o limite hoje nao muda os dias passados`() {
        val h = history(
            event(LedgerType.APP_MONITORED, day = 10),
            event(LedgerType.LIMIT_SET, day = 10, new = 30),
            event(LedgerType.LIMIT_SET, day = 15, old = 30, new = 5),
        )
        assertEquals(30, h.limitOn(10))
        assertEquals(30, h.limitOn(14))
        assertEquals(5, h.limitOn(15))
        assertEquals(5, h.limitOn(16))
    }

    @Test
    fun `o dia e julgado pelo limite em vigor no fim dele`() {
        val h = history(
            event(LedgerType.APP_MONITORED, day = 10),
            event(LedgerType.LIMIT_SET, day = 10, new = 30),
            event(LedgerType.LIMIT_SET, day = 12, hour = 9, old = 30, new = 60),
            event(LedgerType.LIMIT_SET, day = 12, hour = 22, old = 60, new = 45),
        )
        assertEquals(45, h.limitOn(12))
        assertEquals(30, h.limitAt(at(12, 8)))
        assertEquals(60, h.limitAt(at(12, 10)))
    }

    @Test
    fun `antes do primeiro monitoramento vale o primeiro limite`() {
        val h = history(
            event(LedgerType.APP_MONITORED, day = 10),
            event(LedgerType.LIMIT_SET, day = 10, new = 30),
            event(LedgerType.LIMIT_SET, day = 12, old = 30, new = 90),
        )
        assertEquals(10L, h.firstMonitoredDay)
        assertEquals(30, h.limitOn(5))
        assertTrue(h.monitoredOn(5))
    }

    @Test
    fun `dia monitorado sem limite em vigor nao tem limite`() {
        val h = history(
            event(LedgerType.APP_MONITORED, day = 10),
            event(LedgerType.LIMIT_SET, day = 13, new = 30),
        )
        assertNull(h.limitOn(11))
        assertEquals(30, h.limitOn(13))
    }

    @Test
    fun `remover o limite vale a partir do dia da remocao`() {
        val h = history(
            event(LedgerType.APP_MONITORED, day = 10),
            event(LedgerType.LIMIT_SET, day = 10, new = 30),
            event(LedgerType.LIMIT_SET, day = 12, old = 30, new = null),
        )
        assertEquals(30, h.limitOn(11))
        assertNull(h.limitOn(12))
    }

    @Test
    fun `desmonitorar tira os dias seguintes e remonitorar devolve`() {
        val h = history(
            event(LedgerType.APP_MONITORED, day = 10),
            event(LedgerType.APP_UNMONITORED, day = 12, hour = 18),
            event(LedgerType.APP_MONITORED, day = 15, hour = 20),
        )
        assertTrue(h.monitoredOn(11))
        assertTrue("monitorado até as 18h ainda conta", h.monitoredOn(12))
        assertFalse(h.monitoredOn(13))
        assertFalse(h.monitoredOn(14))
        assertTrue("voltou às 20h, conta", h.monitoredOn(15))
        assertTrue(h.monitoredOn(16))
    }

    @Test
    fun `remover o app encerra o monitoramento`() {
        val h = history(
            event(LedgerType.APP_MONITORED, day = 10),
            event(LedgerType.APP_UNMONITORED, day = 11),
            event(LedgerType.APP_REMOVED, day = 12),
        )
        assertFalse(h.monitoredOn(13))
        assertFalse(h.monitoredAt(at(12, 13)))
    }

    @Test
    fun `trocas do dia vem classificadas com o uso do momento`() {
        val h = history(
            event(LedgerType.APP_MONITORED, day = 10),
            event(LedgerType.LIMIT_SET, day = 10, new = 30),
            event(LedgerType.LIMIT_SET, day = 12, hour = 9, old = 30, new = 15, used = 60_000),
            event(LedgerType.LIMIT_SET, day = 12, hour = 22, old = 15, new = 90, used = 1_200_000),
        )
        val changes = h.limitChangesOn(12)
        assertEquals(listOf(LimitDirection.TIGHTENED, LimitDirection.LOOSENED), changes.map { it.direction })
        assertEquals(1_200_000L, changes.last().usedMillisAtEvent)
        assertTrue(h.limitChangesOn(11).isEmpty())
    }

    @Test
    fun `direcao da troca de limite`() {
        assertEquals(LimitDirection.CREATED, ConfigTimeline.direction(null, 30))
        assertEquals(LimitDirection.REMOVED, ConfigTimeline.direction(30, null))
        assertEquals(LimitDirection.TIGHTENED, ConfigTimeline.direction(30, 10))
        assertEquals(LimitDirection.LOOSENED, ConfigTimeline.direction(30, 60))
        assertEquals(LimitDirection.UNCHANGED, ConfigTimeline.direction(30, 30))
    }

    @Test
    fun `byApp separa por pacote e lastLabels guarda o nome mais recente`() {
        val other = event(LedgerType.APP_MONITORED, day = 10).copy(packageName = "tiktok", appLabel = "TikTok")
        val renamed = event(LedgerType.LIMIT_SET, day = 11, new = 20).copy(appLabel = "Insta")
        val events = listOf(event(LedgerType.APP_MONITORED, day = 10), other, renamed)
        assertEquals(setOf("insta", "tiktok"), ConfigTimeline.byApp(events, zone).keys)
        assertEquals("Insta", ConfigTimeline.lastLabels(events)["insta"])
    }

    @Test
    fun `guarda so grava o que mudou desde o ultimo registro`() {
        val guard = { type: LedgerType, permission: String, day: Long ->
            LedgerEvent(id = nextId++, timestamp = at(day), epochDay = day, type = type, newValue = permission)
        }
        val events = listOf(
            guard(LedgerType.GUARD_ON, "ACCESSIBILITY", 10),
            guard(LedgerType.GUARD_ON, "USAGE_ACCESS", 10),
            guard(LedgerType.GUARD_OFF, "ACCESSIBILITY", 12),
        )
        val last = ConfigTimeline.lastGuardState(events)
        assertEquals(mapOf("ACCESSIBILITY" to false, "USAGE_ACCESS" to true), last)

        val changes = ConfigTimeline.guardChanges(
            last,
            mapOf("ACCESSIBILITY" to true, "USAGE_ACCESS" to true, "OVERLAY" to true),
        )
        assertEquals(mapOf("ACCESSIBILITY" to true, "OVERLAY" to true), changes)
    }
}
