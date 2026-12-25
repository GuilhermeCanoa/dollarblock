package com.dollarblock.core.analytics

import com.dollarblock.data.local.prefs.AnalyticsPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Regra do envio de métricas (E22): ligado por padrão, mas só depois de o aviso ter aparecido na
 * tela, e desligável em Perfil › Preferências.
 */
@Singleton
class AnalyticsConsent @Inject constructor(
    private val preferences: AnalyticsPreferences,
    private val analytics: Analytics,
) {
    val enabled: Flow<Boolean> = preferences.enabled
    val noticeShown: Flow<Boolean> = preferences.noticeShown

    /** No cold start: aplica ao SDK o que está gravado. */
    suspend fun applyStored() = analytics.setCollectionEnabled(isCollecting())

    /** O aviso apareceu na tela: a partir daqui o envio vale, se não estiver desligado. */
    suspend fun markNoticeShown() {
        preferences.setNoticeShown()
        applyStored()
    }

    suspend fun setEnabled(enabled: Boolean) {
        preferences.setEnabled(enabled)
        applyStored()
        if (!enabled) analytics.resetIdentity()
    }

    private suspend fun isCollecting(): Boolean =
        preferences.enabled.first() && preferences.noticeShown.first()
}
