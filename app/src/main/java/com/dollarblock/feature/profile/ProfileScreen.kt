package com.dollarblock.feature.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Accessibility
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.dollarblock.BuildConfig
import com.dollarblock.data.local.prefs.AppLanguage
import com.dollarblock.data.local.prefs.AppTheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dollarblock.R
import com.dollarblock.core.designsystem.DollarBlockTheme
import com.dollarblock.core.designsystem.components.DollarBlockDialog
import com.dollarblock.core.designsystem.components.HomeTopRow
import com.dollarblock.core.designsystem.components.homePalette
import com.dollarblock.core.designsystem.components.SectionHeader
import com.dollarblock.data.local.prefs.CurrencyPreference
import com.dollarblock.data.permissions.AppPermission
import com.dollarblock.data.permissions.PermissionsState
import com.dollarblock.domain.model.MoneyFormat

/**
 * Profile — identidade do usuário, estatísticas, permissões e preferências.
 *
 * E8: **Permissões** refletem o estado real (via [ProfileViewModel] + `PermissionsProvider`),
 * re-checado em `ON_RESUME` — tocar numa permissão pendente abre a tela do sistema. O
 * **cabeçalho de estatísticas** (limites ativos, tempo economizado, bloqueios de hoje) usa
 * dados reais. O item **Histórico** abre a tela de eventos reais. Tema/Sobre ainda são mock.
 */
@Composable
fun ProfileScreen(
    onOpenHistory: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val permissions by viewModel.permissions.collectAsStateWithLifecycle()
    val stats by viewModel.stats.collectAsStateWithLifecycle()
    val theme by viewModel.theme.collectAsStateWithLifecycle()
    val language by viewModel.language.collectAsStateWithLifecycle()
    val currencyPreference by viewModel.currencyPreference.collectAsStateWithLifecycle()
    val notificationsEnabled by viewModel.notificationsEnabled.collectAsStateWithLifecycle()
    val nudgesEnabled by viewModel.nudgesEnabled.collectAsStateWithLifecycle()
    val metricsEnabled by viewModel.metricsEnabled.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // Re-checa as permissões sempre que a tela volta ao foreground (igual ao onboarding).
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refresh() }

    val notificationsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { viewModel.refresh() }

    fun requestPermission(permission: AppPermission) {
        // Já concedida: o app não consegue revogar sozinho, então leva o usuário às
        // configurações de notificação do sistema (onde ele desliga). Pendente: pede em runtime.
        if (permission == AppPermission.NOTIFICATIONS && !permissions.notifications &&
            android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU
        ) {
            notificationsLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.intentFor(permission)?.let { context.startActivity(it) }
        }
    }

    ProfileScreenContent(
        permissions = permissions,
        stats = stats,
        theme = theme,
        language = language,
        currencyPreference = currencyPreference,
        notificationsEnabled = notificationsEnabled,
        nudgesEnabled = nudgesEnabled,
        metricsEnabled = metricsEnabled,
        onRequestPermission = ::requestPermission,
        onOpenHistory = onOpenHistory,
        onThemeChange = viewModel::setTheme,
        onLanguageChange = viewModel::setLanguage,
        onCurrencyChange = viewModel::setCurrencyPreference,
        onNotificationsEnabledChange = viewModel::setNotificationsEnabled,
        onNudgesEnabledChange = viewModel::setNudgesEnabled,
        onMetricsEnabledChange = viewModel::setMetricsEnabled,
        onResetAllData = viewModel::resetAllData,
        modifier = modifier,
    )
}

