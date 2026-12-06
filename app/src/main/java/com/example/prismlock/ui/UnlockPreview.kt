package com.example.prismlock.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.prismlock.engine.UnlockTransition
import com.example.prismlock.model.Project
import com.example.prismlock.model.UnlockStyle
import kotlin.math.cos

internal fun unlockStyleLabel(style: UnlockStyle): String = when (style) {
    UnlockStyle.FADE -> "Esmaecer"
    UnlockStyle.DOOR_LEFT -> "Porta (dobradiça à esquerda)"
    UnlockStyle.DOOR_RIGHT -> "Porta (dobradiça à direita)"
    UnlockStyle.DOORS_SPLIT -> "Portas duplas"
    UnlockStyle.SLIDE_UP -> "Subir"
    UnlockStyle.ZOOM -> "Aproximar"
}

/**
 * Prévia da transição de desbloqueio no Estúdio. As portas usam a projeção ortográfica do giro
 * (largura × cos θ); no aparelho o motor desenha com perspectiva real.
 */
internal fun Modifier.unlockPreviewTransform(style: UnlockStyle, progress: () -> Float): Modifier =
    drawWithCache {
        val layerPaint = Paint()
        val shadeColor = Color.Black
        onDrawWithContent {
            val t = progress().coerceIn(0f, 1f)
            if (t <= 0f) {
                drawContent()
                return@onDrawWithContent
            }
            val w = size.width
            val h = size.height
            val a = when (style) {
                UnlockStyle.FADE -> 1f - t
                UnlockStyle.ZOOM -> (1f - t * 1.15f).coerceIn(0f, 1f)
                else -> if (t < 0.8f) 1f else ((1f - t) / 0.2f).coerceIn(0f, 1f)
            }
            if (a <= 0f) return@onDrawWithContent
            layerPaint.alpha = a
            drawIntoCanvas { it.saveLayer(Rect(0f, 0f, w, h), layerPaint) }
            val fold = cos(Math.toRadians((UnlockTransition.MAX_DOOR_ANGLE * t).toDouble())).toFloat().coerceAtLeast(0f)
            val shade = shadeColor.copy(alpha = t * 0.45f)
            when (style) {
                UnlockStyle.FADE -> drawContent()
                UnlockStyle.SLIDE_UP -> translate(top = -h * t) { this@onDrawWithContent.drawContent() }
                UnlockStyle.ZOOM -> scale(1f + 0.28f * t) { this@onDrawWithContent.drawContent() }
                UnlockStyle.DOOR_LEFT -> scale(fold, 1f, pivot = Offset(0f, h / 2f)) {
                    this@onDrawWithContent.drawContent()
                    drawRect(shade)
                }
                UnlockStyle.DOOR_RIGHT -> scale(fold, 1f, pivot = Offset(w, h / 2f)) {
                    this@onDrawWithContent.drawContent()
                    drawRect(shade)
                }
                UnlockStyle.DOORS_SPLIT -> {
                    scale(fold, 1f, pivot = Offset(0f, h / 2f)) {
                        clipRect(right = w / 2f) {
                            this@onDrawWithContent.drawContent()
                            drawRect(shade)
                        }
                    }
                    scale(fold, 1f, pivot = Offset(w, h / 2f)) {
                        clipRect(left = w / 2f) {
                            this@onDrawWithContent.drawContent()
                            drawRect(shade)
                        }
                    }
                }
            }
            drawIntoCanvas { it.restore() }
        }
    }

@Composable
internal fun UnlockStyleSection(
    project: Project,
    onCommit: (Project) -> Unit,
    onTest: () -> Unit
) {
    StudioSection(
        title = "Ao desbloquear",
        summary = unlockStyleLabel(project.unlockStyle),
        initiallyExpanded = false
    ) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            UnlockStyle.entries.forEach { style ->
                val sel = project.unlockStyle == style
                FilterChip(
                    selected = sel,
                    onClick = {
                        onCommit(project.copy(unlockStyle = style))
                        onTest()
                    },
                    label = { Text(unlockStyleLabel(style), fontSize = 11.sp) },
                    colors = prismFilterChipColors(),
                    border = prismFilterChipBorder(sel)
                )
            }
        }
        Text(
            "A tela de bloqueio inteira (fundo e camadas) sai como uma porta abrindo para a tela inicial. " +
                "Para o efeito de porta de verdade, coloque a imagem da porta como camada só da tela de bloqueio.",
            color = PrismColors.MutedZinc,
            fontSize = 10.sp
        )
        OutlinedButton(onClick = onTest, border = androidx.compose.foundation.BorderStroke(1.dp, PrismColors.GlassBorder)) {
            Text("Ver de novo", color = PrismColors.PureWhite, fontSize = 12.sp)
        }
    }
}
