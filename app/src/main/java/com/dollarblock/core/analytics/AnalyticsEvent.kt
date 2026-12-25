package com.dollarblock.core.analytics

import com.dollarblock.data.permissions.AppPermission
import com.dollarblock.domain.model.BlockExit
import com.dollarblock.domain.model.LedgerType

/**
 * Tudo o que o app pode contar para as métricas de uso (E22). A lista é fechada de propósito:
 * cada evento só aceita enums, booleanos e faixas, então não há como passar nome de app, nome de
 * pacote, minutos, limite ou salário por engano.
 */
sealed class AnalyticsEvent(val name: String, val params: Map<String, String> = emptyMap()) {

    data class ScreenView(val screen: AnalyticsScreen) :
        AnalyticsEvent("screen_view", mapOf("screen_name" to screen.id))

    data class OnboardingStep(val step: AnalyticsOnboardingStep) :
        AnalyticsEvent("onboarding_step", mapOf("step" to step.id))

    data class OnboardingCompleted(val requiredOk: Boolean) :
        AnalyticsEvent("onboarding_completed", mapOf("required_ok" to requiredOk.toString()))

    /** Permissão concedida durante o onboarding. */
    data class PermissionGranted(val permission: AppPermission) :
        AnalyticsEvent("permission_granted", mapOf("permission" to permission.name.lowercase()))

    /** Permissão vista ligada ou desligada com o app já em uso. */
    data class PermissionState(val permission: AppPermission, val on: Boolean) :
        AnalyticsEvent("permission_state", mapOf("permission" to permission.name.lowercase(), "state" to onOff(on)))

    data object AppMonitored : AnalyticsEvent("app_monitored")
    data object AppUnmonitored : AnalyticsEvent("app_unmonitored")
    data object AppRemoved : AnalyticsEvent("app_removed")

    data class LimitChanged(val change: LimitChange) :
        AnalyticsEvent("limit_changed", mapOf("change" to change.name.lowercase()))

    data object BlockShown : AnalyticsEvent("block_shown")
    data object BlockPayTapped : AnalyticsEvent("block_pay_tapped")
    data object BlockPayCanceled : AnalyticsEvent("block_pay_canceled")
    data object BlockPayFailed : AnalyticsEvent("block_pay_failed")

    data class BlockLeft(val exit: BlockExit) :
        AnalyticsEvent("block_left", mapOf("exit" to exit.name.lowercase()))

    data class DayPassGranted(val kind: DayPassKind) :
        AnalyticsEvent("day_pass_granted", mapOf("kind" to kind.name.lowercase()))

    class SettingChanged private constructor(setting: AnalyticsSetting, value: String) :
        AnalyticsEvent("setting_changed", mapOf("setting" to setting.name.lowercase(), "value" to value.lowercase())) {
        constructor(setting: AnalyticsSetting, value: Enum<*>) : this(setting, value.name)
        constructor(setting: AnalyticsSetting, on: Boolean) : this(setting, onOff(on))
    }

    data object DataErased : AnalyticsEvent("data_erased")
}

enum class AnalyticsScreen(val id: String) {
    HOME("home"),
    APPS("apps"),
    STATEMENT("statement"),
    PROFILE("profile"),
    RECEIPTS("receipts"),
    BLOCK("block"),
}

enum class AnalyticsOnboardingStep(val id: String) {
    ENTRY("1_entry"),
    CONTRACT("2_contract"),
    MEASUREMENT("3_measurement"),
    LOCK("4_lock"),
    FINAL_SETTINGS("5_final_settings"),
}

enum class LimitChange { SET, INCREASED, REDUCED, REMOVED }

enum class DayPassKind { PAID, COURTESY, FIRST_DAY_FREE }

enum class AnalyticsSetting { THEME, LANGUAGE, CURRENCY, SALARY, LIMIT_WARNINGS, REMINDERS }

private fun onOff(on: Boolean) = if (on) "on" else "off"

/** Faixa de quantidade de apps monitorados: o número exato não sai do aparelho. */
fun appCountBucket(count: Int): String = when {
    count <= 0 -> "0"
    count == 1 -> "1"
    count == 2 -> "2"
    count <= 5 -> "3-5"
    else -> "6+"
}

/**
 * Traduz uma linha do livro-razão (E28) para métrica. O livro guarda app, limite e valores; daqui
 * só sai a categoria da ação. Null = nada a contar.
 */
fun analyticsEventFor(type: LedgerType, oldValue: String?, newValue: String?): AnalyticsEvent? = when (type) {
    LedgerType.APP_MONITORED -> AnalyticsEvent.AppMonitored
    LedgerType.APP_UNMONITORED -> AnalyticsEvent.AppUnmonitored
    LedgerType.APP_REMOVED -> AnalyticsEvent.AppRemoved
    LedgerType.LIMIT_SET -> limitChange(oldValue?.toIntOrNull(), newValue?.toIntOrNull())
        ?.let { AnalyticsEvent.LimitChanged(it) }
    LedgerType.BLOCK_PAY_TAPPED -> AnalyticsEvent.BlockPayTapped
    LedgerType.BLOCK_PAY_CANCELED -> AnalyticsEvent.BlockPayCanceled
    LedgerType.BLOCK_PAY_FAILED -> AnalyticsEvent.BlockPayFailed
    LedgerType.BLOCK_LEFT -> BlockExit.entries.firstOrNull { it.name == newValue }
        ?.let { AnalyticsEvent.BlockLeft(it) }
    LedgerType.GUARD_ON -> permissionState(newValue, on = true)
    LedgerType.GUARD_OFF -> permissionState(newValue, on = false)
    LedgerType.SALARY_SET -> AnalyticsEvent.SettingChanged(AnalyticsSetting.SALARY, newValue != null)
    // Contado pelo ProfileViewModel, com a moeda como enum.
    LedgerType.CURRENCY_SET -> null
    LedgerType.DATA_RESET -> AnalyticsEvent.DataErased
}

private fun limitChange(old: Int?, new: Int?): LimitChange? = when {
    old == new -> null
    new == null -> LimitChange.REMOVED
    old == null -> LimitChange.SET
    new > old -> LimitChange.INCREASED
    else -> LimitChange.REDUCED
}

private fun permissionState(name: String?, on: Boolean): AnalyticsEvent? =
    AppPermission.entries.firstOrNull { it.name == name }?.let { AnalyticsEvent.PermissionState(it, on) }