@Composable
private fun ProfileScreenContent(
    permissions: PermissionsState,
    stats: ProfileStats,
    theme: AppTheme,
    language: AppLanguage,
    currencyPreference: CurrencyPreference,
    notificationsEnabled: Boolean,
    nudgesEnabled: Boolean,
    metricsEnabled: Boolean,
    onRequestPermission: (AppPermission) -> Unit,
    onOpenHistory: () -> Unit,
    onThemeChange: (AppTheme) -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onCurrencyChange: (CurrencyPreference) -> Unit,
    onNotificationsEnabledChange: (Boolean) -> Unit,
    onNudgesEnabledChange: (Boolean) -> Unit,
    onMetricsEnabledChange: (Boolean) -> Unit,
    onResetAllData: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showResetDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showAccessibilityDisclosure by remember { mutableStateOf(false) }

    if (showAccessibilityDisclosure) {
        AlertDialog(
            onDismissRequest = { /* consentimento exige ação afirmativa — ignora toque fora/back */ },
            title = { Text(stringResource(R.string.onb_a11y_disclosure_title)) },
            text = { Text(stringResource(R.string.onb_a11y_disclosure_body)) },
            confirmButton = {
                Button(onClick = {
                    showAccessibilityDisclosure = false
                    onRequestPermission(AppPermission.ACCESSIBILITY)
                }) {
                    Text(stringResource(R.string.onb_a11y_disclosure_allow))
                }
            },
            dismissButton = {
                TextButton(onClick = { showAccessibilityDisclosure = false }) {
                    Text(stringResource(R.string.onb_a11y_disclosure_deny))
                }
            },
        )
    }

    if (showThemeDialog) {
        ThemePickerDialog(
            current = theme,
            onSelect = { onThemeChange(it); showThemeDialog = false },
            onDismiss = { showThemeDialog = false },
        )
    }

    if (showLanguageDialog) {
        LanguagePickerDialog(
            current = language,
            onSelect = { onLanguageChange(it); showLanguageDialog = false },
            onDismiss = { showLanguageDialog = false },
        )
    }

    if (showAboutDialog) {
        AboutDialog(onDismiss = { showAboutDialog = false })
    }

    if (showPrivacyDialog) {
        PrivacyDialog(onDismiss = { showPrivacyDialog = false })
    }

    if (showResetDialog) {
        EraseDataDialog(
            onConfirm = { onResetAllData(); showResetDialog = false },
            onDismiss = { showResetDialog = false },
        )
    }

    val palette = homePalette()
    val scrollState = rememberScrollState()
    val statusBarPx = WindowInsets.statusBars.getTop(LocalDensity.current).toFloat()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .drawBehind {
                with(palette) {
                    drawHeroGlow(centerY = 90.dp.toPx() - scrollState.value, radius = 380.dp.toPx(), extendUp = statusBarPx)
                }
            }
            .verticalScroll(scrollState)
            .padding(start = 20.dp, end = 20.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Já estamos no Perfil: o escudo aparece só para manter o topo igual às outras abas.
        HomeTopRow(palette = palette, onOpenProfile = null, horizontalPadding = 0.dp)

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile(
                icon = Icons.Filled.Block,
                value = stats.blocksToday.toString(),
                label = stringResource(R.string.profile_blocks_today),
                modifier = Modifier.weight(1f),
            )
            StatTile(
                icon = Icons.Filled.Savings,
                value = stats.moneyLostToday?.let { MoneyFormat.format(it, stats.currency) } ?: "—",
                label = stringResource(R.string.home_money_lost_today),
                modifier = Modifier.weight(1f),
            )
            StatTile(
                icon = Icons.Filled.Shield,
                value = stats.activeLimitsCount.toString(),
                label = stringResource(R.string.profile_active_limits),
                modifier = Modifier.weight(1f),
            )
        }

        // Sigilo bancário logo acima das permissões: é ali que nasce a desconfiança
        // ("por que esse app quer Acessibilidade?"), então a resposta mora ao lado.
        PrivacyCard(onClick = { showPrivacyDialog = true })

        SectionHeader(text = stringResource(R.string.profile_permissions))
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = homePalette().walletBg),
            border = BorderStroke(1.dp, homePalette().walletBorder),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        ) {
            Column {
                PermissionRow(
                    icon = Icons.Filled.QueryStats,
                    title = stringResource(R.string.perm_usage),
                    description = stringResource(R.string.perm_usage_desc),
                    granted = permissions.usageAccess,
                    onClick = { onRequestPermission(AppPermission.USAGE_ACCESS) },
                )
                PermissionRow(
                    icon = Icons.Filled.Accessibility,
                    title = stringResource(R.string.perm_accessibility),
                    description = stringResource(R.string.perm_accessibility_desc),
                    granted = permissions.accessibility,
                    onClick = {
                        if (permissions.accessibility) {
                            onRequestPermission(AppPermission.ACCESSIBILITY)
                        } else {
                            showAccessibilityDisclosure = true
                        }
                    },
                )
                PermissionRow(
                    icon = Icons.Filled.Layers,
                    title = stringResource(R.string.perm_overlay),
                    description = stringResource(R.string.perm_overlay_desc),
                    granted = permissions.overlay,
                    onClick = { onRequestPermission(AppPermission.OVERLAY) },
                )
                PermissionRow(
                    icon = Icons.Filled.Notifications,
                    title = stringResource(R.string.perm_notifications),
                    description = stringResource(R.string.perm_notifications_desc),
                    granted = permissions.notifications,
                    onClick = { onRequestPermission(AppPermission.NOTIFICATIONS) },
                )
            }
        }

        SectionHeader(text = stringResource(R.string.profile_preferences))
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = homePalette().walletBg),
            border = BorderStroke(1.dp, homePalette().walletBorder),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        ) {
            Column {
                SettingRow(
                    icon = Icons.Filled.Palette,
                    title = stringResource(R.string.pref_theme),
                    value = stringResource(
                        when (theme) {
                            AppTheme.DARK -> R.string.pref_theme_dark
                            AppTheme.LIGHT -> R.string.pref_theme_light
                            AppTheme.SYSTEM -> R.string.pref_theme_system
                        },
                    ),
                    onClick = { showThemeDialog = true },
                )
                SettingRow(
                    icon = Icons.Filled.Language,
                    title = stringResource(R.string.pref_language),
                    value = stringResource(languageLabelRes(language)),
                    onClick = { showLanguageDialog = true },
                )
                SettingSwitchRow(
                    icon = Icons.Filled.Notifications,
                    title = stringResource(R.string.pref_notifications),
                    description = stringResource(R.string.pref_notifications_desc),
                    checked = notificationsEnabled,
                    onCheckedChange = onNotificationsEnabledChange,
                )
                SettingSwitchRow(
                    icon = Icons.Filled.Notifications,
                    title = stringResource(R.string.pref_nudges),
                    description = stringResource(R.string.pref_nudges_desc),
                    checked = nudgesEnabled,
                    onCheckedChange = onNudgesEnabledChange,
                )
                SettingSwitchRow(
                    icon = Icons.Filled.QueryStats,
                    title = stringResource(R.string.pref_metrics),
                    description = stringResource(R.string.pref_metrics_desc),
                    checked = metricsEnabled,
                    onCheckedChange = onMetricsEnabledChange,
                )
                SettingRow(
                    icon = Icons.Filled.History,
                    title = stringResource(R.string.pref_history),
                    value = stringResource(R.string.pref_history_value),
                    onClick = onOpenHistory,
                )
                SettingRow(
                    icon = Icons.Filled.Info,
                    title = stringResource(R.string.pref_about),
                    value = null,
                    onClick = { showAboutDialog = true },
                )
            }
        }

        SectionHeader(text = stringResource(R.string.profile_account_section))
        EraseDataCard(onClick = { showResetDialog = true })
    }
}

