package com.dollarblock.domain.repository

import com.dollarblock.domain.model.LedgerEvent
import com.dollarblock.domain.model.LedgerSource
import com.dollarblock.domain.model.LedgerType
import kotlinx.coroutines.flow.Flow

/**
 * Livro-razão (E28): registro append-only de toda alteração de configuração e de todo momento
 * de decisão do usuário. Ver `docs/specs/E28-historico-fiel-e-competicao.md`.
 */
interface LedgerRepository {

    fun observeAll(): Flow<List<LedgerEvent>>

    suspend fun getAll(): List<LedgerEvent>

    suspend fun getForPackage(packageName: String): List<LedgerEvent>

    /** Grava um evento agora. Suspende até a escrita terminar. */
    suspend fun record(
        type: LedgerType,
        source: LedgerSource,
        packageName: String? = null,
        appLabel: String? = null,
        oldValue: String? = null,
        newValue: String? = null,
        usedMillisAtEvent: Long? = null,
        meta: String? = null,
    )

    /**
     * Mesmo que [record], mas sem esperar: a escrita roda num escopo do app e sobrevive ao
     * fechamento da tela que a pediu (ex.: a tela de bloqueio dá `finish()` logo em seguida).
     */
    fun post(
        type: LedgerType,
        source: LedgerSource,
        packageName: String? = null,
        appLabel: String? = null,
        oldValue: String? = null,
        newValue: String? = null,
        meta: String? = null,
    )

    /**
     * Compara o estado atual das permissões de guarda (nome → concedida) com o último
     * registrado e grava só o que mudou ([LedgerType.GUARD_ON]/[LedgerType.GUARD_OFF]).
     */
    suspend fun recordGuardState(current: Map<String, Boolean>)
}
