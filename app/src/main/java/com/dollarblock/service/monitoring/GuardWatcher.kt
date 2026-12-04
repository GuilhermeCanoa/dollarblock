package com.dollarblock.service.monitoring

import com.dollarblock.data.local.prefs.OnboardingPreferences
import com.dollarblock.data.permissions.AppPermission
import com.dollarblock.data.permissions.PermissionsProvider
import com.dollarblock.domain.repository.LedgerRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Registra no livro-razão (E28) quando uma permissão obrigatória (a "guarda" da tranca) é
 * desligada ou religada. O Android não avisa o app quando o usuário desliga a Acessibilidade,
 * então o estado é conferido em três momentos: ao abrir as abas, no Worker periódico e quando
 * o serviço de acessibilidade conecta. O horário gravado é o da **detecção**, não o do
 * desligamento real.
 *
 * Antes de o onboarding terminar, permissão desligada é o normal: nada é gravado.
 */
@Singleton
class GuardWatcher @Inject constructor(
    private val permissionsProvider: PermissionsProvider,
    private val ledgerRepository: LedgerRepository,
    private val onboardingPreferences: OnboardingPreferences,
) {
    suspend fun check() {
        if (!onboardingPreferences.completed.first()) return
        val state = permissionsProvider.currentState()
        val current = AppPermission.entries.filter { it.required }.associate { it.name to state.isGranted(it) }
        ledgerRepository.recordGuardState(current)
    }
}
