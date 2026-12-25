package com.dollarblock.data.local.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.analyticsDataStore by preferencesDataStore(name = "dollarblock_analytics")

/**
 * Escolha do usuário sobre as métricas de uso (E22). De propósito fora do "Apagar meus dados":
 * apagar a conta não pode religar um envio que a pessoa desligou.
 */
@Singleton
class AnalyticsPreferences @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val dataStore = context.analyticsDataStore
    private val enabledKey = booleanPreferencesKey("analytics_enabled")
    private val noticeShownKey = booleanPreferencesKey("analytics_notice_shown")

    val enabled: Flow<Boolean> = dataStore.data.map { it[enabledKey] ?: true }

    val noticeShown: Flow<Boolean> = dataStore.data.map { it[noticeShownKey] ?: false }

    suspend fun setEnabled(enabled: Boolean) {
        dataStore.edit { it[enabledKey] = enabled }
    }

    suspend fun setNoticeShown() {
        dataStore.edit { it[noticeShownKey] = true }
    }
}
