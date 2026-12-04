package com.dollarblock.domain.ledger

import com.dollarblock.domain.model.LedgerEvent
import com.dollarblock.domain.model.LedgerType
import java.time.LocalDate
import java.time.ZoneId

/** Direção de uma troca de limite. */
enum class LimitDirection {
    /** Não havia limite e passou a haver. */
    CREATED,

    /** Tinha limite e foi removido. */
    REMOVED,

    /** Limite menor: o usuário se desafiou. */
    TIGHTENED,

    /** Limite maior: o usuário afrouxou. */
    LOOSENED,

    /** Mesmo valor (não deveria ser gravado, mas pode vir de versões antigas). */
    UNCHANGED,
}

/** Uma troca de limite, já classificada. */
data class LimitChange(
    val timestamp: Long,
    val oldMinutes: Int?,
    val newMinutes: Int?,
    val direction: LimitDirection,
    val usedMillisAtEvent: Long?,
)

/** O que valia para um app num dia: o que o Extrato precisa para julgar aquele dia. */
interface DayConfig {
    /** Limite pelo qual o dia é julgado; null = sem limite naquele dia. */
    fun limitOn(day: Long): Int?

    /** O app esteve monitorado em algum momento do dia. */
    fun monitoredOn(day: Long): Boolean

    /** Primeiro dia em que o app foi monitorado; antes dele, os dias vêm do backfill (E24). */
    val firstMonitoredDay: Long?
}

/**
 * Reconstrói a configuração de um app em qualquer instante a partir do livro-razão (E28).
 * Puro e sem Android: a regra de "qual limite vale para o dia" mora toda aqui.
 *
 * Regras:
 * - **Limite do dia** = o limite em vigor no fim do dia (para hoje, o atual). Trocar o limite
 *   hoje não muda nenhum dia passado.
 * - **Dias antes do primeiro monitoramento** (backfill do E24, "antes do DollarBlock") usam o
 *   primeiro limite que o app teve: é a comparação "teria pagado".
 * - Dia depois do primeiro monitoramento sem limite em vigor = sem limite (não entra na conta).
 */
class AppConfigHistory(
    events: List<LedgerEvent>,
    private val zone: ZoneId,
) : DayConfig {

    private val events = events.sortedWith(compareBy<LedgerEvent> { it.timestamp }.thenBy { it.id })
    private val limitEvents = this.events.filter { it.type == LedgerType.LIMIT_SET }
    private val monitorEvents = this.events.filter { it.type in MONITOR_TYPES }

    override val firstMonitoredDay: Long? =
        monitorEvents.firstOrNull { it.type == LedgerType.APP_MONITORED }?.let { dayOf(it.timestamp) }

    /** Limite em vigor no instante [atMs]; null se não havia limite (ou nenhum evento ainda). */
    fun limitAt(atMs: Long): Int? =
        limitEvents.lastOrNull { it.timestamp <= atMs }?.newValue?.toIntOrNull()

    /** Se o app estava monitorado no instante [atMs]. */
    fun monitoredAt(atMs: Long): Boolean =
        monitorEvents.lastOrNull { it.timestamp <= atMs }?.type == LedgerType.APP_MONITORED

    override fun limitOn(day: Long): Int? {
        val first = firstMonitoredDay
        if (first != null && day < first) {
            return limitEvents.firstOrNull()?.newValue?.toIntOrNull()
        }
        return limitAt(endOfDay(day))
    }

    override fun monitoredOn(day: Long): Boolean {
        val first = firstMonitoredDay ?: return false
        if (day < first) return true
        val start = startOfDay(day)
        val end = endOfDay(day)
        return monitoredAt(start) ||
            monitorEvents.any { it.type == LedgerType.APP_MONITORED && it.timestamp in start..end }
    }

    /** Trocas de limite feitas durante [day], na ordem em que aconteceram. */
    fun limitChangesOn(day: Long): List<LimitChange> {
        val start = startOfDay(day)
        val end = endOfDay(day)
        return limitEvents.filter { it.timestamp in start..end }.map { it.toLimitChange() }
    }

    private fun startOfDay(day: Long): Long =
        LocalDate.ofEpochDay(day).atStartOfDay(zone).toInstant().toEpochMilli()

    private fun endOfDay(day: Long): Long = startOfDay(day + 1) - 1

    private fun dayOf(ms: Long): Long =
        java.time.Instant.ofEpochMilli(ms).atZone(zone).toLocalDate().toEpochDay()

    private companion object {
        val MONITOR_TYPES = setOf(LedgerType.APP_MONITORED, LedgerType.APP_UNMONITORED, LedgerType.APP_REMOVED)
    }
}

object ConfigTimeline {

    /** Histórico de cada app que aparece no livro-razão. */
    fun byApp(events: List<LedgerEvent>, zone: ZoneId): Map<String, AppConfigHistory> =
        events.filter { it.packageName != null }
            .groupBy { it.packageName!! }
            .mapValues { (_, list) -> AppConfigHistory(list, zone) }

    /** Último nome conhecido de cada app no livro-razão (sobrevive à remoção do app). */
    fun lastLabels(events: List<LedgerEvent>): Map<String, String> =
        events.filter { it.packageName != null && it.appLabel != null }
            .groupBy { it.packageName!! }
            .mapValues { (_, list) -> list.maxBy { it.timestamp }.appLabel!! }

    fun direction(oldMinutes: Int?, newMinutes: Int?): LimitDirection = when {
        oldMinutes == newMinutes -> LimitDirection.UNCHANGED
        oldMinutes == null -> LimitDirection.CREATED
        newMinutes == null -> LimitDirection.REMOVED
        newMinutes < oldMinutes -> LimitDirection.TIGHTENED
        else -> LimitDirection.LOOSENED
    }

    /**
     * Estado das permissões de guarda segundo o livro-razão (último evento de cada uma).
     * Permissão que nunca apareceu fica de fora.
     */
    fun lastGuardState(events: List<LedgerEvent>): Map<String, Boolean> =
        events.filter { (it.type == LedgerType.GUARD_ON || it.type == LedgerType.GUARD_OFF) && it.newValue != null }
            .sortedWith(compareBy<LedgerEvent> { it.timestamp }.thenBy { it.id })
            .associate { it.newValue!! to (it.type == LedgerType.GUARD_ON) }

    /** Permissões cujo estado [current] difere do último registrado (ou nunca registrado). */
    fun guardChanges(lastKnown: Map<String, Boolean>, current: Map<String, Boolean>): Map<String, Boolean> =
        current.filter { (permission, granted) -> lastKnown[permission] != granted }
}

private fun LedgerEvent.toLimitChange(): LimitChange {
    val old = oldValue?.toIntOrNull()
    val new = newValue?.toIntOrNull()
    return LimitChange(timestamp, old, new, ConfigTimeline.direction(old, new), usedMillisAtEvent)
}
