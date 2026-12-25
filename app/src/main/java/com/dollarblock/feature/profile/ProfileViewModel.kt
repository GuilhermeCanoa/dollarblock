package com.dollarblock.feature.profile

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dollarblock.core.analytics.Analytics
import com.dollarblock.core.analytics.AnalyticsConsent
import com.dollarblock.core.analytics.AnalyticsEvent
import com.dollarblock.core.analytics.AnalyticsSetting
import com.dollarblock.data.local.db.dao.EventDao
import com.dollarblock.core.locale.LocaleManager
import com.dollarblock.data.local.prefs.AppLanguage
import com.dollarblock.data.local.prefs.AppTheme
import com.dollarblock.data.local.prefs.CurrencyPreference
import com.dollarblock.data.local.prefs.LanguagePreferences
import com.dollarblock.data.local.prefs.MoneyPreferences
import com.dollarblock.data.local.prefs.NotificationPreferences
import com.dollarblock.data.local.prefs.NudgePreferences
import com.dollarblock.data.local.prefs.ThemePreferences
import com.dollarblock.domain.model.AppCurrency
import com.dollarblock.domain.model.LedgerSource
import com.dollarblock.domain.model.LedgerType
import com.dollarblock.domain.repository.LedgerRepository
import com.dollarblock.data.reset.UserDataEraser
import com.dollarblock.data.permissions.AppPermission
import com.dollarblock.data.permissions.PermissionsProvider
import com.dollarblock.data.permissions.PermissionsState
import com.dollarblock.domain.repository.MonitoredAppRepository
import com.dollarblock.feature.home.HomeMetrics
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

/** Estatísticas reais exibidas no cabeçalho do Profile. */
data class ProfileStats(
    val activeLimitsCount: Int = 0,
    val moneyLostToday: Double? = null,
    val blocksToday: Int = 0,
    val currency: AppCurrency = AppCurrency.DEFAULT,
)

/**
 * Estado e ações da aba Profile (E8).
 *
 * - **Permissões reais**: lê o estado via [PermissionsProvider], re-checado a cada
 *   [refresh] (chamado em `ON_RESUME`, igual ao onboarding).
 * - **Estatísticas reais**: limites ativos e tempo economizado hoje reaproveitam
 *   [HomeMetrics] sobre os apps monitorados; bloqueios de hoje vêm do [EventDao].
 */
