package com.example.prismlock.engine

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Alongamento vetorial por haste, estilo relógios de tela de bloqueio (Samsung/Apple/Xiaomi).
 *
 * Porte 1:1 de `PrismView/crates/prism-core/src/vstem.rs` (mesma matemática nos dois apps; mudar
 * um lado exige mudar o outro). Kotlin puro, sem Android: o adaptador em [StemStretch] achata o
 * glifo em polilinhas e a bancada de testes (`StemLabTest`) roda o mesmo código na JVM.
 *
 * 1. Mapa vertical F(y) por glifo que só estica linhas de varredura feitas de hastes estreitas e
 *    quase verticais; a linha estica tanto quanto o trecho menos esticável dela.
 * 2. Âncoras tipográficas tocadas pelo glifo: todos chegam à mesma altura (s · linha).
 * 3. Compensação de espessura ao longo da normal onde sobra inclinação (barras e diagonais não
 *    engrossam) + restauração do ângulo dos terminais.
 * 4. Pontos são transladados rigidamente; glifos só de pontos (":") acompanham o centro.
 *
 * Coordenadas: unidades da fonte, eixo y PARA CIMA.
 */
object VStem {

    /** Contorno fechado como polilinha (último ponto ≠ primeiro). */
    class Contour(val xs: FloatArray, val ys: FloatArray) {
        val size: Int get() = xs.size
    }

    /** Linhas de referência (inclui a baseline 0), haste típica e inclinação das hastes (dx/dy). */
    class FontLines(val upem: Float, val stroke: Float, val lines: FloatArray, val slant: Float = 0f)

    class Params(
        val weightFloor: Float = 0.10f,
        val maxBoost: Float = 60f,
        val compensation: Float = 1f,
        /** Suavização do mapa em traços (raio); negativo = automático pelo peso da fonte. */
        val smooth: Float = -1f
    )

    class Warp(private val nodes: FloatArray, private val f: FloatArray, private val slope: FloatArray) {
        private fun cell(y: Float): Int {
            var lo = 0
            var hi = nodes.size - 1
            while (lo < hi) {
                val mid = (lo + hi + 1) ushr 1
                if (nodes[mid] <= y) lo = mid else hi = mid - 1
            }
            return lo.coerceAtMost(slope.size - 1)
        }

        fun map(y: Float): Float {
            val last = nodes.size - 1
            if (y <= nodes[0]) return f[0] + (y - nodes[0])
            if (y >= nodes[last]) return f[last] + (y - nodes[last])
            val i = cell(y)
            // Hermite monotônica (tangentes por média harmônica): F passa pelos mesmos nós, mas
            // F' fica contínua, sem quinas onde o alongamento muda de uma célula para a outra.
            val h = nodes[i + 1] - nodes[i]
            if (h <= 1e-6f) return f[i]
            val t = (y - nodes[i]) / h
            val d0 = tangent(i)
            val d1 = tangent(i + 1)
            val t2 = t * t
            val t3 = t2 * t
            return (2f * t3 - 3f * t2 + 1f) * f[i] + (t3 - 2f * t2 + t) * h * d0 +
                (-2f * t3 + 3f * t2) * f[i + 1] + (t3 - t2) * h * d1
        }

        private fun tangent(k: Int): Float {
            val a = if (k > 0) slope[k - 1] else slope[0]
            val b = if (k < slope.size) slope[k] else slope[slope.size - 1]
            return if (a <= 0f || b <= 0f) 0f else 2f * a * b / (a + b)
        }

        companion object {
            val IDENTITY = Warp(floatArrayOf(0f, 1f), floatArrayOf(0f, 1f), floatArrayOf(1f))
        }
    }

    /**
     * Mede as linhas de referência a partir das caixas de alguns glifos (y para cima):
     * [tops] = topo de 'x','z','H','E','1','7','d','l','k'; [bottoms] = base de 'p','q','g'.
     */
    fun measureLines(upem: Float, tops: List<Float>, bottoms: List<Float>, stroke: Float, slant: Float = 0f): FontLines {
        val raw = ArrayList<Float>()
        raw += 0f
        tops.filter { it > upem * 0.2f }.forEach { raw += it }
        bottoms.filter { it < -upem * 0.06f }.forEach { raw += it }
        raw.sort()
        val tol = upem * 0.025f
        val lines = ArrayList<Float>()
        val group = ArrayList<Float>()
        for (v in raw) {
            if (group.isNotEmpty() && abs(v - group[0]) > tol) {
                lines += group.sum() / group.size
                group.clear()
            }
            group += v
        }
        if (group.isNotEmpty()) lines += group.sum() / group.size
        val bi = lines.indexOfFirst { abs(it) <= tol }
        if (bi >= 0) lines[bi] = 0f else {
            lines += 0f
            lines.sort()
        }
        val st = if (stroke > upem * 0.01f && stroke < upem * 0.5f) stroke else upem * 0.09f
        return FontLines(upem, st, lines.toFloatArray(), if (abs(slant) < 0.7f) slant else 0f)
    }

    /** Menor corrida de tinta na altura [y] (para medir a haste no 'l'/'I'). */
    fun minRunAt(contours: List<Contour>, y: Float, minLen: Float): Float? {
        val ivs = scanIntervals(contours, y)
        var best: Float? = null
        for (iv in ivs) {
            val l = iv.x1 - iv.x0
            if (l > minLen) best = best?.let { min(it, l) } ?: l
        }
        return best
    }

    // ───────────────────────── Varredura ─────────────────────────

    private class Interval(val x0: Float, val x1: Float, val s0: Float, val s1: Float)

    private class Edges(val x0: FloatArray, val y0: FloatArray, val y1: FloatArray, val inv: FloatArray, val dir: IntArray) {
        val size: Int get() = x0.size
    }

