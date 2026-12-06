package com.example.prismlock.engine

import android.graphics.Camera
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import com.example.prismlock.model.UnlockStyle
import kotlin.math.roundToInt

/**
 * Transição da tela de bloqueio para a inicial. [t] vai de 0 (fechada) a 1 (aberta).
 * O "painel" é a tela de bloqueio composta; ele gira como porta, sobe ou aproxima,
 * revelando o fundo da tela inicial já desenhado por baixo. Sem alocação por quadro.
 */
class UnlockTransition {
    private val camera = Camera()
    private val matrix = Matrix()
    private val shade = Paint().apply { color = Color.BLACK }
    private val clip = RectF()

    /** Opacidade do painel no instante [t] (some no fim do movimento para não “estalar”). */
    fun panelAlpha(style: UnlockStyle, t: Float): Float = when (style) {
        UnlockStyle.FADE -> 1f - t
        UnlockStyle.ZOOM -> (1f - t * 1.15f).coerceIn(0f, 1f)
        else -> if (t < 0.8f) 1f else ((1f - t) / 0.2f).coerceIn(0f, 1f)
    }

    /**
     * Desenha o painel com [draw] sob a transformação do estilo. Para portas duplas, chama [draw]
     * duas vezes, cada uma recortada numa metade.
     */
    inline fun drawPanel(
        canvas: Canvas,
        style: UnlockStyle,
        t: Float,
        w: Float,
        h: Float,
        crossinline draw: (Canvas) -> Unit
    ) {
        when (style) {
            UnlockStyle.FADE -> draw(canvas)
            UnlockStyle.DOOR_LEFT -> door(canvas, t, w, h, hingeLeft = true, 0f, w, draw)
            UnlockStyle.DOOR_RIGHT -> door(canvas, t, w, h, hingeLeft = false, 0f, w, draw)
            UnlockStyle.DOORS_SPLIT -> {
                door(canvas, t, w, h, hingeLeft = true, 0f, w * 0.5f, draw)
                door(canvas, t, w, h, hingeLeft = false, w * 0.5f, w, draw)
            }
            UnlockStyle.SLIDE_UP -> {
                canvas.save()
                canvas.translate(0f, -h * t)
                draw(canvas)
                canvas.restore()
            }
            UnlockStyle.ZOOM -> {
                val s = 1f + 0.28f * t
                canvas.save()
                canvas.scale(s, s, w * 0.5f, h * 0.5f)
                draw(canvas)
                canvas.restore()
            }
        }
    }

    inline fun door(
        canvas: Canvas,
        t: Float,
        w: Float,
        h: Float,
        hingeLeft: Boolean,
        clipLeft: Float,
        clipRight: Float,
        crossinline draw: (Canvas) -> Unit
    ) {
        val angle = (if (hingeLeft) -1f else 1f) * MAX_DOOR_ANGLE * t
        val hingeX = if (hingeLeft) clipLeft else clipRight
        canvas.save()
        canvas.concat(doorMatrix(angle, hingeX, h * 0.5f, w))
        canvas.clipRect(clipLeft, 0f, clipRight, h)
        draw(canvas)
        drawShade(canvas, t, clipLeft, clipRight, h)
        canvas.restore()
    }

    fun doorMatrix(angle: Float, hingeX: Float, centerY: Float, w: Float): Matrix {
        camera.save()
        // Distância da câmera proporcional à largura: perspectiva parecida em qualquer tela.
        camera.setLocation(0f, 0f, -w / 72f)
        camera.rotateY(angle)
        camera.getMatrix(matrix)
        camera.restore()
        matrix.preTranslate(-hingeX, -centerY)
        matrix.postTranslate(hingeX, centerY)
        return matrix
    }

    fun drawShade(canvas: Canvas, t: Float, left: Float, right: Float, h: Float) {
        val a = (t * 0.45f * 255f).roundToInt().coerceIn(0, 255)
        if (a == 0) return
        shade.alpha = a
        clip.set(left, 0f, right, h)
        canvas.drawRect(clip, shade)
    }

    companion object {
        const val MAX_DOOR_ANGLE = 100f

        fun durationMs(style: UnlockStyle): Long = when (style) {
            UnlockStyle.FADE -> 260L
            UnlockStyle.ZOOM -> 340L
            else -> 520L
        }
    }
}