@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val permissionsProvider: PermissionsProvider,
    private val userDataEraser: UserDataEraser,
    private val ledgerRepository: LedgerRepository,
    private val themePreferences: ThemePreferences,
    private val languagePreferences: LanguagePreferences,
    private val moneyPreferences: MoneyPreferences,
    private val notificationPreferences: NotificationPreferences,
    private val nudgePreferences: NudgePreferences,
    private val analytics: Analytics,
    private val analyticsConsent: AnalyticsConsent,
    monitoredAppRepository: MonitoredAppRepository,
    eventDao: EventDao,
) : ViewModel() {

    private val _permissions = MutableStateFlow(permissionsProvider.currentState())
    val permissions: StateFlow<PermissionsState> = _permissions.asStateFlow()

    val theme: StateFlow<AppTheme> = themePreferences.theme
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppTheme.DARK)

    fun setTheme(theme: AppTheme) {
        logSetting(AnalyticsSetting.THEME, theme)
        viewModelScope.launch { themePreferences.setTheme(theme) }
    }

    val language: StateFlow<AppLanguage> = languagePreferences.language
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppLanguage.SYSTEM)

    /**
     * Troca o idioma: persiste no DataStore e aplica via [LocaleManager] (recria as
     * Activities para refletir os novos recursos imediatamente).
     */
    fun setLanguage(language: AppLanguage) {
        logSetting(AnalyticsSetting.LANGUAGE, language)
        viewModelScope.launch {
            languagePreferences.setLanguage(language)
            LocaleManager.apply(language)
        }
    }

    val stats: StateFlow<ProfileStats> = run {
        val zone = ZoneId.systemDefault()
        val startOfDay = LocalDate.now(zone).atStartOfDay(zone).toInstant().toEpochMilli()
        val endOfDay = startOfDay + DAY_MS - 1

        combine(
            monitoredAppRepository.observeMonitoredAppsUsage(),
            eventDao.countBlocksInRange(startOfDay, endOfDay),
            moneyPreferences.settings,
        ) { monitoredUsage, blocksToday, moneySettings ->
            // Mesma lógica pura da Home — limites ativos e tempo economizado de hoje.
            val metrics = HomeMetrics.compute(monitoredUsage, moneySettings.monthlySalary)
            ProfileStats(
                activeLimitsCount = metrics.currentlyBlockedCount,
                moneyLostToday = metrics.moneyLostToday,
                blocksToday = blocksToday,
                currency = moneySettings.currency,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ProfileStats(),
        )
    }

    val currencyPreference: StateFlow<CurrencyPreference> = moneyPreferences.currencyPreference
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CurrencyPreference.SYSTEM)

    fun setCurrencyPreference(preference: CurrencyPreference) {
        viewModelScope.launch {
            val previous = moneyPreferences.currencyPreference.first()
            moneyPreferences.setCurrencyPreference(preference)
            if (previous != preference) {
                logSetting(AnalyticsSetting.CURRENCY, preference)
                ledgerRepository.record(
                    type = LedgerType.CURRENCY_SET,
                    source = LedgerSource.PROFILE,
                    oldValue = previous.name,
                    newValue = preference.name,
                )
            }
        }
    }

    val notificationsEnabled: StateFlow<Boolean> = notificationPreferences.enabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    fun setNotificationsEnabled(enabled: Boolean) {
        analytics.log(AnalyticsEvent.SettingChanged(AnalyticsSetting.LIMIT_WARNINGS, enabled))
        viewModelScope.launch { notificationPreferences.setEnabled(enabled) }
    }

    val nudgesEnabled: StateFlow<Boolean> = nudgePreferences.enabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    fun setNudgesEnabled(enabled: Boolean) {
        analytics.log(AnalyticsEvent.SettingChanged(AnalyticsSetting.REMINDERS, enabled))
        viewModelScope.launch { nudgePreferences.setEnabled(enabled) }
    }

    /** Métricas de uso (E22): ligadas por padrão, desligáveis aqui. */
    val metricsEnabled: StateFlow<Boolean> = analyticsConsent.enabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    fun setMetricsEnabled(enabled: Boolean) {
        viewModelScope.launch { analyticsConsent.setEnabled(enabled) }
    }

    private fun logSetting(setting: AnalyticsSetting, value: Enum<*>) =
        analytics.log(AnalyticsEvent.SettingChanged(setting, value))

    /** Re-lê o estado das permissões. Barato — seguro chamar em cada ON_RESUME. */
    fun refresh() {
        _permissions.value = permissionsProvider.currentState()
    }

    /**
     * "Apagar meus dados": zera apps, limites, extrato, recibos, livro-razão e preferências de
     * conta e volta ao onboarding. Ver [UserDataEraser].
     */
    fun resetAllData() {
        viewModelScope.launch { userDataEraser.eraseAll() }
    }

    /**
     * Intent da tela do sistema para conceder [permission], ou `null` para NOTIFICATIONS
     * (runtime permission — a tela trata via launcher, igual ao onboarding).
     */
    fun intentFor(permission: AppPermission): Intent? = when (permission) {
        AppPermission.USAGE_ACCESS -> permissionsProvider.usageAccessIntent()
        AppPermission.ACCESSIBILITY -> permissionsProvider.accessibilityIntent()
        AppPermission.OVERLAY -> permissionsProvider.overlayIntent()
        AppPermission.NOTIFICATIONS -> permissionsProvider.notificationSettingsIntent()
    }

    private companion object {
        const val DAY_MS = 24L * 60 * 60 * 1000
    }
}
