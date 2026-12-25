package com.dollarblock.data.reset

import com.dollarblock.core.analytics.Analytics
import com.dollarblock.data.local.db.DollarBlockDatabase
import com.dollarblock.data.local.prefs.BlockPreferences
import com.dollarblock.data.local.prefs.CelebrationPreferences
import com.dollarblock.data.local.prefs.MoneyPreferences
import com.dollarblock.data.local.prefs.NotificationPreferences
import com.dollarblock.data.local.prefs.NudgePreferences
import com.dollarblock.data.local.prefs.OnboardingPreferences
import com.dollarblock.data.local.prefs.PermissionNagPreferences
import com.dollarblock.domain.model.LedgerSource
import com.dollarblock.domain.model.LedgerType
import com.dollarblock.domain.repository.LedgerRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * "Apagar meus dados" do Perfil: zera o DollarBlock neste celular — banco inteiro (apps,
 * limites, uso, recibos, livro-razão) e preferências de conta. Tema e idioma ficam: são do
 * aparelho, não do histórico.
 *
 * - Roda inteiro mesmo se a tela que pediu sair de cena ([NonCancellable]): ao limpar o
 *   onboarding, as abas saem da composição e o ViewModel do Perfil é destruído.
 * - O onboarding é o **último** passo, pelo mesmo motivo.
 * - O livro-razão recomeça com um [LedgerType.DATA_RESET]: o reset também faz parte da história.
 */
@Singleton
class UserDataEraser @Inject constructor(
    private val database: DollarBlockDatabase,
    private val ledgerRepository: LedgerRepository,
    private val blockPreferences: BlockPreferences,
    private val moneyPreferences: MoneyPreferences,
    private val notificationPreferences: NotificationPreferences,
    private val nudgePreferences: NudgePreferences,
    private val celebrationPreferences: CelebrationPreferences,
    private val permissionNagPreferences: PermissionNagPreferences,
    private val onboardingPreferences: OnboardingPreferences,
    private val analytics: Analytics,
) {
    suspend fun eraseAll() = withContext(NonCancellable + Dispatchers.IO) {
        // Métricas (E22): identificador novo, sem ligação com o anterior.
        analytics.resetIdentity()
        database.clearAllTables()
        ledgerRepository.record(LedgerType.DATA_RESET, LedgerSource.PROFILE)
        blockPreferences.reset()
        moneyPreferences.reset()
        notificationPreferences.reset()
        nudgePreferences.reset()
        celebrationPreferences.reset()
        permissionNagPreferences.reset()
        onboardingPreferences.reset()
    }
}