/** "Apagar meus dados": a única porta para zerar a conta, com a confirmação de segurar. */
@Composable
private fun EraseDataCard(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val penalty = DollarBlockTheme.colors.penalty
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = homePalette().walletBg),
        border = BorderStroke(1.dp, penalty.copy(alpha = 0.35f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Filled.DeleteForever,
                contentDescription = null,
                tint = penalty,
                modifier = Modifier.size(24.dp),
            )
            Spacer(Modifier.size(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.erase_row_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = penalty,
                )
                Text(
                    text = stringResource(R.string.erase_row_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun StatTile(
    icon: ImageVector,
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = homePalette().walletBg),
        border = BorderStroke(1.dp, homePalette().walletBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PermissionRow(
    icon: ImageVector,
    title: String,
    description: String,
    granted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(24.dp),
        )
        Spacer(Modifier.size(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.size(12.dp))
        StatusChip(granted = granted)
    }
}

@Composable
private fun StatusChip(granted: Boolean, modifier: Modifier = Modifier) {
    val color = if (granted) DollarBlockTheme.colors.success else DollarBlockTheme.colors.alert
    val icon = if (granted) Icons.Filled.CheckCircle else Icons.Filled.Schedule
    val label = stringResource(
        if (granted) R.string.perm_status_granted else R.string.perm_status_pending,
    )
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.15f))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = color,
        )
    }
}

@Composable
private fun SettingRow(
    icon: ImageVector,
    title: String,
    value: String?,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(24.dp),
        )
        Spacer(Modifier.size(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        if (value != null) {
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.size(8.dp))
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp),
        )
    }
}