    private fun buildEdges(contours: List<Contour>): Edges {
        var count = 0
        for (c in contours) count += c.size
        val x0 = FloatArray(count); val y0 = FloatArray(count); val y1 = FloatArray(count)
        val inv = FloatArray(count); val dir = IntArray(count)
        var k = 0
        for (c in contours) {
            val n = c.size
            for (i in 0 until n) {
                val ax = c.xs[i]; val ay = c.ys[i]
                val bx = c.xs[(i + 1) % n]; val by = c.ys[(i + 1) % n]
                if (abs(ay - by) < 1e-6f) continue
                if (ay < by) {
                    x0[k] = ax; y0[k] = ay; y1[k] = by; inv[k] = (bx - ax) / (by - ay); dir[k] = 1
                } else {
                    x0[k] = bx; y0[k] = by; y1[k] = ay; inv[k] = (ax - bx) / (ay - by); dir[k] = -1
                }
                k++
            }
        }
        return Edges(x0.copyOf(k), y0.copyOf(k), y1.copyOf(k), inv.copyOf(k), dir.copyOf(k))
    }

    private fun scanEdges(e: Edges, y: Float, slant: Float): List<Interval> {
        val xs = ArrayList<FloatArray>()
        for (i in 0 until e.size) {
            if (y >= e.y0[i] && y < e.y1[i]) {
                xs += floatArrayOf(e.x0[i] + (y - e.y0[i]) * e.inv[i], e.dir[i].toFloat(), abs(e.inv[i] - slant))
            }
        }
        xs.sortBy { it[0] }
        val out = ArrayList<Interval>()
        var wind = 0
        var startX = 0f
        var startS = 0f
        var open = false
        for (h in xs) {
            val before = wind
            wind += h[1].toInt()
            if (before == 0 && wind != 0) {
                startX = h[0]; startS = h[2]; open = true
            } else if (before != 0 && wind == 0 && open) {
                if (h[0] - startX > 1e-4f) out += Interval(startX, h[0], startS, h[2])
                open = false
            }
        }
        return out
    }

    private fun scanIntervals(contours: List<Contour>, y: Float): List<Interval> =
        scanEdges(buildEdges(contours), y, 0f)

