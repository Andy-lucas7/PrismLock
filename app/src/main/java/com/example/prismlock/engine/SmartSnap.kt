package com.example.prismlock.engine

import kotlin.math.abs

/**
 * Alinhamento inteligente ao arrastar (estilo Canva): bordas e centros do item são atraídos
 * pelas bordas/centros dos outros itens e do quadro, com histerese para soltar sem tranco.
 * Coordenadas no quadro base; listas montadas no início do arraste, sem alocação por quadro.
 */
object SmartSnap {

    /** Linha-guia num eixo: [pos] no eixo, [from]..[to] é a extensão do item-alvo no outro eixo. */
    class Guide(val pos: Float, val from: Float, val to: Float, val canvas: Boolean)

    class Hit {
        var guide: Guide? = null
        var delta: Float = 0f
        fun clear() { guide = null; delta = 0f }
    }

    const val STICKY_FACTOR = 1.6f

    fun guidesFor(
        boxes: List<FloatArray>,
        canvasW: Float,
        canvasH: Float,
        margin: Float,
        vertical: Boolean
    ): List<Guide> {
        val out = ArrayList<Guide>(boxes.size * 3 + 3)
        for (b in boxes) {
            // b = [left, top, right, bottom]
            if (vertical) {
                out.add(Guide(b[0], b[1], b[3], false))
                out.add(Guide((b[0] + b[2]) * 0.5f, b[1], b[3], false))
                out.add(Guide(b[2], b[1], b[3], false))
            } else {
                out.add(Guide(b[1], b[0], b[2], false))
                out.add(Guide((b[1] + b[3]) * 0.5f, b[0], b[2], false))
                out.add(Guide(b[3], b[0], b[2], false))
            }
        }
        val extent = if (vertical) canvasW else canvasH
        val cross = if (vertical) canvasH else canvasW
        out.add(Guide(extent * 0.5f, 0f, cross, true))
        out.add(Guide(margin, 0f, cross, true))
        out.add(Guide(extent - margin, 0f, cross, true))
        return out
    }

    /**
     * Procura a guia mais próxima de uma das 3 referências do item (início, centro, fim).
     * A guia atual ([sticky]) tem raio maior, para o item não "pular" entre guias vizinhas.
     */
    fun snap(start: Float, size: Float, guides: List<Guide>, threshold: Float, sticky: Guide?, out: Hit) {
        out.clear()
        var best = Float.MAX_VALUE
        val center = start + size * 0.5f
        val end = start + size
        for (i in guides.indices) {
            val g = guides[i]
            val limit = if (g === sticky) threshold * STICKY_FACTOR else threshold
            var d = g.pos - start
            if (abs(d) <= limit && abs(d) < best) { best = abs(d); out.guide = g; out.delta = d }
            d = g.pos - center
            if (abs(d) <= limit && abs(d) < best) { best = abs(d); out.guide = g; out.delta = d }
            d = g.pos - end
            if (abs(d) <= limit && abs(d) < best) { best = abs(d); out.guide = g; out.delta = d }
        }
    }
}
