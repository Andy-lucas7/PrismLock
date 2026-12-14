package com.example.prismlock

import com.example.prismlock.engine.VStem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.Color
import java.awt.Font
import java.awt.RenderingHints
import java.awt.font.FontRenderContext
import java.awt.geom.AffineTransform
import java.awt.geom.Area
import java.awt.geom.Path2D
import java.awt.geom.PathIterator
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.abs

/**
 * Validação do alongamento por haste ([VStem]) na JVM com as fontes do app.
 *
 * Bancada visual: `tools\stemlab.ps1 [fontes...]` (ou `STEMLAB_OUT=<pasta>` +
 * `testDebugUnitTest --tests '*StemLabTest*'`) grava `<fonte>.png` com "0123456789: 17:43 13:14"
 * nos níveis 1.0 / 1.6 / 2.2 / 3.0. Opcionais: `STEMLAB_FONTS`, `STEMLAB_LEVELS`, `STEMLAB_TEXT`.
 */
class StemLabTest {

    private val fontDir = File("src/main/res/font")

    private fun stemlabArg(k: String): String? = System.getProperty(k) ?: System.getenv(k)
    private val em = 1000f
    private val frc = FontRenderContext(null, true, true)

    private class Loaded(val font: Font, val lines: VStem.FontLines)

    private fun load(name: String): Loaded = load(File(fontDir, name))

    private fun load(file: File): Loaded {
        val font = Font.createFont(Font.TRUETYPE_FONT, file).deriveFont(em)
        fun box(c: Char) = font.createGlyphVector(frc, c.toString()).outline.bounds2D
        val tops = "xzHE17dlk".filter { font.canDisplay(it) }.map { (-box(it).minY).toFloat() }
        val bottoms = "pqg".filter { font.canDisplay(it) }.map { (-box(it).maxY).toFloat() }
        val xh = tops.firstOrNull() ?: em * 0.5f
        var stroke = 0f
        for (c in "lIi1") {
            if (!font.canDisplay(c)) continue
            val r = VStem.minRunAt(contours(font, c), xh * 0.5f, em * 0.01f)
            if (r != null) { stroke = r; break }
        }
        return Loaded(font, VStem.measureLines(em, tops, bottoms, stroke))
    }

    /** Contornos do glifo (união nonzero, y para cima). */
    private fun contours(font: Font, c: Char): List<VStem.Contour> {
        val shape = font.createGlyphVector(frc, c.toString()).outline
        val area = Area(Path2D.Float(shape, AffineTransform.getScaleInstance(1.0, -1.0)))
        val out = ArrayList<VStem.Contour>()
        val it = area.getPathIterator(null, em * 0.0015)
        val buf = FloatArray(6)
        val xs = ArrayList<Float>()
        val ys = ArrayList<Float>()
        fun flush() {
            if (xs.size >= 3 && abs(xs.first() - xs.last()) < 1e-4f && abs(ys.first() - ys.last()) < 1e-4f) {
                xs.removeAt(xs.lastIndex); ys.removeAt(ys.lastIndex)
            }
            if (xs.size >= 3) out += VStem.Contour(xs.toFloatArray(), ys.toFloatArray())
            xs.clear(); ys.clear()
        }
        while (!it.isDone) {
            when (it.currentSegment(buf)) {
                PathIterator.SEG_MOVETO -> { flush(); xs += buf[0]; ys += buf[1] }
                PathIterator.SEG_LINETO -> { xs += buf[0]; ys += buf[1] }
                PathIterator.SEG_CLOSE -> flush()
            }
            it.next()
        }
        flush()
        return out
    }

    private fun yRange(cs: List<VStem.Contour>): Pair<Float, Float> {
        var lo = Float.MAX_VALUE
        var hi = -Float.MAX_VALUE
        cs.forEach { c -> c.ys.forEach { lo = minOf(lo, it); hi = maxOf(hi, it) } }
        return lo to hi
    }

    private fun widthAt(cs: List<VStem.Contour>, y: Float): Float? = VStem.minRunAt(cs, y, 1f)

    @Test
    fun digitsReachTheSameHeightAndKeepStemWidth() {
        for (name in listOf("inter.ttf", "outfit.ttf", "bebas_neue.ttf", "space_grotesk.ttf")) {
            val f = load(name)
            val s = 2.4f
            for (c in "0123456789") {
                val orig = contours(f.font, c)
                val (_, t0) = yRange(orig)
                val out = VStem.stretchGlyph(orig, f.lines, s)
                val (b1, t1) = yRange(out)
                assertTrue("$name '$c' não cresceu: $t0 -> $t1", t1 > t0 * (s - 0.25f))
                assertEquals("$name '$c' fora da altura alongada", s * t0, t1, em * 0.05f)
                assertTrue("$name '$c' desceu da baseline: $b1", b1 > -em * 0.03f)
            }
            val one = contours(f.font, '1')
            val (_, t) = yRange(one)
            val w0 = widthAt(one, t * 0.4f)!!
            val out = VStem.stretchGlyph(one, f.lines, s)
            val w1 = widthAt(out, s * t * 0.4f)!!
            assertEquals("$name haste do '1'", w0, w1, w0 * 0.04f)
        }
    }

