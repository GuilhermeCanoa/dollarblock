package com.dollarblock

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dollarblock.core.analytics.Analytics
import com.dollarblock.core.analytics.AnalyticsConsent
import com.dollarblock.core.analytics.AnalyticsEvent
import com.dollarblock.core.analytics.AnalyticsScreen
import com.dollarblock.data.apps.InstalledAppsProvider
import com.dollarblock.data.local.prefs.AppTheme
import com.dollarblock.data.local.prefs.PermissionNagPreferences
import com.dollarblock.data.local.prefs.ThemePreferences
import com.dollarblock.data.permissions.AppPermission
import com.dollarblock.data.permissions.PermissionsProvider
import com.dollarblock.domain.repository.MonitoredAppRepository
import com.dollarblock.service.monitoring.GuardWatcher
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

@HiltViewModel
class MainViewModel @Inject constructor(
    themePreferences: ThemePreferences,
    private val permissionsProvider: PermissionsProvider,
    private val permissionNagPreferences: PermissionNagPreferences,
    installedAppsProvider: InstalledAppsProvider,
    private val guardWatcher: GuardWatcher,
    private val analytics: Analytics,
    private val analyticsConsent: AnalyticsConsent,
    monitoredAppRepository: MonitoredAppRepository,
) : ViewModel() {
    val theme: StateFlow<AppTheme?> = themePreferences.theme
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        // Aquece o cache de apps instalados assim que o app abre — a leitura via
        // PackageManager (label + ícone de ~100 apps) leva segundos; sem isso, a
        // aba Apps só começava esse trabalho quando o usuário já estava olhando
        // pra tela vazia.
        viewModelScope.launch { installedAppsProvider.getLaunchableApps() }
        viewModelScope.launch {
            monitoredAppRepository.observeMonitoredAppsUsage()
                .map { apps -> apps.count { it.isMonitored } }
                .distinctUntilChanged()
                .collect(analytics::setMonitoredApps)
        }
    }

    /** Aviso das métricas (E22) para quem já usava o app e não passa pelo onboarding. Null = lendo. */
    val metricsNoticeShown: StateFlow<Boolean?> = analyticsConsent.noticeShown
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Resposta ao aviso. A escolha é gravada antes de liberar o envio. */
    fun answerMetricsNotice(keepEnabled: Boolean) {
        viewModelScope.launch {
            if (!keepEnabled) analyticsConsent.setEnabled(false)
            analyticsConsent.markNoticeShown()
        }
    }

    fun onScreenShown(screen: AnalyticsScreen) = analytics.log(AnalyticsEvent.ScreenView(screen))

    private val _missingPermissionsNag = MutableStateFlow<List<AppPermission>?>(null)

    /**
     * Lista de permissões faltando quando o aviso diário de "conta às cegas" deve
     * aparecer; null quando não há nada a avisar (tudo concedido ou já avisado hoje).
     */
    val missingPermissionsNag: StateFlow<List<AppPermission>?> = _missingPermissionsNag.asStateFlow()

    /**
     * Checa permissões e decide se o aviso do dia deve subir. Chamar ao abrir as abas.
     *
     * O limite de uma exibição por dia vale para o caso estável ("já sei, só não fiz");
     * mas se uma permissão que estava concedida some (ex.: usuário desligou a
     * Acessibilidade nas Configurações do sistema), o aviso reaparece na hora — o
     * usuário precisa saber que o app parou de funcionar, não descobrir no dia seguinte.
     */
    fun checkPermissionNag() {
        // Livro-razão (E28): a guarda desligada fica registrada mesmo que o aviso não suba hoje.
        viewModelScope.launch { runCatching { guardWatcher.check() } }
        viewModelScope.launch {
            val state = permissionsProvider.currentState()
            // Só as obrigatórias: recusar uma opcional (ex.: notificações) é escolha legítima,
            // não "conta às cegas" — não merece aviso diário.
            val missing = AppPermission.entries.filter { it.required && !state.isGranted(it) }
            if (missing.isEmpty()) {
                _missingPermissionsNag.value = null
                return@launch
            }
            val missingNames = missing.map { it.name }.toSet()
            val previouslyMissing = permissionNagPreferences.lastMissingPermissions()
            val newlyMissing = missingNames - previouslyMissing
            val today = LocalDate.now(ZoneId.systemDefault()).toEpochDay()
            if (newlyMissing.isNotEmpty() || permissionNagPreferences.lastNagEpochDay() != today) {
                _missingPermissionsNag.value = missing
            }
        }
    }

    /** Fecha o aviso e carimba o dia + o conjunto atual de permissões faltando. */
    fun dismissPermissionNag() {
        val missingNames = _missingPermissionsNag.value.orEmpty().map { it.name }.toSet()
        _missingPermissionsNag.value = null
        viewModelScope.launch {
            permissionNagPreferences.setNaggedOn(
                LocalDate.now(ZoneId.systemDefault()).toEpochDay(),
                missingNames,
            )
        }
    }
}
