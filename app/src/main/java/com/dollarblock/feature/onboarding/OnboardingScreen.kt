package com.dollarblock.feature.onboarding

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dollarblock.R
import com.dollarblock.core.designsystem.DollarBlockTheme
import com.dollarblock.core.designsystem.components.DollarBlockDialog
import com.dollarblock.core.designsystem.components.PrimaryActionButton
import com.dollarblock.data.permissions.AppPermission
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Fluxo de onboarding da primeira execução (E2 → E18 → E21): 5 páginas animadas — entrada,
 * contrato (assinado no rodapé), medição (que vira o resumo da semana), tranca e últimos
 * ajustes. Cada permissão traz um passo a passo animado de como ligá-la. Nada trava o
 * usuário: recusar uma obrigatória só mostra um aviso. Concluído uma vez, não volta.
 */
@Composable
fun OnboardingScreen(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: OnboardingViewModel = hiltViewModel(),
) {
    val permissionsState by viewModel.permissionsState.collectAsStateWithLifecycle()
    val quickSummaryState by viewModel.quickSummaryState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.recheckPermissions()
        viewModel.reloadQuickSummary()
    }

    val pages = remember {
        onboardingPages(askNotifications = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
    }
    val pagerState = rememberPagerState(pageCount = { pages.size })
    val scope = rememberCoroutineScope()
    // Relógio da assinatura: o botão anima, a folha do contrato desenha.
    val signProgress = remember { Animatable(0f) }
    val currentPage = pages[pagerState.currentPage]

    LaunchedEffect(pagerState.settledPage) { viewModel.onPageShown(pages[pagerState.settledPage]) }

    fun goTo(index: Int) {
        scope.launch { pagerState.animateScrollToPage(index) }
    }
    fun next() = goTo(pagerState.currentPage + 1)

    val notificationsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { viewModel.recheckPermissions() }
    var showAccessibilityDisclosure by remember { mutableStateOf(false) }
    var skipWarningFor by remember { mutableStateOf<AppPermission?>(null) }
    var closing by remember { mutableStateOf(false) }

    fun request(permission: AppPermission) {
        if (permission == AppPermission.NOTIFICATIONS &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        ) {
            notificationsLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else if (permission == AppPermission.ACCESSIBILITY) {
            // Declaração em destaque (política do Play) antes de abrir as Configurações.
            showAccessibilityDisclosure = true
        } else {
            viewModel.intentFor(permission)?.let { context.startActivity(it) }
        }
    }

    /** Sai da página atual; na última, fecha o onboarding com o carimbo "CONTA ABERTA". */
    fun leavePage() {
        if (currentPage is OnboardingPage.FinalSettings) closing = true else next()
    }

    /** Sair sem uma obrigatória da página pede confirmação; senão, segue. */
    fun tryLeavePage() {
        val pending = pendingRequiredOn(currentPage, permissionsState)
        if (pending != null) skipWarningFor = pending else leavePage()
    }

    // O swipe só vale na entrada: o contrato pede assinatura e as permissões, os botões.
    // O Back do sistema é o caminho de volta.
    BackHandler(enabled = pagerState.currentPage > 0 && !closing) { goTo(pagerState.currentPage - 1) }

    if (showAccessibilityDisclosure) {
        AccessibilityDisclosureDialog(
            onAllow = {
                showAccessibilityDisclosure = false
                viewModel.intentFor(AppPermission.ACCESSIBILITY)?.let { context.startActivity(it) }
            },
            onDeny = { showAccessibilityDisclosure = false },
        )
    }

    skipWarningFor?.let { permission ->
        DollarBlockDialog(
            onDismissRequest = { skipWarningFor = null },
            title = stringResource(R.string.onb_skip_required_title, stringResource(permissionNameRes(permission))),
            body = stringResource(R.string.onb_skip_required_body, stringResource(permissionWithoutRes(permission))),
            confirmText = stringResource(R.string.onb_skip_required_grant),
            onConfirm = {
                skipWarningFor = null
                request(permission)
            },
            dismissText = stringResource(R.string.onb_skip_required_proceed),
            onDismiss = {
                skipWarningFor = null
                leavePage()
            },
        )
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 16.dp),
        ) {
            // A margem lateral fica em cada peça, não no Column: assim a arte da 1ª página
            // pode sangrar até as bordas da tela (o pager corta o que passa da largura dele).
            val gutter = Modifier.padding(horizontal = 24.dp)
            OnboardingProgress(current = pagerState.currentPage, count = pages.size, modifier = gutter)

            // O pager se estende por baixo da área dos botões (até o fim da tela), que é
            // desenhada por cima dele. Só a Medição com acesso concedido usa esse espaço — a
            // praia continua até embaixo e se funde com o fundo; as outras páginas recuam.
            val density = LocalDensity.current
            var actionsHeightPx by remember { mutableIntStateOf(0) }
            val bottomBleed = with(density) { actionsHeightPx.toDp() } + 16.dp
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = currentPage is OnboardingPage.Entry,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .layout { measurable, constraints ->
                        val extra = bottomBleed.roundToPx()
                        val placeable = measurable.measure(
                            constraints.copy(
                                minHeight = constraints.minHeight + extra,
                                maxHeight = constraints.maxHeight + extra,
                            ),
                        )
                        layout(placeable.width, placeable.height - extra) { placeable.place(0, 0) }
                    },
            ) { index ->
                val active = pagerState.settledPage == index
                val page = pages[index]
                val bleeds = page is OnboardingPage.Measurement && permissionsState.usageAccess
                Box(Modifier.fillMaxSize().padding(bottom = if (bleeds) 0.dp else bottomBleed)) {
                    when (page) {
                        OnboardingPage.Entry -> EntryPage(active)
                        OnboardingPage.Contract -> ContractPage(active, signProgress = { signProgress.value }, modifier = gutter)
                        OnboardingPage.Measurement -> MeasurementPage(
                            active = active,
                            granted = permissionsState.usageAccess,
                            summary = quickSummaryState,
                            modifier = gutter,
                            bottomBleed = if (bleeds) bottomBleed else 0.dp,
                        )
                        OnboardingPage.Lock -> LockPage(active, granted = permissionsState.accessibility, modifier = gutter)
                        is OnboardingPage.FinalSettings -> FinalSettingsPage(
                            active = active,
                            page = page,
                            permissions = permissionsState,
                            onRequest = ::request,
                            modifier = gutter,
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .onSizeChanged { actionsHeightPx = it.height }
                    .then(gutter)
                    .padding(top = 16.dp),
            ) {
                when (currentPage) {
                    OnboardingPage.Entry -> {
                        PrimaryActionButton(
                            text = stringResource(R.string.onb_continue),
                            onClick = ::next,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            text = stringResource(R.string.metrics_onboarding_notice),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                        )
                    }
                    OnboardingPage.Contract -> SignButton(
                        text = stringResource(R.string.onb_sign),
                        progress = signProgress,
                        onClick = ::next,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OnboardingPage.Measurement, OnboardingPage.Lock -> {
                        val permission = permissionsOn(currentPage).first()
                        if (permissionsState.isGranted(permission)) {
                            PrimaryActionButton(
                                text = stringResource(R.string.onb_continue),
                                onClick = ::next,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        } else {
                            PrimaryActionButton(
                                text = stringResource(R.string.onb_perm_grant),
                                onClick = { request(permission) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            TextButton(
                                onClick = ::tryLeavePage,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                            ) {
                                Text(stringResource(R.string.onb_perm_not_now))
                            }
                        }
                    }
                    is OnboardingPage.FinalSettings -> {
                        PrimaryActionButton(
                            text = stringResource(R.string.onb_open_tab),
                            onClick = { if (!closing) tryLeavePage() },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        // Não trava ninguém: só avisa o que fica faltando e onde regularizar.
                        val missingRequired = missingRequiredPermissions(permissionsState)
                        AnimatedVisibility(missingRequired.isNotEmpty()) {
                            Text(
                                text = stringResource(
                                    R.string.onb_finish_missing_hint,
                                    missingRequired.map { stringResource(permissionNameRes(it)) }.joinToString(),
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp),
                            )
                        }
                    }
                }
            }
        }

        if (closing) {
            OpenTabOverlay(
                onDone = {
                    viewModel.completeOnboarding()
                    onFinished()
                },
            )
        }
    }
}

/** Fim do onboarding: a tela escurece e desce o carimbo "CONTA ABERTA"; depois, Home. */
@Composable
private fun OpenTabOverlay(onDone: () -> Unit) {
    val animate = rememberAnimationsEnabled()
    LaunchedEffect(Unit) {
        delay(if (animate) 1_300L else 300L)
        onDone()
    }
    AnimatedVisibility(visible = true, enter = fadeIn(tween(200))) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background.copy(alpha = 0.92f))
                // Engole toques: nada de tocar duas vezes no botão por baixo.
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
        ) {
            Stamp(
                text = stringResource(R.string.onb_stamp_open),
                color = DollarBlockTheme.colors.success,
                fontSize = 30.sp,
                borderWidth = 3.dp,
            )
        }
    }
}

private fun permissionNameRes(permission: AppPermission): Int = when (permission) {
    AppPermission.USAGE_ACCESS -> R.string.perm_usage
    AppPermission.ACCESSIBILITY -> R.string.perm_accessibility
    AppPermission.OVERLAY -> R.string.perm_overlay
    AppPermission.NOTIFICATIONS -> R.string.perm_notifications
}

/** O que o app perde sem a permissão — o corpo do "Seguir sem X?". Só obrigatórias chegam aqui. */
private fun permissionWithoutRes(permission: AppPermission): Int = when (permission) {
    AppPermission.USAGE_ACCESS -> R.string.onb_perm_usage_without
    AppPermission.ACCESSIBILITY -> R.string.onb_perm_accessibility_without
    AppPermission.OVERLAY, AppPermission.NOTIFICATIONS -> R.string.onb_perm_overlay_without
}

/**
 * O botão "Assinar o contrato": a assinatura se desenha na folha que o escudo segura
 * ([ContractPage] lê o mesmo [progress]); com haptic no fim do traço e um respiro para ver a
 * assinatura pronta antes de seguir.
 */
@Composable
private fun SignButton(
    text: String,
    progress: Animatable<Float, AnimationVector1D>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var signing by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    val animate = rememberAnimationsEnabled()

    LaunchedEffect(signing) {
        if (signing) {
            progress.snapTo(0f)
            if (animate) {
                // Começa num valor > 0: a página já sabe que está assinando e mostra a folha.
                progress.snapTo(0.001f)
                delay(SIGN_LEAD_MS)
                progress.animateTo(1f, tween(SIGN_STROKE_MS, easing = LinearEasing))
            } else {
                progress.snapTo(1f)
            }
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            if (animate) delay(SIGN_HOLD_MS)
            onClick()
            signing = false
        }
    }

    // Continua aceso enquanto assina (cinza parecia erro); toques repetidos são ignorados.
    PrimaryActionButton(
        text = text,
        onClick = { if (!signing) signing = true },
        modifier = modifier,
    )
}

/** Espera antes do traço: dá tempo de a folha aparecer (se ainda não estava à vista). */
private const val SIGN_LEAD_MS = 180L
private const val SIGN_STROKE_MS = 700
private const val SIGN_HOLD_MS = 350L

@Composable
private fun AccessibilityDisclosureDialog(onAllow: () -> Unit, onDeny: () -> Unit) {
    AlertDialog(
        onDismissRequest = { /* consentimento exige ação afirmativa — ignora toque fora/back */ },
        title = { Text(stringResource(R.string.onb_a11y_disclosure_title)) },
        text = { Text(stringResource(R.string.onb_a11y_disclosure_body)) },
        confirmButton = {
            Button(onClick = onAllow) {
                Text(stringResource(R.string.onb_a11y_disclosure_allow))
            }
        },
        dismissButton = {
            TextButton(onClick = onDeny) {
                Text(stringResource(R.string.onb_a11y_disclosure_deny))
            }
        },
    )
}
