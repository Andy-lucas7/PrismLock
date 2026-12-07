package com.example.prismlock.engine

import kotlin.math.ceil

/**
 * Geometria pura do componente "Sinal" (barras de nível: Wi-Fi, bateria, volume...).
 * Largo (w ≥ h): barras verticais lado a lado, crescendo da esquerda para a direita.
 * Alto (h > w): linhas horizontais empilhadas, crescendo de baixo para cima.
 */
object SignalBars {
    const val MIN_SEGMENTS = 2
    const val MAX_SEGMENTS = 8

    /** Quantas barras acendem para [frac] (0..1): qualquer valor > 0 acende pelo menos uma. */
    fun litCount(frac: Float, segments: Int): Int {
        val n = segments.coerceIn(MIN_SEGMENTS, MAX_SEGMENTS)
        if (frac.isNaN() || frac <= 0f) return 0
        return ceil(frac.coerceAtMost(1f) * n - 1e-4f).toInt().coerceIn(1, n)
    }

    /** Retângulos (left, top, right, bottom) de cada barra, na ordem do mais fraco ao mais forte. */
    fun rects(w: Float, h: Float, segments: Int): List<FloatArray> {
        val n = segments.coerceIn(MIN_SEGMENTS, MAX_SEGMENTS)
        val out = ArrayList<FloatArray>(n)
        if (w >= h) {
            val gap = w * 0.22f / n
            val barW = (w - gap * (n - 1)) / n
            for (i in 0 until n) {
                val barH = h * (i + 1) / n
                val l = i * (barW + gap)
                out.add(floatArrayOf(l, h - barH, l + barW, h))
            }
        } else {
            val gap = h * 0.22f / n
            val barH = (h - gap * (n - 1)) / n
            for (i in 0 until n) {
                val barW = w * (i + 1) / n
                val b = h - i * (barH + gap)
                val l = (w - barW) / 2f
                out.add(floatArrayOf(l, b - barH, l + barW, b))
            }
        }
        return out
    }
}
