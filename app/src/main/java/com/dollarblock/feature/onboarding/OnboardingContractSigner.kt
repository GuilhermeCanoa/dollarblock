package com.dollarblock.feature.onboarding

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dollarblock.R
import com.dollarblock.core.designsystem.mascot.ArmPose
import com.dollarblock.core.designsystem.mascot.MascotChoreography
import com.dollarblock.core.designsystem.mascot.MascotPose
import com.dollarblock.core.designsystem.mascot.drawShieldMascot
import com.dollarblock.core.designsystem.mascot.drawShieldMascotHands
import kotlin.math.PI
import kotlin.math.sin

/*
 * O escudo segurando o contrato para o usuário assinar, no fim da página "O combinado".
 * Mesma montagem da cena B da tela de bloqueio: corpo atrás do papel, mãos por cima da borda
 * de cima. O papel é composable (texto de verdade); o escudo é Canvas, decorativo.
 */

// Palco em unidades da arte, com os pés em (0, 0): o papel esconde as pernas.
private const val STAGE_LEFT = -46f
private const val STAGE_RIGHT = 46f
private const val STAGE_TOP = -96f
private const val STAGE_BOTTOM = 6f

/** Borda de cima do papel: na altura das mãos, para os dedos ficarem por cima dela. */
private const val PAPER_TOP = -48f
private const val PAPER_WIDTH = 82f

private val UNIT = 1.5.dp

/** Mãos na borda de cima do papel (a mesma pegada da cena B do bloqueio). */
private val Grip = ArmPose(24f, 6f)

private val Paper = Color(0xFFF4F1E8)
private val PaperInk = Color(0xFF1C2B24)
private val PenInk = Color(0xFF1F3A93)

/**
 * O escudo sobe com o contrato quando [shown] vira true (antes disso o espaço já está
 * reservado, nada pula). [signProgress] (0..1) desenha a assinatura no papel — é o mesmo
 * relógio do botão "Assinar". Parado com "Remover animações".
 */
@Composable
internal fun ContractSigner(
    shown: Boolean,
    active: Boolean,
    animate: Boolean,
    signProgress: () -> Float,
    modifier: Modifier = Modifier,
) {
    val rise = remember { Animatable(if (shown && !animate) 1f else 0f) }
    var time by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(shown, animate) {
        when {
            !shown -> rise.snapTo(0f)
            !animate -> rise.snapTo(1f)
            else -> rise.animateTo(1f, tween(560, easing = FastOutSlowInEasing))
        }
    }
    if (animate) {
        LaunchedEffect(shown, active) {
            if (!shown || !active) return@LaunchedEffect
            val start = withFrameNanos { it } - (time * 1e9f).toLong()
            while (true) withFrameNanos { time = (it - start) / 1e9f }
        }
    }

    val stageW = STAGE_RIGHT - STAGE_LEFT
    val stageH = STAGE_BOTTOM - STAGE_TOP
    val pose = { signerPose(if (animate) time else 99f, signProgress()) }

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier
            .width(UNIT * stageW)
            .graphicsLayer {
                val r = rise.value
                alpha = r
                translationY = (1f - r) * 40.dp.toPx()
                rotationZ = -4f * (1f - r)
            },
    ) {
        // Corpo atrás do papel (as mãos vêm depois, por cima dele).
        Canvas(Modifier.size(UNIT * stageW, UNIT * stageH)) {
            val unit = size.width / stageW
            translate(-STAGE_LEFT * unit, -STAGE_TOP * unit) {
                drawShieldMascot(pose(), unit, hands = false)
            }
        }
        ContractPaper(
            signProgress = signProgress,
            modifier = Modifier
                .padding(top = UNIT * (PAPER_TOP - STAGE_TOP))
                .width(UNIT * PAPER_WIDTH),
        )
        Canvas(Modifier.size(UNIT * stageW, UNIT * stageH)) {
            val unit = size.width / stageW
            translate(-STAGE_LEFT * unit, -STAGE_TOP * unit) {
                drawShieldMascotHands(pose(), unit)
            }
        }
    }
}

/**
 * Pose do escudo no instante [t] (s desde que subiu) e com a assinatura em [sign]: respira
 * inclinando a cabeça, brilho na lente de vez em quando e uma sobrancelha erguida; enquanto
 * o usuário assina, olha para o papel; assinado, ergue as sobrancelhas, satisfeito.
 */
