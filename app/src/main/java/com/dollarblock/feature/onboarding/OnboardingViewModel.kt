package com.dollarblock.feature.onboarding

import android.content.Context
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dollarblock.core.analytics.Analytics
import com.dollarblock.core.analytics.AnalyticsConsent
import com.dollarblock.core.analytics.AnalyticsEvent
import com.dollarblock.core.analytics.AnalyticsOnboardingStep
import com.dollarblock.data.apps.InstalledAppsProvider
import com.dollarblock.data.local.prefs.OnboardingPreferences
import com.dollarblock.data.permissions.AppPermission
import com.dollarblock.data.permissions.PermissionsProvider
import com.dollarblock.data.permissions.PermissionsState
import com.dollarblock.data.usage.UsageStatsProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class QuickSummaryEntry(
    val appName: String,
    val icon: ImageBitmap?,
    val millis: Long,
    val percentage: Float,
)

data class QuickSummaryState(
    val topApps: List<QuickSummaryEntry> = emptyList(),
    /** Tempo somado dos [topApps] — a base do "sua última semana custou". */
    val topMillis: Long = 0L,
    val totalTime: String = "",
    val isLoading: Boolean = true,
)

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val permissions: PermissionsProvider,
    private val onboardingPreferences: OnboardingPreferences,
    private val usageStatsProvider: UsageStatsProvider,
    private val installedAppsProvider: InstalledAppsProvider,
    private val analytics: Analytics,
    private val analyticsConsent: AnalyticsConsent,
    @ApplicationContext private val context: Context,
) : ViewModel() {

    val onboardingCompleted: StateFlow<Boolean?> = onboardingPreferences.completed
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _permissionsState = MutableStateFlow(permissions.currentState())
    val permissionsState: StateFlow<PermissionsState> = _permissionsState

    private val _quickSummaryState = MutableStateFlow(QuickSummaryState())
    val quickSummaryState: StateFlow<QuickSummaryState> = _quickSummaryState

    init {
        viewModelScope.launch { loadQuickSummary() }
    }

    fun reloadQuickSummary() {
        if (_quickSummaryState.value.isLoading) return
        _quickSummaryState.value = _quickSummaryState.value.copy(isLoading = true)
        viewModelScope.launch { loadQuickSummary() }
    }

    private suspend fun loadQuickSummary() {
        val pm = context.packageManager
        // Só apps que a pessoa abre pela gaveta — launcher, "Controlador de permissões" e
        // afins não são o que rouba o tempo dela. As Configurações também ficam de fora.
        val usage = usageStatsProvider.getWeeklyUsageByPackage()
            .filter { (pkg, _) ->
                pkg != context.packageName &&
                    pkg != SETTINGS_PACKAGE &&
                    pm.getLaunchIntentForPackage(pkg) != null
            }
        val totalMillis = usage.values.sum()
        val top5 = usage.entries
            .sortedByDescending { it.value }
            .take(5)
            .map { (pkg, millis) ->
                val appName = runCatching {
                    pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
                }.getOrElse { pkg }
                val icon = installedAppsProvider.getIconForPackage(pkg)
                QuickSummaryEntry(
                    appName = appName,
                    icon = icon,
                    millis = millis,
                    percentage = if (totalMillis > 0) millis.toFloat() / totalMillis else 0f,
                )
            }
        _quickSummaryState.value = QuickSummaryState(
            topApps = top5,
            topMillis = top5.sumOf { it.millis },
            totalTime = formatMillis(top5.sumOf { it.millis }),
            isLoading = false,
        )
    }

    fun recheckPermissions() {
        val before = _permissionsState.value
        val now = permissions.currentState()
        _permissionsState.value = now
        AppPermission.entries
            .filter { now.isGranted(it) && !before.isGranted(it) }
            .forEach { analytics.log(AnalyticsEvent.PermissionGranted(it)) }
    }

    fun intentFor(permission: AppPermission) = when (permission) {
        AppPermission.USAGE_ACCESS -> permissions.usageAccessIntent()
        AppPermission.ACCESSIBILITY -> permissions.accessibilityIntent()
        AppPermission.OVERLAY -> permissions.overlayIntent()
        AppPermission.NOTIFICATIONS -> null
    }

    /** Página à vista. A entrada mostra o aviso das métricas (E22): é ela que libera o envio. */
    fun onPageShown(page: OnboardingPage) {
        viewModelScope.launch {
            if (page == OnboardingPage.Entry) analyticsConsent.markNoticeShown()
            analytics.log(AnalyticsEvent.OnboardingStep(page.analyticsStep()))
        }
    }

    fun completeOnboarding() {
        val requiredOk = missingRequiredPermissions(permissions.currentState()).isEmpty()
        analytics.log(AnalyticsEvent.OnboardingCompleted(requiredOk))
        viewModelScope.launch { onboardingPreferences.setCompleted() }
    }

    private fun formatMillis(millis: Long): String {
        val totalMinutes = millis / 60_000L
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        return if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m"
    }
}

private fun OnboardingPage.analyticsStep(): AnalyticsOnboardingStep = when (this) {
    OnboardingPage.Entry -> AnalyticsOnboardingStep.ENTRY
    OnboardingPage.Contract -> AnalyticsOnboardingStep.CONTRACT
    OnboardingPage.Measurement -> AnalyticsOnboardingStep.MEASUREMENT
    OnboardingPage.Lock -> AnalyticsOnboardingStep.LOCK
    is OnboardingPage.FinalSettings -> AnalyticsOnboardingStep.FINAL_SETTINGS
}

private const val SETTINGS_PACKAGE = "com.android.settings"