    @Test
    fun colonDotsStayRoundAndCentered() {
        val f = load("inter.ttf")
        val orig = contours(f.font, ':')
        val out = VStem.stretchGlyph(orig, f.lines, 3f)
        assertEquals(2, out.size)
        for ((a, b) in orig.zip(out)) {
            val (a0, a1) = yRange(listOf(a))
            val (b0, b1) = yRange(listOf(b))
            assertEquals("ponto deformado", a1 - a0, b1 - b0, 0.01f)
        }
        // O conjunto acompanha o centro (3x) e o espaço entre os pontos cresce bem menos que 3x.
        val (lo0, hi0) = yRange(orig)
        val (lo, hi) = yRange(out)
        assertEquals("dois-pontos fora do centro", 3f * (lo0 + hi0) * 0.5f, (lo + hi) * 0.5f, em * 0.08f)
        assertTrue("pontos afastados demais", (hi - lo) < 2f * (hi0 - lo0))
    }

    @Test
    fun renderGridWhenRequested() {
        val outDir = stemlabArg("STEMLAB_OUT")?.takeIf { it.isNotBlank() }?.let(::File) ?: return
        outDir.mkdirs()
        val levels = (stemlabArg("STEMLAB_LEVELS") ?: "1,1.6,2.2,3").split(',').mapNotNull { it.trim().toFloatOrNull() }
        val text = stemlabArg("STEMLAB_TEXT") ?: "0123456789: 17:43 13:14"
        val capPx = stemlabArg("STEMLAB_PX")?.toFloatOrNull() ?: 70f
        val params = VStem.Params(compensation = stemlabArg("STEMLAB_COMP")?.toFloatOrNull() ?: 1f, smooth = stemlabArg("STEMLAB_SMOOTH")?.toFloatOrNull() ?: -1f)
        // STEMLAB_FONTS: arquivos .ttf/.otf ou pastas separados por ';' (padrão: fontes do app).
        val sources = stemlabArg("STEMLAB_FONTS")?.split(';')?.map { File(it.trim()) }?.filter { it.exists() }
            ?.takeIf { it.isNotEmpty() } ?: listOf(fontDir)
        val files = sources.flatMap { src ->
            if (src.isDirectory) src.listFiles()!!.toList() else listOf(src)
        }.filter { it.isFile && (it.name.endsWith(".ttf", true) || it.name.endsWith(".otf", true)) }.sortedBy { it.name }
        files.forEach { file ->
            val f = runCatching { load(file) }.getOrNull() ?: return@forEach
            val (_, top8) = yRange(contours(f.font, '8'))
            val k = capPx / top8
            val pad = 24f
            val advances = text.map { f.font.createGlyphVector(frc, it.toString()).getGlyphMetrics(0).advance * k }
            val w = (advances.sum() + pad * 2 + 50).toInt()
            val rows = levels.map { capPx * it + capPx * 0.35f + 18f }
            val h = (rows.sum() + pad * 2).toInt()
            val img = BufferedImage(w, h, BufferedImage.TYPE_INT_RGB)
            val g = img.createGraphics()
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            g.color = Color(18, 18, 22); g.fillRect(0, 0, w, h)
            var y = pad
            levels.forEachIndexed { li, s ->
                val base = y + capPx * s + 6f
                g.color = Color(70, 110, 200)
                g.drawLine(pad.toInt(), base.toInt(), w - pad.toInt(), base.toInt())
                g.drawLine(pad.toInt(), (base - capPx * s).toInt(), w - pad.toInt(), (base - capPx * s).toInt())
                g.color = Color(150, 160, 180); g.drawString("%.1f".format(s), 2f, base - 4f)
                var x = pad + 50f
                g.color = Color(245, 245, 245)
                text.forEachIndexed { i, c ->
                    if (c != ' ') {
                        val cs = VStem.stretchGlyph(contours(f.font, c), f.lines, s, params, c)
                        val p = Path2D.Float(Path2D.WIND_NON_ZERO)
                        for (ct in cs) {
                            for (j in 0 until ct.size) {
                                val px = x + ct.xs[j] * k
                                val py = base - ct.ys[j] * k
                                if (j == 0) p.moveTo(px, py) else p.lineTo(px, py)
                            }
                            p.closePath()
                        }
                        g.fill(p)
                    }
                    x += advances[i]
                }
                y += rows[li]
            }
            g.dispose()
            ImageIO.write(img, "png", File(outDir, file.nameWithoutExtension + ".png"))
        }
    }

}