internal fun signerPose(t: Float, sign: Float): MascotPose {
    val base = MascotPose(
        x = 0f, y = 0f, brow = -0.15f, frontArm = Grip, backArm = Grip,
        tilt = 1.4f * sin(2f * PI.toFloat() * t / 3.6f),
    )
    if (sign >= 1f) return base.copy(brow = 0.55f, quirk = 0.2f)
    if (sign > 0f) return base.copy(lookDown = MascotChoreography.keys(sign, 0f to 0f, 0.2f to 1f))
    // Logo que chega, um brilho na lente; depois, a cada ~8 s, brilho e sobrancelha.
    val cycle = if (t < 2f) t + 6f else (t - 2f) % 8f + 2f
    val glint = if (cycle in 6.2f..7.2f) cycle - 6.2f else -1f
    val quirk = MascotChoreography.keys(cycle, 2.5f to 0f, 2.9f to 1f, 4.1f to 1f, 4.5f to 0f)
    return base.copy(glint = glint, quirk = quirk)
}

/** A folha do contrato: título, linhas de texto e o campo da assinatura. */
@Composable
private fun ContractPaper(signProgress: () -> Float, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(4.dp)
    Column(
        modifier = modifier
            .shadow(6.dp, shape)
            .clip(shape)
            .background(Paper)
            // Em cima, folga para os dedos do escudo não taparem o título.
            .padding(start = 12.dp, end = 12.dp, top = 15.dp, bottom = 9.dp),
    ) {
        Text(
            text = stringResource(R.string.onb_penalty_title).uppercase(),
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 8.sp,
            lineHeight = 10.sp,
            letterSpacing = 1.5.sp,
            color = PaperInk,
        )
        Spacer(Modifier.height(6.dp))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(1f, 0.86f, 0.94f, 0.55f).forEach { span ->
                Box(
                    Modifier
                        .fillMaxWidth(span)
                        .height(2.5.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(PaperInk.copy(alpha = 0.18f)),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(24.dp),
        ) {
            val w = size.width
            val h = size.height
            val line = h * 0.86f
            // O "X" do lugar da assinatura e a linha.
            val x = 4.dp.toPx()
            drawLine(PaperInk.copy(alpha = 0.6f), Offset(0f, line - x * 1.6f), Offset(x, line - x * 0.6f), 1.2.dp.toPx())
            drawLine(PaperInk.copy(alpha = 0.6f), Offset(x, line - x * 1.6f), Offset(0f, line - x * 0.6f), 1.2.dp.toPx())
            drawLine(PaperInk.copy(alpha = 0.45f), Offset(x * 2f, line), Offset(w, line), 1.dp.toPx())
            val p = signProgress().coerceIn(0f, 1f)
            if (p <= 0f) return@Canvas
            val l = x * 2.5f
            val sw = w - l
            val full = Path().apply {
                moveTo(l + sw * 0.02f, h * 0.62f)
                cubicTo(l + sw * 0.10f, h * 0.0f, l + sw * 0.18f, h * 0.05f, l + sw * 0.22f, h * 0.55f)
                cubicTo(l + sw * 0.26f, h * 0.95f, l + sw * 0.34f, h * 0.70f, l + sw * 0.40f, h * 0.35f)
                cubicTo(l + sw * 0.46f, h * 0.05f, l + sw * 0.52f, h * 0.30f, l + sw * 0.50f, h * 0.60f)
                cubicTo(l + sw * 0.49f, h * 0.85f, l + sw * 0.62f, h * 0.55f, l + sw * 0.70f, h * 0.40f)
                cubicTo(l + sw * 0.78f, h * 0.25f, l + sw * 0.86f, h * 0.65f, l + sw * 0.98f, h * 0.50f)
            }
            val measure = android.graphics.PathMeasure(full.asAndroidPath(), false)
            val part = android.graphics.Path()
            measure.getSegment(0f, measure.length * p, part, true)
            drawPath(part.asComposePath(), PenInk, style = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round))
        }
        Text(
            text = stringResource(R.string.onb_contract_paper_sign),
            fontSize = 7.sp,
            lineHeight = 9.sp,
            color = PaperInk.copy(alpha = 0.55f),
            modifier = Modifier.padding(start = 10.dp, top = 2.dp),
        )
    }
}
