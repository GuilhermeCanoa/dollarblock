package com.dollarblock.feature.profile

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.dollarblock.R
import com.dollarblock.core.designsystem.DollarBlockTheme
import com.dollarblock.core.designsystem.components.DollarBlockDialog
import kotlinx.coroutines.launch

/**
 * Confirmação do "Apagar meus dados": o que vai embora, o aviso de que não tem volta e um botão
 * que só dispara se for **segurado** ([HOLD_MS]). Um toque acidental não apaga nada.
 */
@Composable
fun EraseDataDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    DollarBlockDialog(
        onDismissRequest = onDismiss,
        overline = stringResource(R.string.erase_dialog_overline),
        title = stringResource(R.string.erase_dialog_title),
        body = stringResource(R.string.erase_dialog_lead),
        dismissText = stringResource(R.string.erase_keep),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            EraseItem(Icons.Filled.Apps, stringResource(R.string.erase_item_apps))
            EraseItem(Icons.AutoMirrored.Filled.ReceiptLong, stringResource(R.string.erase_item_statement))
            EraseItem(Icons.Filled.Savings, stringResource(R.string.erase_item_settings))
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.erase_dialog_warning),
            style = MaterialTheme.typography.bodySmall,
            color = DollarBlockTheme.colors.penalty,
        )
        Spacer(Modifier.height(18.dp))
        HoldToConfirmButton(
            text = stringResource(R.string.erase_hold),
            holdingText = stringResource(R.string.erase_holding),
            onConfirmed = onConfirm,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun EraseItem(icon: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.size(10.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

/**
 * Botão de penalidade que enche enquanto o dedo fica nele e confirma ao completar. Soltar
 * antes esvazia de novo. Com TalkBack, o toque duplo e segurar (long click) confirma.
 */
@Composable
private fun HoldToConfirmButton(
    text: String,
    holdingText: String,
    onConfirmed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(16.dp)
    val penalty = DollarBlockTheme.colors.penalty
    val onPenalty = DollarBlockTheme.colors.onPenalty
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val confirm by rememberUpdatedState(onConfirmed)
    var holding by remember { mutableStateOf(false) }
    var done by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .height(54.dp)
            .clip(shape)
            .background(penalty.copy(alpha = 0.14f))
            .border(1.dp, penalty.copy(alpha = 0.6f), shape)
            .drawBehind { drawRect(penalty, size = Size(size.width * progress.value, size.height)) }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown()
                    if (done) return@awaitEachGesture
                    holding = true
                    val fill = scope.launch {
                        val remaining = ((1f - progress.value) * HOLD_MS).toInt()
                        progress.animateTo(1f, tween(remaining, easing = LinearEasing))
                        done = true
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        confirm()
                    }
                    waitForUpOrCancellation()
                    holding = false
                    if (!done) {
                        fill.cancel()
                        scope.launch { progress.animateTo(0f, tween(RELEASE_MS)) }
                    }
                }
            }
            .semantics {
                role = Role.Button
                onLongClick(label = text) {
                    if (!done) {
                        done = true
                        confirm()
                    }
                    true
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (holding) holdingText else text,
            style = MaterialTheme.typography.labelLarge,
            color = if (progress.value > 0.5f) onPenalty else penalty,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
    }
}

private const val HOLD_MS = 1_600
private const val RELEASE_MS = 250

@Preview
@Composable
private fun EraseDataDialogPreview() {
    DollarBlockTheme {
        EraseDataDialog(onConfirm = {}, onDismiss = {})
    }
}