@Composable
private fun SettingSwitchRow(
    icon: ImageVector,
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(24.dp),
        )
        Spacer(Modifier.size(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.size(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

/** Linha de opção com rádio, compartilhada pelos pickers de tema/idioma/moeda. */
@Composable
private fun PickerOptionRow(
    label: String,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        androidx.compose.material3.RadioButton(
            selected = selected,
            onClick = onSelect,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun ThemePickerDialog(
    current: AppTheme,
    onSelect: (AppTheme) -> Unit,
    onDismiss: () -> Unit,
) {
    DollarBlockDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.pref_theme),
        dismissText = stringResource(R.string.apps_limit_dialog_cancel),
    ) {
        listOf(
            AppTheme.DARK to R.string.pref_theme_dark,
            AppTheme.LIGHT to R.string.pref_theme_light,
            AppTheme.SYSTEM to R.string.pref_theme_system,
        ).forEach { (option, labelRes) ->
            PickerOptionRow(
                label = stringResource(labelRes),
                selected = current == option,
                onSelect = { onSelect(option) },
            )
        }
    }
}

/**
 * Sobre o DollarBlock — o contrato explicado sem letra miúda: o app não sequestra o
 * celular, não é vírus e pode ser desativado quando o usuário quiser.
 */
@Composable
private fun AboutDialog(onDismiss: () -> Unit) {
    DollarBlockDialog(
        onDismissRequest = onDismiss,
        overline = stringResource(R.string.app_slogan),
        title = stringResource(R.string.pref_about),
        body = stringResource(R.string.about_body) + "\n\n" +
            stringResource(R.string.about_version, BuildConfig.VERSION_NAME),
        confirmText = stringResource(R.string.home_card_info_ok),
        onConfirm = onDismiss,
    )
}

/**
 * Cartão "Sigilo bancário": uma linha só, sempre à mão no Perfil. Os detalhes ficam no
 * [PrivacyDialog] — o resto do app não repete o aviso.
 */
@Composable
private fun PrivacyCard(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = homePalette().walletBg),
        border = BorderStroke(1.dp, DollarBlockTheme.colors.success.copy(alpha = 0.35f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Filled.Lock,
                contentDescription = null,
                tint = DollarBlockTheme.colors.success,
                modifier = Modifier.size(24.dp),
            )
            Spacer(Modifier.size(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.privacy_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.privacy_row_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

/** O extrato do que fica no aparelho, do que não existe e de como apagar tudo. */
@Composable
private fun PrivacyDialog(onDismiss: () -> Unit) {
    DollarBlockDialog(
        onDismissRequest = onDismiss,
        overline = stringResource(R.string.privacy_title),
        title = stringResource(R.string.privacy_dialog_title),
        body = stringResource(R.string.privacy_dialog_body),
        confirmText = stringResource(R.string.home_card_info_ok),
        onConfirm = onDismiss,
    )
}

private fun languageLabelRes(language: AppLanguage): Int = when (language) {
    AppLanguage.SYSTEM -> R.string.pref_language_system
    AppLanguage.ENGLISH -> R.string.pref_language_en
    AppLanguage.PORTUGUESE -> R.string.pref_language_pt
    AppLanguage.HINDI -> R.string.pref_language_hi
}

@Composable
private fun LanguagePickerDialog(
    current: AppLanguage,
    onSelect: (AppLanguage) -> Unit,
    onDismiss: () -> Unit,
) {
    DollarBlockDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.pref_language),
        dismissText = stringResource(R.string.apps_limit_dialog_cancel),
    ) {
        listOf(
            AppLanguage.SYSTEM,
            AppLanguage.ENGLISH,
            AppLanguage.PORTUGUESE,
            AppLanguage.HINDI,
        ).forEach { option ->
            PickerOptionRow(
                label = stringResource(languageLabelRes(option)),
                selected = current == option,
                onSelect = { onSelect(option) },
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ProfileScreenPreview() {
    DollarBlockTheme {
        ProfileScreenContent(
            permissions = PermissionsState(
                usageAccess = true,
                accessibility = false,
                overlay = false,
                notifications = true,
            ),
            stats = ProfileStats(activeLimitsCount = 3, moneyLostToday = 8.33, blocksToday = 4),
            theme = AppTheme.DARK,
            language = AppLanguage.SYSTEM,
            currencyPreference = CurrencyPreference.SYSTEM,
            notificationsEnabled = true,
            nudgesEnabled = true,
            metricsEnabled = true,
            onRequestPermission = {},
            onOpenHistory = {},
            onThemeChange = {},
            onLanguageChange = {},
            onCurrencyChange = {},
            onNotificationsEnabledChange = {},
            onNudgesEnabledChange = {},
            onMetricsEnabledChange = {},
            onResetAllData = {},
        )
    }
}