    private fun smoothstep(a: Float, b: Float, x: Float): Float {
        val t = ((x - a) / (b - a)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    // ───────────────────────── Mapa vertical ─────────────────────────

    private fun bbox(c: Contour): FloatArray {
        var x0 = Float.MAX_VALUE; var y0 = Float.MAX_VALUE; var x1 = -Float.MAX_VALUE; var y1 = -Float.MAX_VALUE
        for (i in 0 until c.size) {
            x0 = min(x0, c.xs[i]); x1 = max(x1, c.xs[i]); y0 = min(y0, c.ys[i]); y1 = max(y1, c.ys[i])
        }
        return floatArrayOf(x0, y0, x1, y1)
    }

    private fun signedArea(c: Contour): Float {
        val n = c.size
        var a = 0f
        for (i in 0 until n) {
            val j = (i + 1) % n
            a += c.xs[i] * c.ys[j] - c.xs[j] * c.ys[i]
        }
        return a * 0.5f
    }

    private fun outerSign(contours: List<Contour>): Float {
        var best = 0f
        var sgn = 1f
        for (c in contours) {
            val a = signedArea(c)
            if (abs(a) > best) { best = abs(a); sgn = if (a < 0f) -1f else 1f }
        }
        return sgn
    }

    private fun isRigid(c: Contour, all: List<Contour>, stroke: Float, outerSign: Float, capH: Float): Boolean {
        val area = signedArea(c)
        if ((if (area < 0f) -1f else 1f) != outerSign) return false
        val b = bbox(c)
        val w = b[2] - b[0]
        val h = b[3] - b[1]
        // Ponto/pontuação fica bem abaixo da altura do corpo; um "1" pesado e largo não.
        if (h > 0.45f * capH) return false
        if (w <= stroke * 2.1f && h <= stroke * 2.1f) return true
        val aspect = max(w, h) / max(min(w, h), 1e-3f)
        val fill = abs(area) / max(w * h, 1e-3f)
        if (aspect > 1.5f || fill < 0.62f) return false
        // Disco/quadrado de verdade é convexo; "2", "3", "5" de peso pesado (sem miolo) também
        // ficam compactos e cheios, mas têm reentrâncias e precisam esticar.
        if (abs(area) < 0.93f * hullArea(c)) return false
        return all.none { o ->
            if (o === c) false else {
                val ob = bbox(o)
                ob[0] >= b[0] && ob[2] <= b[2] && ob[1] >= b[1] && ob[3] <= b[3]
            }
        }
    }

    private fun capHeight(lines: FontLines): Float {
        var m = 0f
        for (y in lines.lines) m = max(m, y)
        return if (m > 0f) m else lines.upem * 0.7f
    }

    /** Área do fecho convexo (cadeia monotônica). */
    private fun hullArea(c: Contour): Float {
        val idx = (0 until c.size).sortedWith(compareBy<Int>({ c.xs[it] }, { c.ys[it] }))
        if (idx.size < 3) return 0f
        fun cross(o: Int, a: Int, b: Int) = (c.xs[a] - c.xs[o]) * (c.ys[b] - c.ys[o]) - (c.ys[a] - c.ys[o]) * (c.xs[b] - c.xs[o])
        val h = IntArray(2 * idx.size)
        var k = 0
        for (i in idx) {
            while (k >= 2 && cross(h[k - 2], h[k - 1], i) <= 0f) k--
            h[k++] = i
        }
        val lower = k + 1
        for (j in idx.size - 2 downTo 0) {
            val i = idx[j]
            while (k >= lower && cross(h[k - 2], h[k - 1], i) <= 0f) k--
            h[k++] = i
        }
        var a = 0f
        for (q in 0 until k - 1) {
            val i = h[q]; val j = h[q + 1]
            a += c.xs[i] * c.ys[j] - c.xs[j] * c.ys[i]
        }
        return abs(a) * 0.5f
    }

    fun analyze(contours: List<Contour>, lines: FontLines, stretch: Float, params: Params, glyph: Char = ' '): Warp {
        val s = max(stretch, 1f)
        if (s <= 1.0005f || contours.isEmpty() || lines.lines.size < 2) return Warp.IDENTITY
        val os = outerSign(contours)
        val body = contours.filter { !isRigid(it, contours, lines.stroke, os, capHeight(lines)) }
        val edges = buildEdges(body)
        var ymin = Float.MAX_VALUE
        var ymax = -Float.MAX_VALUE
        for (c in body) for (y in c.ys) { ymin = min(ymin, y); ymax = max(ymax, y) }
        val haveBody = ymin <= ymax
        val stroke = max(lines.stroke, 1f)
        val dy = max(stroke / 8f, max(lines.upem / 2048f, 0.25f))

        var anchors = glyphAnchors(body, lines, ymin, ymax)
        var split: Float? = null
        if (anchors.size < 2) return Warp.IDENTITY
        // Âncora interna só vale se os dois lados têm haste para esticar; um trecho só de barra
        // (o traço do 7 entre altura-x e topo) seria obrigado a esticar inteiro junto.
        if (haveBody) {
            fun hasStem(a0: Float, a1: Float): Boolean {
                var y = a0 + dy * 0.5f
                var acc = 0f
                while (y < a1) {
                    val w = rowWeight(edges, y, ymin, ymax, stroke, lines.slant)
                    if (w > 0f) acc += w * dy
                    y += dy
                }
                return acc >= 0.15f * (a1 - a0)
            }
            var changed = true
            while (changed && anchors.size > 2) {
                changed = false
                for (i in 1 until anchors.size - 1) {
                    if (!hasStem(anchors[i - 1], anchors[i]) || !hasStem(anchors[i], anchors[i + 1])) {
                        if (anchors[i] == 0f) continue
                        anchors = anchors.filterIndexed { k, _ -> k != i }.toFloatArray()
                        changed = true
                        break
                    }
                }
            }
            // Equilíbrio entre bojo e perna (6, 9, 5): sem isso o bojo, que tem os dois lados
            // verticais, leva quase todo o alongamento e a perna/haste fica curta. Uma âncora no meio
            // do glifo faz cada metade crescer na mesma proporção, como as duas voltas do 8.
            val h = ymax - ymin
            val mid = (ymin + ymax) * 0.5f
            // Algarismos de estilo antigo (descem da baseline) têm outra estrutura: ficam com o equilíbrio simples.
            split = if (ymin < -lines.upem * 0.04f) null else structuralSplit(glyph, body, os, ymin, ymax, stroke)?.takeIf { y ->
                y > ymin + h * 0.15f && y < ymax - h * 0.15f && anchors.none { abs(it - y) < stroke * 0.5f }
            }
            if (split == null && h > lines.upem * 0.3f && anchors.none { abs(it - mid) < h * 0.2f }) {
                val i = anchors.indexOfFirst { it > mid }
                if (i > 0 && hasStem(anchors[i - 1], mid) && hasStem(mid, anchors[i])) {
                    anchors = (anchors.toList() + mid).sorted().toFloatArray()
                }
            }
        }
        // Alvo de cada âncora: proporcional (s·y), exceto a divisão estrutural do algarismo, que vai
        // para a mesma proporção que tem no desenho da fonte, sem comprimir lado nenhum.
        split?.let { y -> anchors = (anchors.toList() + y).sorted().toFloatArray() }
        val tgt = FloatArray(anchors.size) { s * anchors[it] }
        split?.let { y ->
            val i = anchors.indexOfFirst { it == y }
            val lo = anchors[i - 1]; val hi = anchors[i + 1]
            val g = 1f
            // Cada lado só recebe o que as hastes dele aguentam: perna curta e curva (9 pesado) ou
            // braço do 6 não podem levar metade da altura, senão a curva vira bolha/V.
            fun content(a: Float, b: Float): Float {
                var acc = 0f
                var yy = a + dy * 0.5f
                while (yy < b) {
                    val w = rowWeight(edges, yy, ymin, ymax, stroke, lines.slant)
                    if (w > 0f) acc += w * dy
                    yy += dy
                }
                return acc
            }
            val cap = SPLIT_CAP * (s - 1f)
            val cLo = content(lo, y)
            val cHi = content(y, hi)
            val loMax = s * lo + (y - lo) + cLo * cap
            val hiMin = s * hi - (hi - y) - cHi * cap
            // Alvo: a proporção que a própria fonte desenhou (Bebas, Inter e Outfit dividem bojo/perna
            // em alturas diferentes); a âncora só impede que um lado roube o alongamento do outro.
            val want = s * y
            // Sem folga para os dois: a parte frágil (perna curva do 9, braço do 6) leva o máximo que
            // aguenta e o resto vai para a parte com paredes retas.
            val t = if (hiMin <= loMax) want.coerceIn(hiMin, loMax) else if (cLo < cHi) loMax else hiMin
            tgt[i] = t.coerceIn(s * lo + (y - lo) * g, s * hi - (hi - y) * g)
        }
        val nodes = ArrayList<Float>()
        val cellW = ArrayList<Float>()
        val segN = IntArray(anchors.size - 1)
        for (si in 0 until anchors.size - 1) {
            val a0 = anchors[si]; val a1 = anchors[si + 1]
            val n = max(ceil((a1 - a0) / dy).toInt(), 1)
            segN[si] = n
            val c = (a1 - a0) / n
            if (nodes.isEmpty()) nodes += a0
            for (k in 0 until n) {
                val ys = a0 + c * k
                val w = if (haveBody) {
                    var acc = 0f
                    var cnt = 0
                    for (off in OFFS) {
                        val r = rowWeight(edges, ys + c * off, ymin, ymax, stroke, lines.slant)
                        if (r >= 0f) { acc += r; cnt++ }
                    }
                    if (cnt > 0) acc / cnt else OUTSIDE
                } else 1f
                cellW += w
                nodes += ys + c
            }
        }
        // Faixa vazia (fora do glifo) entre âncoras: se o segmento tem hastes, ela não estica
        // (senão rouba alongamento e o glifo não alcança a linha); se não tem, é ela que estica,
        // para a sobra de curva além da linha (overshoot) não virar bico.
        run {
            var base = 0
            for ((si, n) in segN.withIndex()) {
                var maxW = 0f
                var empty = 0
                for (j in 0 until n) { val v = cellW[base + j]; if (v < 0f) empty++ else maxW = max(maxW, v) }
                if (empty > 0) {
                    // Abaixo da baseline (algarismos de estilo antigo que descem) a faixa vazia divide
                    // o alongamento, senão o bojo que desce vira bico. Só a sobra de curva (overshoot)
                    // ocupa pouco do trecho; um algarismo baixo inteiro ("2" na altura-x) estica ele mesmo.
                    val overshoot = maxW < 0.5f && empty * 2 > n
                    val fill = if (anchors[si + 1] <= 0f || overshoot) 1f else 0f
                    for (j in 0 until n) if (cellW[base + j] < 0f) cellW[base + j] = fill
                }
                base += n
            }
        }
        val smoothStrokes = if (params.smooth >= 0f) params.smooth else autoSmooth(stroke / lines.upem)
        smoothSegments(cellW, segN, (smoothStrokes * stroke / dy).roundToInt())
        val f = FloatArray(nodes.size)
        val slope = FloatArray(cellW.size) { 1f }
        f[0] = tgt[0]
        var idx = 0
        for (si in 0 until anchors.size - 1) {
            val a0 = anchors[si]; val a1 = anchors[si + 1]
            val n = segN[si]
            val c = (a1 - a0) / n
            // Piso adaptativo: com hastes curtas o K cresce e o piso faria barras, cinturas e arcos
            // esticarem junto (K·piso); o piso é reduzido até K·piso ≤ MAX_FLOOR_STRETCH.
            var maxW = 0f
            for (j in 0 until n) maxW = max(maxW, cellW[idx + j])
            // O piso é relativo à parte mais esticável do trecho: num "7" só de diagonal e barra,
            // a diagonal (peso baixo, mas o maior) leva o alongamento e a barra não engrossa.
            var floor = if (maxW < 0.02f) params.weightFloor else min(params.weightFloor, 0.3f * maxW)
            var k = 0f
            for (iter in 0 until 4) {
                var sumW = 0f
                for (j in 0 until n) sumW += max(cellW[idx + j], floor) * c
                k = if (sumW > 1e-4f) min(((tgt[si + 1] - tgt[si]) - (a1 - a0)) / sumW, params.maxBoost) else 0f
                if (maxW < 0.02f || k * floor <= MAX_FLOOR_STRETCH * 1.001f) break
                floor = MAX_FLOOR_STRETCH / k
            }
            for (j in 0 until n) {
                val sl = 1f + k * max(cellW[idx + j], floor)
                slope[idx + j] = sl
                f[idx + j + 1] = f[idx + j] + sl * c
            }
            val want = tgt[si + 1]
            val got = f[idx + n]
            if (abs(want - got) > 1e-3f) {
                val fix = (want - f[idx]) / max(got - f[idx], 1e-6f)
                for (j in 0 until n) {
                    slope[idx + j] *= fix
                    f[idx + j + 1] = f[idx + j] + slope[idx + j] * c
                }
            }
            idx += n
        }
        return Warp(nodes.toFloatArray(), f, slope)
    }

    /** Fontes pesadas têm curvas altas: sem suavizar, a troca brusca de alongamento entre linhas
     *  vira quina/dobra em bojos, cinturas e diagonais. Fontes leves dispensam. */
    private fun autoSmooth(@Suppress("UNUSED_PARAMETER") weight: Float): Float = 0f

    /** Média móvel dupla (±r células) dentro de cada segmento entre âncoras. */
    private fun smoothSegments(w: ArrayList<Float>, segN: IntArray, r: Int) {
        if (r <= 0) return
        var base = 0
        for (n in segN) {
            if (n > 2) {
                var cur = FloatArray(n) { w[base + it] }
                repeat(2) {
                    val nx = FloatArray(n)
                    for (j in 0 until n) {
                        var acc = 0f
                        var cnt = 0
                        for (q in max(0, j - r)..min(n - 1, j + r)) { acc += cur[q]; cnt++ }
                        nx[j] = acc / cnt
                    }
                    cur = nx
                }
                for (j in 0 until n) w[base + j] = cur[j]
            }
            base += n
        }
    }

    private const val VERT_M0 = 0.3f
    private const val OUTSIDE = -1f
    private const val SPLIT_CAP = 5f
    private val OFFS = floatArrayOf(0.2f, 0.5f, 0.8f)
    private const val MAX_FLOOR_STRETCH = 0.08f

    /**
     * Onde o algarismo muda de parte, na vertical: meio da barra do 4, borda do miolo do 6/9,
     * topo do bojo do 5 e fim do gancho do 2. null para os demais (0, 1, 3, 7, 8 e letras).
     */
    private fun structuralSplit(ch: Char, body: List<Contour>, os: Float, ymin: Float, ymax: Float, stroke: Float): Float? {
        val h = ymax - ymin
        val steps = 240
        val dy = h / steps
        var xmin = Float.MAX_VALUE
        var xmax = -Float.MAX_VALUE
        for (c in body) for (x in c.xs) { xmin = min(xmin, x); xmax = max(xmax, x) }
        val xc = (xmin + xmax) * 0.5f
        fun row(k: Int) = scanIntervals(body, ymin + dy * k)
        when (ch) {
            '6', '9' -> {
                val hole = body.filter { (if (signedArea(it) < 0f) -1f else 1f) != os }.maxByOrNull { abs(signedArea(it)) } ?: return null
                val b = bbox(hole)
                // Abaixo/acima da casca do bojo inteira: a curva de baixo do bojo não pode ficar no trecho
                // que mais estica, senão vira um V.
                return if ((b[1] + b[3]) * 0.5f > (ymin + ymax) * 0.5f) b[1] - stroke * 1.05f else b[3] + stroke * 1.05f
            }
            '4' -> {
                var best = 0f
                val longest = FloatArray(steps + 1)
                for (k in (steps * 0.08f).toInt()..(steps * 0.65f).toInt()) {
                    longest[k] = row(k).maxOfOrNull { it.x1 - it.x0 } ?: 0f
                    best = max(best, longest[k])
                }
                if (best <= 0f) return null
                var acc = 0f
                var n = 0
                for (k in (steps * 0.08f).toInt()..(steps * 0.65f).toInt()) if (longest[k] >= best * 0.92f) { acc += ymin + dy * k; n++ }
                return if (n > 0) acc / n else null
            }
            '5' -> {
                var state = 0
                for (k in steps - 1 downTo 1) {
                    val r = row(k).maxOfOrNull { it.x1 } ?: continue
                    when (state) {
                        0 -> if (r < xc) state = 1
                        1 -> if (r > xc) return ymin + dy * k + stroke * 0.25f
                    }
                }
                return null
            }
            '2' -> {
                // Começo da diagonal: abaixo do ponto mais largo do gancho, onde a borda direita já
                // recuou quase um traço.
                var kMax = -1
                var xrMax = -Float.MAX_VALUE
                for (k in (steps * 0.35f).toInt() until steps) {
                    val r = row(k).maxOfOrNull { it.x1 } ?: continue
                    if (r > xrMax) { xrMax = r; kMax = k }
                }
                if (kMax < 0) return null
                for (k in kMax downTo 1) {
                    val r = row(k).maxOfOrNull { it.x1 } ?: continue
                    if (r < xrMax - stroke * 0.75f) return ymin + dy * k
                }
                return null
            }
        }
        return null
    }

    /** Linhas que o glifo toca: baseline, as fora da faixa vertical dele e as internas onde algum
     *  contorno tem extremo vertical. Uma linha que só atravessa o glifo partiria o mapa. */
    private fun glyphAnchors(body: List<Contour>, lines: FontLines, ymin: Float, ymax: Float): FloatArray {
        if (ymin > ymax) return lines.lines
        val tol = lines.upem * 0.012f
        val edge = lines.upem * 0.04f
        val extremes = ArrayList<Float>()
        for (c in body) {
            val n = c.size
            if (n < 3) continue
            for (i in 0 until n) {
                val y = c.ys[i]
                var a = (i + n - 1) % n
                while (a != i && abs(c.ys[a] - y) < 1e-3f) a = (a + n - 1) % n
                var b = (i + 1) % n
                while (b != i && abs(c.ys[b] - y) < 1e-3f) b = (b + 1) % n
                val ya = c.ys[a]; val yb = c.ys[b]
                if (((ya < y && yb < y) || (ya > y && yb > y)) && isFlatExtreme(c, i, lines.stroke * 0.3f)) extremes += y
            }
        }
        return lines.lines.filter { l ->
            l == 0f || l <= ymin + edge || l >= ymax - edge || extremes.any { abs(it - l) <= tol }
        }.toFloatArray()
    }

    /** Extremo com tangente quase horizontal (ombro do "n", topo de um arco), não uma ponta
     *  aguda (bico da bandeira do "1"), que por acaso cairia na altura-x. */
    private fun isFlatExtreme(c: Contour, i: Int, reach: Float): Boolean {
        val d = FloatArray(2)
        for (fwd in booleanArrayOf(true, false)) {
            walkDir(c.xs, c.ys, i, fwd, reach, d)
            if (abs(d[1]) > 0.45f) return false
        }
        return true
    }

    private fun rowWeight(edges: Edges, y: Float, ymin: Float, ymax: Float, stroke: Float, slant: Float): Float {
        if (y < ymin || y > ymax) return OUTSIDE
        val ivs = scanEdges(edges, y, slant)
        if (ivs.isEmpty()) return 1f
        var num = 0f
        var den = 0f
        var least = 1f
        for (iv in ivs) {
            val l = iv.x1 - iv.x0
            val widthF = 1f - smoothstep(1.35f * stroke, 2.3f * stroke, l)
            val m = max(iv.s0, iv.s1) / VERT_M0
            val vertF = 1f / (1f + m * m * m * m)
            val w = widthF * vertF
            num += l * w
            den += l
            least = min(least, w)
        }
        val avg = num / max(den, 1e-6f)
        return 0.8f * least + 0.2f * avg
    }

    // ───────────────────────── Aplicação ─────────────────────────

    fun stretchGlyph(contours: List<Contour>, lines: FontLines, stretch: Float, params: Params = Params(), glyph: Char = ' '): List<Contour> {
        if (stretch <= 1.0005f) return contours
        val warp = analyze(contours, lines, stretch, params, glyph)
        stretchDots(contours, warp, lines, stretch)?.let { return it }
        // O mapa vertical não é linear: arestas longas (cordas das curvas achatadas) virariam
        // facetas/quinas onde o alongamento muda rápido, então são subdivididas antes.
        val step = max(lines.stroke * 0.08f, lines.upem * 0.004f)
        return warpGlyph(contours.map { densify(it, step, lines.upem * 0.12f) }, warp, lines, params)
    }

    /** Só as cordas curtas (curvas achatadas); retas longas de verdade continuam retas. */
    private fun densify(c: Contour, step: Float, maxChord: Float): Contour {
        val n = c.size
        if (n < 3) return c
        val xs = ArrayList<Float>(n * 2)
        val ys = ArrayList<Float>(n * 2)
        for (i in 0 until n) {
            val j = (i + 1) % n
            val x0 = c.xs[i]; val y0 = c.ys[i]
            val len = sqrt((c.xs[j] - x0) * (c.xs[j] - x0) + (c.ys[j] - y0) * (c.ys[j] - y0))
            val k = if (len > maxChord) 1 else ceil(abs(c.ys[j] - y0) / step).toInt().coerceIn(1, 64)
            for (q in 0 until k) {
                val t = q.toFloat() / k
                xs += x0 + (c.xs[j] - x0) * t
                ys += y0 + (c.ys[j] - y0) * t
            }
        }
        return if (xs.size == n) c else Contour(xs.toFloatArray(), ys.toFloatArray())
    }

    private fun stretchDots(contours: List<Contour>, warp: Warp, lines: FontLines, stretch: Float): List<Contour>? {
        if (contours.size < 2) return null
        val os = outerSign(contours)
        if (!contours.all { isRigid(it, contours, lines.stroke, os, capHeight(lines)) }) return null
        val centers = contours.map { c -> c.ys.sum() / c.size }
        val mid = centers.sum() / centers.size
        val gap = 1f + (stretch - 1f) * 0.35f
        val newMid = warp.map(mid)
        return contours.mapIndexed { i, c ->
            val d = newMid + (centers[i] - mid) * gap - centers[i]
            Contour(c.xs.copyOf(), FloatArray(c.size) { c.ys[it] + d })
        }
    }

    private class Seg(val ax: Float, val ay: Float, val bx: Float, val by: Float)

    private fun flatEdges(contours: List<Contour>): List<Seg> {
        val v = ArrayList<Seg>()
        for (c in contours) {
            val n = c.size
            for (i in 0 until n) v += Seg(c.xs[i], c.ys[i], c.xs[(i + 1) % n], c.ys[(i + 1) % n])
        }
        return v
    }

    private fun inkAt(edges: List<Seg>, px: Float, py: Float): Boolean {
        var w = 0
        for (e in edges) {
            if ((e.ay <= py) != (e.by <= py)) {
                val x = e.ax + (py - e.ay) * (e.bx - e.ax) / (e.by - e.ay)
                if (x > px) w += if (e.by > e.ay) 1 else -1
            }
        }
        return w != 0
    }

    private fun rayThickness(ox: Float, oy: Float, dx: Float, dy: Float, edges: List<Seg>, eps: Float): Float? {
        val orgX = ox + dx * eps
        val orgY = oy + dy * eps
        val hits = ArrayList<Float>()
        for (e in edges) {
            val ex = e.bx - e.ax
            val ey = e.by - e.ay
            val den = dx * ey - dy * ex
            if (abs(den) < 1e-9f) continue
            val qx = e.ax - orgX
            val qy = e.ay - orgY
            val t = (qx * ey - qy * ex) / den
            val u = (qx * dy - qy * dx) / den
            if (t > 1e-4f && u in 0f..1f) hits += t
        }
        hits.sort()
        val dedup = ArrayList<Float>(hits.size)
        for (h in hits) if (dedup.isEmpty() || abs(h - dedup.last()) >= 1e-3f) dedup += h
        for (k in dedup.indices) {
            val t = dedup[k]
            val next = if (k + 1 < dedup.size) dedup[k + 1] else t + 1f
            val mid = 0.5f * (t + next)
            if (!inkAt(edges, orgX + dx * mid, orgY + dy * mid)) return t + eps
        }
        return null
    }

    /** Normal unitária da aresta a→b apontando para FORA da tinta. */
    private fun outNormal(ax: Float, ay: Float, bx: Float, by: Float, inkLeft: Boolean, out: FloatArray, o: Int) {
        var dx = bx - ax
        var dy = by - ay
        val l = max(sqrt(dx * dx + dy * dy), 1e-6f)
        dx /= l; dy /= l
        if (inkLeft) { out[o] = dy; out[o + 1] = -dx } else { out[o] = -dy; out[o + 1] = dx }
    }

    private fun warpGlyph(contours: List<Contour>, warp: Warp, lines: FontLines, params: Params): List<Contour> {
        val os = outerSign(contours)
        val inkLeft = os > 0f
        val stroke = lines.stroke
        val flat = flatEdges(contours)
        // Pesos muito pesados já têm traço de sobra e miolos apertados: lá a compensação só cria
        // mordidas nas junções (8, 9, 3), então ela some gradualmente.
        val comp = params.compensation * (1f - smoothstep(0.11f, 0.15f, stroke / lines.upem))
        val out = ArrayList<Contour>(contours.size)
        val no = FloatArray(2)
        for (c in contours) {
            val n = c.size
            if (n < 3) continue
            if (isRigid(c, contours, stroke, os, capHeight(lines))) {
                val yc = c.ys.sum() / n
                val d = warp.map(yc) - yc
                out += Contour(c.xs.copyOf(), FloatArray(n) { c.ys[it] + d })
                continue
            }
            val wx = c.xs.copyOf()
            val wy = FloatArray(n) { warp.map(c.ys[it]) }
            val shift = FloatArray(n)
            val internal = BooleanArray(n)
            val nrm = FloatArray(2 * n)
            for (i in 0 until n) {
                val j = (i + 1) % n
                val ax = c.xs[i]; val ay = c.ys[i]; val bx = c.xs[j]; val by = c.ys[j]
                outNormal(wx[i], wy[i], wx[j], wy[j], inkLeft, nrm, 2 * i)
                if (comp <= 0f) continue
                outNormal(ax, ay, bx, by, inkLeft, no, 0)
                val mx = 0.5f * (ax + bx)
                val my = 0.5f * (ay + by)
                if (inkAt(flat, mx + no[0] * stroke * 0.03f, my + no[1] * stroke * 0.03f)) {
                    internal[i] = true
                    continue
                }
                val len = sqrt((bx - ax) * (bx - ax) + (by - ay) * (by - ay))
                val samples = ceil(len / stroke).toInt().coerceIn(1, 12)
                var bestT = Float.MAX_VALUE
                var ox = 0f; var oy = 0f
                var found = false
                for (k in 0 until samples) {
                    val u = (k + 0.5f) / samples
                    val px = ax + (bx - ax) * u
                    val py = ay + (by - ay) * u
                    val t = rayThickness(px, py, -no[0], -no[1], flat, stroke * 0.02f) ?: continue
                    if (!found || t < bestT) { bestT = t; ox = px; oy = py; found = true }
                }
                if (!found) continue
                val t = bestT
                val thin = 1f - smoothstep(1.5f * stroke, 2.3f * stroke, t)
                if (thin <= 0f) continue
                // Só é barra se a tinta se estende ao longo da aresta mais do que a espessura medida
                // (o corte na ponta de um braço curto mede o comprimento do braço).
                val tl = max(len, 1e-6f)
                val tx = (bx - ax) / tl
                val ty = (by - ay) / tl
                val mrx = ox - no[0] * t * 0.5f
                val mry = oy - no[1] * t * 0.5f
                val along = (rayThickness(mrx, mry, tx, ty, flat, 0f) ?: 0f) + (rayThickness(mrx, mry, -tx, -ty, flat, 0f) ?: 0f)
                if (along < 1.2f * t) continue
                val tolLock = lines.upem * 0.008f
                val isFlat = abs(by - ay) <= 0.02f * len && len >= 0.6f * stroke
                if (isFlat && lines.lines.any { abs(it - my) <= tolLock }) continue
                val partnerY = oy - no[1] * t
                val partnerLocked = isFlat && lines.lines.any { abs(it - partnerY) <= tolLock }
                val qx = ox - no[0] * t
                val qy = oy - no[1] * t
                val pox = ox; val poy = warp.map(oy)
                val pqx = qx; val pqy = warp.map(qy)
                val tNew = abs((pox - pqx) * nrm[2 * i] + (poy - pqy) * nrm[2 * i + 1])
                val share = if (partnerLocked) 1f else 0.5f
                shift[i] = (share * (tNew - t) * comp * thin).coerceIn(0f, max(share * (tNew - 0.35f * t), 0f))
            }
            smoothShifts(wx, wy, shift, internal, stroke)
            val px = FloatArray(n)
            val py = FloatArray(n)
            for (i in 0 until n) {
                val e0 = (i + n - 1) % n
                val e1 = i
                val n1x = nrm[2 * e0]; val n1y = nrm[2 * e0 + 1]
                val n2x = nrm[2 * e1]; val n2y = nrm[2 * e1 + 1]
                val a = shift[e0]; val b = shift[e1]
                var dx = 0f; var dy = 0f
                if (a > 1e-5f || b > 1e-5f) {
                    if (internal[e0] && !internal[e1]) {
                        dx = -n2x * b; dy = -n2y * b
                    } else if (internal[e1] && !internal[e0]) {
                        dx = -n1x * a; dy = -n1y * a
                    } else if (!internal[e0] && !internal[e1]) {
                        val det = n1x * n2y - n1y * n2x
                        var miter = false
                        if (abs(det) > 0.35f) {
                            dx = (-a * n2y + b * n1y) / det
                            dy = (-b * n1x + a * n2x) / det
                            val lim = 1.8f * max(a, b) + 1e-3f
                            val l = sqrt(dx * dx + dy * dy)
                            if (l > lim) { dx = dx * lim / l; dy = dy * lim / l }
                            // Em canto côncavo com deslocamentos desiguais a interseção escorrega
                            // para dentro da tinta e morde o contorno: usa a bissetriz.
                            miter = -(dx * n1x + dy * n1y) >= -1e-3f && -(dx * n2x + dy * n2y) >= -1e-3f
                        }
                        if (!miter) {
                            val sx = n1x + n2x
                            val sy = n1y + n2y
                            val sl = max(sqrt(sx * sx + sy * sy), 1e-4f)
                            val k = 0.5f * (a + b)
                            dx = -sx / sl * k; dy = -sy / sl * k
                        }
                    }
                }
                px[i] = wx[i] + dx
                py[i] = wy[i] + dy
            }
            restoreCaps(c, px, py, inkLeft, stroke)
            restoreCaps(c, px, py, inkLeft, stroke)
            out += Contour(px, py)
        }
        return out
    }

    private fun smoothShifts(wx: FloatArray, wy: FloatArray, shift: FloatArray, internal: BooleanArray, stroke: Float) {
        val n = shift.size
        if (n < 4) return
        val len = FloatArray(n) { i ->
            val j = (i + 1) % n
            max(sqrt((wx[j] - wx[i]) * (wx[j] - wx[i]) + (wy[j] - wy[i]) * (wy[j] - wy[i])), 1e-4f)
        }
        val corner = BooleanArray(n) { i ->
            val p = (i + n - 1) % n
            val r = (i + 1) % n
            val ax = wx[i] - wx[p]; val ay = wy[i] - wy[p]
            val bx = wx[r] - wx[i]; val by = wy[r] - wy[i]
            val c = (ax * bx + ay * by) / max(sqrt(ax * ax + ay * ay) * sqrt(bx * bx + by * by), 1e-6f)
            c < 0.82f
        }
        val orig = shift.copyOf()
        val radius = 0.45f * stroke
        for (i in 0 until n) {
            val neighbor = orig[(i + 1) % n] > 0f || orig[(i + n - 1) % n] > 0f
            if (internal[i] || (orig[i] <= 0f && !neighbor)) continue
            var acc = orig[i] * len[i]
            var wsum = len[i]
            var d = 0.5f * len[i]
            var j = i
            while (true) {
                if (corner[(j + 1) % n] || d > radius) break
                j = (j + 1) % n
                if (j == i || internal[j]) break
                val w = len[j] * max(1f - d / radius, 0f)
                acc += orig[j] * w; wsum += w; d += len[j]
            }
            d = 0.5f * len[i]
            j = i
            while (true) {
                if (corner[j] || d > radius) break
                j = (j + n - 1) % n
                if (j == i || internal[j]) break
                val w = len[j] * max(1f - d / radius, 0f)
                acc += orig[j] * w; wsum += w; d += len[j]
            }
            shift[i] = acc / max(wsum, 1e-6f)
        }
    }

    // ───────────────────────── Terminais ─────────────────────────

    private const val CAP_AXIS_TOL = 0.035f

    /** Direção unitária de p[i] até o ponto a [dist] de comprimento ao longo do contorno. */
    private fun walkDir(xs: FloatArray, ys: FloatArray, i: Int, fwd: Boolean, dist: Float, out: FloatArray) {
        val n = xs.size
        var acc = 0f
        var k = i
        val ox = xs[i]; val oy = ys[i]
        repeat(n) {
            val next = if (fwd) (k + 1) % n else (k + n - 1) % n
            val sx = xs[next] - xs[k]; val sy = ys[next] - ys[k]
            val seg = sqrt(sx * sx + sy * sy)
            if (acc + seg >= dist && seg > 1e-9f) {
                val t = (dist - acc) / seg
                unit(xs[k] + sx * t - ox, ys[k] + sy * t - oy, out)
                return
            }
            acc += seg
            k = next
        }
        unit(xs[k] - ox, ys[k] - oy, out)
    }

    private fun unit(x: Float, y: Float, out: FloatArray) {
        val l = sqrt(x * x + y * y)
        if (l < 1e-9f) { out[0] = 0f; out[1] = 0f } else { out[0] = x / l; out[1] = y / l }
    }

    private fun isInkConvex(xs: FloatArray, ys: FloatArray, i: Int, inkLeft: Boolean): Boolean {
        val n = xs.size
        val p = (i + n - 1) % n
        val r = (i + 1) % n
        val c = (xs[i] - xs[p]) * (ys[r] - ys[i]) - (ys[i] - ys[p]) * (xs[r] - xs[i])
        return if (inkLeft) c > 0f else c < 0f
    }

    private class Cap(val i: Int, val j: Int, val axis: Int) // axis: 1 horizontal, 0 vertical, -1 oblíquo

    private fun findCaps(xs: FloatArray, ys: FloatArray, inkLeft: Boolean, stroke: Float): List<Cap> {
        val n = xs.size
        val caps = ArrayList<Cap>()
        if (n < 6 || stroke <= 0f) return caps
        val reach = 0.35f * stroke
        val used = BooleanArray(n)
        val si = FloatArray(2)
        val sj = FloatArray(2)
        val c = FloatArray(2)
        for (i in 0 until n) {
            val j = (i + 1) % n
            if (used[i] || used[j]) continue
            val dx = xs[j] - xs[i]; val dy = ys[j] - ys[i]
            val len = sqrt(dx * dx + dy * dy)
            if (len < 0.3f * stroke || len > 2.2f * stroke) continue
            if (!isInkConvex(xs, ys, i, inkLeft) || !isInkConvex(xs, ys, j, inkLeft)) continue
            unit(dx, dy, c)
            walkDir(xs, ys, i, false, reach, si)
            walkDir(xs, ys, j, true, reach, sj)
            if (si[0] * sj[0] + si[1] * sj[1] < 0.85f ||
                abs(si[0] * c[0] + si[1] * c[1]) > 0.82f ||
                abs(-(sj[0] * c[0] + sj[1] * c[1])) > 0.82f
            ) continue
            val axis = when {
                abs(c[1]) <= CAP_AXIS_TOL -> 1
                abs(c[0]) <= CAP_AXIS_TOL -> 0
                else -> -1
            }
            used[i] = true
            used[j] = true
            caps += Cap(i, j, axis)
        }
        return caps
    }

    private fun rotate(x: Float, y: Float, ang: Float, out: FloatArray) {
        val s = sin(ang)
        val c = cos(ang)
        out[0] = x * c - y * s
        out[1] = x * s + y * c
    }

    private fun restoreCaps(orig: Contour, px: FloatArray, py: FloatArray, inkLeft: Boolean, stroke: Float) {
        val caps = findCaps(orig.xs, orig.ys, inkLeft, stroke)
        if (caps.isEmpty()) return
        val reach = 0.35f * stroke
        val si0 = FloatArray(2); val sj0 = FloatArray(2)
        val si1 = FloatArray(2); val sj1 = FloatArray(2)
        val c0 = FloatArray(2); val c1 = FloatArray(2)
        val ei = FloatArray(2); val ej = FloatArray(2)
        val fixes = ArrayList<FloatArray>()
        for (cap in caps) {
            val i = cap.i
            val j = cap.j
            unit(orig.xs[j] - orig.xs[i], orig.ys[j] - orig.ys[i], c0)
            walkDir(orig.xs, orig.ys, i, false, reach, si0)
            walkDir(orig.xs, orig.ys, j, true, reach, sj0)
            walkDir(px, py, i, false, reach, si1)
            walkDir(px, py, j, true, reach, sj1)
            if (si1[0] * sj1[0] + si1[1] * sj1[1] < 0.3f) continue
            when (cap.axis) {
                1 -> { c1[0] = sign(c0[0]); c1[1] = 0f }
                0 -> { c1[0] = 0f; c1[1] = sign(c0[1]) }
                else -> {
                    val thI = atan2(si0[0] * c0[1] - si0[1] * c0[0], si0[0] * c0[0] + si0[1] * c0[1])
                    rotate(si1[0], si1[1], thI, ei)
                    val ncx = -c0[0]; val ncy = -c0[1]
                    val thJ = atan2(sj0[0] * ncy - sj0[1] * ncx, sj0[0] * ncx + sj0[1] * ncy)
                    rotate(sj1[0], sj1[1], thJ, ej)
                    unit(ei[0] - ej[0], ei[1] - ej[1], c1)
                }
            }
            if (c1[0] == 0f && c1[1] == 0f) continue
            val mx = (px[i] + px[j]) * 0.5f
            val my = (py[i] + py[j]) * 0.5f
            val hi = hit(px[i], py[i], si1, c1, mx, my) ?: continue
            val hj = hit(px[j], py[j], sj1, c1, mx, my) ?: continue
            val oldLen = max(dist(px[i], py[i], px[j], py[j]), 1e-3f)
            val newLen = dist(hi[0], hi[1], hj[0], hj[1])
            if (dist(hi[0], hi[1], px[i], py[i]) > 1.3f * stroke || dist(hj[0], hj[1], px[j], py[j]) > 1.3f * stroke ||
                newLen < 0.3f * oldLen || newLen > 2.5f * oldLen
            ) continue
            fixes += floatArrayOf(i.toFloat(), hi[0], hi[1], j.toFloat(), hj[0], hj[1])
        }
        for (f in fixes) {
            val i = f[0].toInt()
            val j = f[3].toInt()
            px[i] = f[1]; py[i] = f[2]
            px[j] = f[4]; py[j] = f[5]
        }
    }

    /** Interseção da reta do corte (direção c1 por m) com a reta do lado (direção s por p). */
    private fun hit(pX: Float, pY: Float, s: FloatArray, c1: FloatArray, mx: Float, my: Float): FloatArray? {
        val den = c1[0] * s[1] - c1[1] * s[0]
        if (abs(den) < 0.25f) return null
        val u = ((pX - mx) * s[1] - (pY - my) * s[0]) / den
        return floatArrayOf(mx + c1[0] * u, my + c1[1] * u)
    }

    private fun dist(ax: Float, ay: Float, bx: Float, by: Float): Float =
        sqrt((ax - bx) * (ax - bx) + (ay - by) * (ay - by))
}
