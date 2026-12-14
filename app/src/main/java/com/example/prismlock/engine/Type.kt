package com.example.prismlock.engine

import android.app.Application
import android.content.Context
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.util.LruCache
import androidx.compose.ui.text.font.FontFamily as ComposeFontFamily
import com.example.prismlock.R
import com.example.prismlock.model.Align
import com.example.prismlock.model.LayerNode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile
import kotlin.math.abs

data class FontAxis(val tag: String, val min: Float, val def: Float, val max: Float)

object FontManager {
    const val SAMSUNG_SYSTEM_FONT_ID = "system:samsung_sharp"

    data class BundledFontSpec(val id: String, val label: String, val resId: Int, val fileName: String)

    val bundledFonts = listOf(
        BundledFontSpec("res:outfit", "Outfit", R.font.outfit, "outfit.ttf"),
        BundledFontSpec("res:inter", "Inter", R.font.inter, "inter.ttf"),
        BundledFontSpec("res:space_grotesk", "Space Grotesk", R.font.space_grotesk, "space_grotesk.ttf"),
        BundledFontSpec("res:bebas_neue", "Bebas Neue", R.font.bebas_neue, "bebas_neue.ttf"),
        BundledFontSpec("res:playfair_display", "Playfair Display", R.font.playfair_display, "playfair_display.ttf"),
        BundledFontSpec("res:jetbrains_mono", "JetBrains Mono", R.font.jetbrains_mono, "jetbrains_mono.ttf"),
        BundledFontSpec("res:syne", "Syne", R.font.syne, "syne.ttf"),
        BundledFontSpec("res:plus_jakarta_sans", "Plus Jakarta Sans", R.font.plus_jakarta_sans, "plus_jakarta_sans.ttf"),
        BundledFontSpec("res:roboto_flex", "Roboto Flex", R.font.roboto_flex, "roboto_flex.ttf"),
        BundledFontSpec("res:oswald", "Oswald", R.font.oswald, "oswald.ttf"),
        BundledFontSpec("res:barlow_condensed_thin", "Barlow Condensed Thin", R.font.barlow_condensed_thin, "barlow_condensed_thin.ttf"),
        BundledFontSpec("res:saira_condensed_light", "Saira Condensed Light", R.font.saira_condensed_light, "saira_condensed_light.ttf")
    )

    val systemFamilies = listOf("sans-serif", "sans-serif-light", "sans-serif-condensed", "sans-serif-medium", "serif", "monospace", "cursive", "casual", "serif-monospace")
    private val tfCache = object : LinkedHashMap<String, Typeface>(24, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Typeface>?): Boolean = size > 20
    }
    private val composeFamilyCache = object : LinkedHashMap<String, ComposeFontFamily>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ComposeFontFamily>?): Boolean = size > 12
    }
    private val axesCache = HashMap<String, List<FontAxis>>()
    private val familyNameCache = HashMap<String, String>()
    private val samsungFontFiles = ArrayList<File>()
    @Volatile private var scannedSamsung = false
    private var appCtx: Context? = null
    private lateinit var dir: File
    private lateinit var customDir: File
    private lateinit var bundledDir: File

    fun init(ctx: Context) {
        appCtx = ctx.applicationContext
        if (!::dir.isInitialized) dir = File(ctx.applicationContext.filesDir, "fonts").apply { mkdirs() }
        if (!::customDir.isInitialized) customDir = File(ctx.applicationContext.filesDir, "custom_fonts").apply { mkdirs() }
        if (!::bundledDir.isInitialized) bundledDir = File(ctx.applicationContext.filesDir, "bundled_fonts").apply { mkdirs() }
    }

    fun customFontsDir(ctx: Context): File {
        init(ctx)
        return customDir
    }

    suspend fun prewarm(ctx: Context) = withContext(Dispatchers.IO) {
        if (runCatching { Application.getProcessName().endsWith(":wallpaper") }.getOrDefault(false)) {
            return@withContext
        }
        init(ctx)
        availableFonts(ctx).forEach { f ->
            label(f)
            typeface(f, 400)
            axes(f)
        }
    }

    private fun scanSamsungFontsOnce() {
        if (scannedSamsung) return
        synchronized(samsungFontFiles) {
            if (scannedSamsung) return
            val dirs = listOf(
                File("/system/fonts"),
                File("/product/fonts"),
                File("/system/product/fonts")
            )
            val candidates = ArrayList<Pair<Int, File>>()
            for (d in dirs) {
                val files = d.listFiles() ?: continue
                for (f in files) {
                    if (!f.isFile || !f.canRead() || f.length() < 4096L) continue
                    val n = f.name
                    val low = n.lowercase()
                    if (!low.endsWith(".ttf") && !low.endsWith(".otf")) continue
                    if ("emoji" in low || "color" in low) continue
                    val priority = when {
                        low.startsWith("samsungsharpsans") -> 0
                        low.startsWith("oneuisans") -> 1
                        low.startsWith("sec") -> 2
                        else -> -1
                    }
                    if (priority >= 0 && runCatching { Typeface.Builder(f).build() }.getOrNull() != null) {
                        candidates.add(priority to f)
                    }
                }
            }
            samsungFontFiles.clear()
            samsungFontFiles.addAll(
                candidates.sortedWith(compareBy<Pair<Int, File>> { it.first }.thenBy { it.second.name.length })
                    .map { it.second }
            )
            scannedSamsung = true
        }
    }

    fun hasNativeSamsungFont(): Boolean {
        scanSamsungFontsOnce()
        return samsungFontFiles.isNotEmpty()
    }

    private fun pickSamsungFile(weight: Int = 400): File? {
        scanSamsungFontsOnce()
        if (samsungFontFiles.isEmpty()) return null
        val want = when {
            weight >= 650 -> listOf("bold", "vf", "regular")
            weight >= 500 -> listOf("medium", "vf", "regular")
            weight <= 320 -> listOf("light", "vf", "regular")
            else -> listOf("regular", "vf", "medium")
        }
        for (tag in want) {
            samsungFontFiles.firstOrNull { tag in it.name.lowercase() }?.let { return it }
        }
        return samsungFontFiles.firstOrNull()
    }

    private fun bundledFile(font: String): File? {
        val spec = bundledFonts.firstOrNull { it.id == font } ?: return null
        val ctx = appCtx ?: return null
        if (!::bundledDir.isInitialized) bundledDir = File(ctx.filesDir, "bundled_fonts").apply { mkdirs() }
        val dst = File(bundledDir, spec.fileName)
        if (!dst.exists() || dst.length() < 1024L) {
            runCatching {
                ctx.resources.openRawResource(spec.resId).use { input ->
                    dst.outputStream().use { out -> input.copyTo(out) }
                }
            }
        }
        return dst.takeIf { it.exists() && it.length() >= 1024L }
    }

    fun availableFonts(ctx: Context): List<String> {
        init(ctx)
        val out = ArrayList<String>(32)
        if (hasNativeSamsungFont()) out += SAMSUNG_SYSTEM_FONT_ID
        bundledFonts.forEach { out += it.id }
        out += customSynced(ctx)
        out += imported(ctx)
        out += systemFamilies
        return out
    }

    fun customSynced(ctx: Context): List<String> {
        init(ctx)
        return customDir.listFiles()
            ?.filter { it.isFile && (it.name.endsWith(".ttf", true) || it.name.endsWith(".otf", true)) }
            ?.sortedBy { label("custom:" + it.name).lowercase() }
            ?.map { "custom:" + it.name }
            ?: emptyList()
    }

    fun imported(ctx: Context): List<String> {
        init(ctx)
        return dir.listFiles()
            ?.filter { it.isFile }
            ?.map { "file:" + it.name }
            ?.sorted()
            ?: emptyList()
    }

    suspend fun syncFontFolder(ctx: Context, treeUriStr: String?): Int = withContext(Dispatchers.IO) {
        init(ctx)
        if (treeUriStr.isNullOrBlank()) return@withContext 0
        val treeUri = runCatching { Uri.parse(treeUriStr) }.getOrNull() ?: return@withContext 0
        val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull() ?: return@withContext 0

        val queue = ArrayDeque<Pair<String, Int>>()
        queue.add(rootDocId to 0)
        var syncedCount = 0

        while (queue.isNotEmpty()) {
            val (docId, depth) = queue.removeFirst()
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)
            runCatching {
                ctx.contentResolver.query(
                    childrenUri,
                    arrayOf(
                        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                        DocumentsContract.Document.COLUMN_MIME_TYPE,
                        DocumentsContract.Document.COLUMN_SIZE
                    ),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                    val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                    while (cursor.moveToNext()) {
                        val childId = if (idIdx >= 0) cursor.getString(idIdx) else continue
                        val displayName = if (nameIdx >= 0) cursor.getString(nameIdx) ?: "" else ""
                        val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx) ?: "" else ""
                        val srcSize = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) cursor.getLong(sizeIdx) else -1L

                        if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                            if (depth < 2) queue.add(childId to (depth + 1))
                            continue
                        }
                        val lower = displayName.lowercase()
                        val isFontFile = lower.endsWith(".ttf") || lower.endsWith(".otf") ||
                            mime.contains("font", ignoreCase = true)
                        if (!isFontFile || displayName.isBlank()) continue

                        val safeName = displayName.replace(Regex("[^A-Za-z0-9._-]"), "_")
                        val dst = File(customDir, safeName)
                        val needsCopy = !dst.exists() || (srcSize > 0L && dst.length() != srcSize)
                        if (needsCopy) {
                            val fileUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, childId)
                            val copied = runCatching {
                                ctx.contentResolver.openInputStream(fileUri)?.use { input ->
                                    dst.outputStream().use { out -> input.copyTo(out) }
                                }
                                Typeface.Builder(dst).build() ?: error("invalid font")
                            }.isSuccess
                            if (copied) {
                                val key = "custom:$safeName"
                                synchronized(tfCache) {
                                    tfCache.keys.removeAll { it.startsWith("$key|") }
                                    composeFamilyCache.keys.removeAll { it.startsWith("$key|") }
                                }
                                synchronized(axesCache) { axesCache.remove(key) }
                                synchronized(familyNameCache) { familyNameCache.remove(key) }
                                syncedCount++
                            } else {
                                dst.delete()
                            }
                        } else {
                            syncedCount++
                        }
                    }
                }
            }
        }
        syncedCount
    }

    fun invalidateFontCache(fontId: String) {
        synchronized(tfCache) {
            val prefix = "$fontId|"
            tfCache.keys.removeAll { it.startsWith(prefix) }
        }
        synchronized(composeFamilyCache) {
            val prefix = "$fontId|"
            composeFamilyCache.keys.removeAll { it.startsWith(prefix) }
        }
        synchronized(axesCache) { axesCache.remove(fontId) }
        synchronized(familyNameCache) { familyNameCache.remove(fontId) }
    }

    fun import(ctx: Context, uri: Uri): String? = runCatching {
        init(ctx)
        var rawName = "font_${System.currentTimeMillis()}.ttf"
        ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) rawName = c.getString(0).replace(Regex("[^A-Za-z0-9._-]"), "_")
        }
        val base = rawName.substringBeforeLast('.', rawName).ifBlank { "font" }
        val ext = rawName.substringAfterLast('.', "ttf").lowercase().takeIf { it == "ttf" || it == "otf" } ?: "ttf"
        val uniqueName = "${base}_${System.currentTimeMillis().toString(36)}.$ext"
        val tmp = File(dir, "$uniqueName.tmp")
        val f = File(dir, uniqueName)
        try {
            ctx.contentResolver.openInputStream(uri)!!.use { i -> tmp.outputStream().use { i.copyTo(it) } }
            Typeface.Builder(tmp).build() ?: error("invalid")
            if (!tmp.renameTo(f)) {
                tmp.copyTo(f, overwrite = true)
                tmp.delete()
            }
        } catch (e: Throwable) {
            runCatching { tmp.delete() }
            runCatching { f.delete() }
            throw e
        }
        val id = "file:$uniqueName"
        invalidateFontCache(id)
        id
    }.getOrNull()

    fun file(font: String): File? = when {
        font == SAMSUNG_SYSTEM_FONT_ID -> pickSamsungFile(400) ?: bundledFile("res:outfit")
        font.startsWith("res:") -> bundledFile(font)
        font.startsWith("custom:") && ::customDir.isInitialized -> File(customDir, font.removePrefix("custom:")).takeIf { it.exists() }
        font.startsWith("file:") && ::dir.isInitialized -> File(dir, font.removePrefix("file:")).takeIf { it.exists() }
        else -> null
    }

    fun label(font: String): String = when {
        font == SAMSUNG_SYSTEM_FONT_ID -> if (hasNativeSamsungFont()) "Sistema (Samsung Sharp Sans)" else "Outfit (Geométrica)"
        font.startsWith("res:") -> bundledFonts.firstOrNull { it.id == font }?.label ?: font.removePrefix("res:")
        font.startsWith("custom:") || font.startsWith("file:") -> {
            synchronized(familyNameCache) {
                familyNameCache.getOrPut(font) {
                    val f = file(font)
                    val parsed = f?.let { runCatching { readFamilyName(it) }.getOrNull() }?.takeIf { it.isNotBlank() }
                    parsed ?: font.removePrefix("custom:").removePrefix("file:")
                        .replace(Regex("\\.(ttf|otf)$", RegexOption.IGNORE_CASE), "")
                        .replace('_', ' ')
                        .replace('-', ' ')
                        .trim()
                }
            }
        }
        else -> font
    }

    fun composeFontFamily(font: String, weight: Int = 400): ComposeFontFamily = synchronized(composeFamilyCache) {
        composeFamilyCache.getOrPut("$font|$weight") {
            ComposeFontFamily(typeface(font, weight))
        }
    }

    fun typeface(font: String, weight: Int): Typeface = synchronized(tfCache) {
        tfCache.getOrPut("$font|$weight") {
            val resolvedFile = if (font == SAMSUNG_SYSTEM_FONT_ID) {
                pickSamsungFile(weight) ?: bundledFile("res:outfit")
            } else {
                file(font)
            }
            if (resolvedFile != null) {
                val base = runCatching { Typeface.Builder(resolvedFile).build() }.getOrNull() ?: Typeface.DEFAULT
                if (axes(font).any { it.tag == "wght" }) base else Typeface.create(base, weight.coerceIn(1, 1000), false)
            } else {
                Typeface.create(Typeface.create(font, Typeface.NORMAL), weight.coerceIn(1, 1000), false)
            }
        }
    }

    fun axes(font: String): List<FontAxis> = synchronized(axesCache) {
        axesCache.getOrPut(font) { file(font)?.let { runCatching { readFvar(it) }.getOrNull() } ?: emptyList() }
    }

    /**
     * Parses OpenType 'name' table to extract real Typographic Family Name (nameID 16)
     * or Font Family Name (nameID 1).
     */
    private fun readFamilyName(f: File): String? = RandomAccessFile(f, "r").use { r ->
        var base = 0L
        r.seek(0)
        val tagBytes = ByteArray(4)
        r.readFully(tagBytes)
        if (String(tagBytes) == "ttcf") {
            r.seek(12)
            base = r.readInt().toLong() and 0xFFFFFFFFL
        }
        r.seek(base + 4)
        val n = r.readUnsignedShort()
        var nameOff = -1L
        for (i in 0 until n) {
            r.seek(base + 12 + i * 16L)
            r.readFully(tagBytes)
            r.readInt()
            val o = r.readInt().toLong() and 0xFFFFFFFFL
            if (String(tagBytes) == "name") {
                nameOff = o
                break
            }
        }
        if (nameOff < 0) return null
        r.seek(nameOff)
        r.readUnsignedShort() // format
        val count = r.readUnsignedShort()
        val stringOffset = r.readUnsignedShort()
        val storageStart = nameOff + stringOffset

        var bestName16: String? = null
        var bestName1: String? = null
        for (i in 0 until count) {
            r.seek(nameOff + 6 + i * 12L)
            val platformId = r.readUnsignedShort()
            r.readUnsignedShort() // encodingId
            val languageId = r.readUnsignedShort()
            val nameId = r.readUnsignedShort()
            val len = r.readUnsignedShort()
            val off = r.readUnsignedShort()
            if (nameId != 16 && nameId != 1) continue
            if (len <= 0 || len > 512) continue

            val buf = ByteArray(len)
            r.seek(storageStart + off)
            r.readFully(buf)
            val decoded = when (platformId) {
                3, 0 -> String(buf, Charsets.UTF_16BE)
                1 -> String(buf, Charsets.ISO_8859_1)
                else -> continue
            }.trim().replace("\u0000", "")
            if (decoded.isBlank()) continue

            val isEnglishWin = platformId == 3 && languageId == 0x0409
            if (nameId == 16) {
                if (bestName16 == null || isEnglishWin) bestName16 = decoded
            } else {
                if (bestName1 == null || isEnglishWin) bestName1 = decoded
            }
        }
        bestName16 ?: bestName1
    }

    /**
     * OpenType binary layout:
     *  Offset table: sfntVersion u32 | numTables u16 | searchRange u16 | entrySelector u16 | rangeShift u16
     *  Table record (16B): tag[4] | checksum u32 | offset u32 | length u32
     *  fvar header: major u16 | minor u16 | axesArrayOffset u16 | reserved u16 | axisCount u16 | axisSize u16 | ...
     *  VariationAxisRecord: tag[4] | min Fixed16.16 | default Fixed16.16 | max Fixed16.16 | flags u16 | nameID u16
     */
    private fun readFvar(f: File): List<FontAxis> = RandomAccessFile(f, "r").use { r ->
        var base = 0L
        r.seek(0)
        val tagBytes = ByteArray(4)
        r.readFully(tagBytes)
        if (String(tagBytes) == "ttcf") { r.seek(12); base = r.readInt().toLong() and 0xFFFFFFFFL }
        r.seek(base + 4)
        val n = r.readUnsignedShort()
        var off = -1L
        for (i in 0 until n) {
            r.seek(base + 12 + i * 16L)
            r.readFully(tagBytes)
            r.readInt()
            val o = r.readInt().toLong() and 0xFFFFFFFFL
            if (String(tagBytes) == "fvar") { off = o; break }
        }
        if (off < 0) return emptyList()
        r.seek(off + 4)
        val axesOff = r.readUnsignedShort()
        r.readUnsignedShort()
        val count = r.readUnsignedShort()
        val axisSize = r.readUnsignedShort()
        (0 until count).map { i ->
            r.seek(off + axesOff + i.toLong() * axisSize)
            r.readFully(tagBytes)
            val mn = r.readInt() / 65536f; val df = r.readInt() / 65536f; val mx = r.readInt() / 65536f
            FontAxis(String(tagBytes), mn, df, mx)
        }
    }

    fun variation(node: LayerNode): String {
        val ax = axes(node.font)
        if (ax.isEmpty()) return ""
        val m = LinkedHashMap<String, Float>()
        ax.forEach {
            m[it.tag] = if (it.tag == "wght") node.weight.toFloat().coerceIn(it.min, it.max)
            else node.axes[it.tag] ?: it.def
        }
        return m.entries.joinToString(", ") { "'${it.key}' ${it.value}" }
    }
}

class TextShape(val path: Path, val width: Float, val height: Float, val baselineShiftY: Float = 0f)

class BakedGlyph(
    val ch: Char,
    val path: Path,
    val advance: Float,
    val bounds: RectF
)

class GlyphAtlas(
    val atlasKey: String,
    val glyphs: Map<Char, BakedGlyph>,
    val spaceAdvance: Float,
    val lineAdvance: Float,
    val letterSpacingPx: Float,
    val align: Align
)

object StemStretch {
    private const val EM = 1000f
    private const val ATLAS_CHARS = "0123456789:"
    private val cache = LruCache<String, TextShape>(64)
    private val atlasCache = LruCache<String, GlyphAtlas>(6)
    private val linesCache = LruCache<String, VStem.FontLines>(12)
    private val glyphCache = LruCache<String, Path>(320)

    fun clearCaches() {
        cache.evictAll()
        atlasCache.evictAll()
        linesCache.evictAll()
        glyphCache.evictAll()
    }

    fun atlasKey(node: LayerNode, u: Float): String {
        val targetPx = (node.size * u).coerceAtLeast(1f)
        val stretchY = node.stretch.coerceIn(1f, 3f)
        val comp = node.strokeCompensation.coerceIn(0f, 1.2f)
        return "${node.font}|${node.weight}|${node.axes}|$targetPx|${node.letterSpacing}|${node.lineSpacing}|${node.align}|$comp|$stretchY"
    }

    private fun faceKey(node: LayerNode) = "${node.font}|${node.weight}|${node.axes}"

    fun configure(p: Paint, node: LayerNode, textPx: Float) {
        p.isAntiAlias = true
        p.isSubpixelText = true
        p.typeface = FontManager.typeface(node.font, node.weight)
        p.textSize = textPx
        p.letterSpacing = node.letterSpacing
        val v = FontManager.variation(node)
        if (p.fontVariationSettings != v.ifEmpty { null }) p.fontVariationSettings = v.ifEmpty { null }
    }

    /** Paint de contornos em EM unidades, sem espaçamento (o espaçamento entra no layout). */
    private fun glyphPaint(node: LayerNode): Paint = Paint(Paint.ANTI_ALIAS_FLAG).also {
        configure(it, node, EM)
        it.letterSpacing = 0f
    }

    /** Contornos do texto [s] (y para cima, união nonzero) achatados em polilinhas. */
    private fun contoursOf(paint: Paint, s: String): List<VStem.Contour> {
        val raw = Path()
        paint.getTextPath(s, 0, s.length, 0f, 0f, raw)
        if (raw.isEmpty) return emptyList()
        val merged = Path()
        if (!merged.op(raw, Path(), Path.Op.UNION)) merged.set(raw)
        val pts = merged.approximate(EM * 0.0015f)
        val out = ArrayList<VStem.Contour>()
        val xs = ArrayList<Float>()
        val ys = ArrayList<Float>()
        fun flush() {
            if (xs.size >= 3 && abs(xs.first() - xs.last()) < 1e-3f && abs(ys.first() - ys.last()) < 1e-3f) {
                xs.removeAt(xs.lastIndex); ys.removeAt(ys.lastIndex)
            }
            if (xs.size >= 3) out += VStem.Contour(xs.toFloatArray(), ys.toFloatArray())
            xs.clear(); ys.clear()
        }
        var i = 0
        var prevFrac = -1f
        while (i + 2 < pts.size) {
            val frac = pts[i]
            val x = pts[i + 1]
            val y = -pts[i + 2]
            // mesma fração em pontos seguidos = salto (moveTo) para um novo contorno
            if (i > 0 && frac == prevFrac) flush()
            if (xs.isEmpty() || abs(xs.last() - x) > 1e-4f || abs(ys.last() - y) > 1e-4f) {
                xs += x; ys += y
            }
            prevFrac = frac
            i += 3
        }
        flush()
        return out
    }

    private fun fontLines(node: LayerNode, paint: Paint): VStem.FontLines {
        val key = faceKey(node)
        linesCache.get(key)?.let { return it }
        val b = RectF()
        val p = Path()
        fun box(c: Char): RectF? {
            val s = c.toString()
            if (!paint.hasGlyph(s)) return null
            p.reset()
            paint.getTextPath(s, 0, 1, 0f, 0f, p)
            if (p.isEmpty) return null
            p.computeBounds(b, true)
            return RectF(b)
        }
        val tops = "xzHE17dlk".mapNotNull { box(it)?.let { r -> -r.top } }
        val bottoms = "pqg".mapNotNull { box(it)?.let { r -> -r.bottom } }
        val xh = tops.firstOrNull() ?: (EM * 0.5f)
        var stroke = 0f
        for (c in "lIi1") {
            if (!paint.hasGlyph(c.toString())) continue
            val r = VStem.minRunAt(contoursOf(paint, c.toString()), xh * 0.5f, EM * 0.01f)
            if (r != null) {
                stroke = r
                break
            }
        }
        val lines = VStem.measureLines(EM, tops, bottoms, stroke)
        linesCache.put(key, lines)
        return lines
    }

    /** Glifo alongado em EM unidades, origem na baseline (y para baixo). Path compartilhado: copie antes de alterar. */
    private fun stretchedGlyph(node: LayerNode, paint: Paint, s: String, stretchY: Float, comp: Float): Path {
        val key = "${faceKey(node)}|$s|$stretchY|$comp"
        glyphCache.get(key)?.let { return it }
        val path = Path().apply { fillType = Path.FillType.WINDING }
        if (stretchY <= 1.0005f) {
            paint.getTextPath(s, 0, s.length, 0f, 0f, path)
        } else {
            val lines = fontLines(node, paint)
            val out = VStem.stretchGlyph(contoursOf(paint, s), lines, stretchY, VStem.Params(compensation = comp), s.singleOrNull() ?: ' ')
            for (c in out) {
                for (i in 0 until c.size) {
                    if (i == 0) path.moveTo(c.xs[i], -c.ys[i]) else path.lineTo(c.xs[i], -c.ys[i])
                }
                path.close()
            }
        }
        glyphCache.put(key, path)
        return path
    }

    private class Line(val glyphs: List<String>, val advances: FloatArray, val width: Float)

    private fun layoutLine(paint: Paint, line: String, spacing: Float): Line {
        val glyphs = ArrayList<String>(line.length)
        var i = 0
        while (i < line.length) {
            val n = Character.charCount(line.codePointAt(i))
            glyphs += line.substring(i, i + n)
            i += n
        }
        val adv = FloatArray(glyphs.size) { paint.measureText(glyphs[it]) }
        var w = adv.sum()
        if (glyphs.size > 1) w += spacing * (glyphs.size - 1)
        return Line(glyphs, adv, w)
    }

    fun getOrBakeAtlas(node: LayerNode, u: Float): GlyphAtlas {
        val aKey = atlasKey(node, u)
        atlasCache.get(aKey)?.let { return it }

        val targetPx = (node.size * u).coerceAtLeast(1f)
        val stretchY = node.stretch.coerceIn(1f, 3f)
        val comp = node.strokeCompensation.coerceIn(0f, 1.2f)
        val scale = targetPx / EM
        val paint = glyphPaint(node)
        val fm = paint.fontMetrics
        val baseline = -fm.ascent * stretchY
        val m = Matrix().apply { setScale(scale, scale); preTranslate(0f, baseline) }
        val map = HashMap<Char, BakedGlyph>(16)
        for (ch in ATLAS_CHARS) {
            val s = ch.toString()
            val p = Path(stretchedGlyph(node, paint, s, stretchY, comp))
            p.transform(m)
            val gb = RectF()
            p.computeBounds(gb, true)
            map[ch] = BakedGlyph(ch, p, paint.measureText(s) * scale, gb)
        }
        val lineAdv = ((fm.descent - fm.ascent) * stretchY + node.lineSpacing * EM) * scale
        val atlas = GlyphAtlas(aKey, map, paint.measureText(" ") * scale, lineAdv, node.letterSpacing * targetPx, node.align)
        atlasCache.put(aKey, atlas)
        return atlas
    }

    private fun tryAssembleFromAtlas(text: String, node: LayerNode, u: Float): TextShape? {
        if (text.isEmpty()) return null
        for (c in text) {
            if (c != ' ' && c != '\n' && ATLAS_CHARS.indexOf(c) < 0) return null
        }
        val atlas = atlasCache.get(atlasKey(node, u)) ?: return null
        val lines = text.split('\n')
        val lineWidths = FloatArray(lines.size)
        var maxW = 0f
        for ((i, line) in lines.withIndex()) {
            var w = 0f
            for ((j, c) in line.withIndex()) {
                w += if (c == ' ') atlas.spaceAdvance else (atlas.glyphs[c]?.advance ?: 0f)
                if (j < line.lastIndex) w += atlas.letterSpacingPx
            }
            lineWidths[i] = w
            if (w > maxW) maxW = w
        }
        val out = Path().apply { fillType = Path.FillType.WINDING }
        val tmp = Path()
        var yOff = 0f
        for ((i, line) in lines.withIndex()) {
            var xOff = when (atlas.align) {
                Align.START -> 0f
                Align.CENTER -> (maxW - lineWidths[i]) * 0.5f
                Align.END -> maxW - lineWidths[i]
            }
            for ((j, c) in line.withIndex()) {
                if (c == ' ') {
                    xOff += atlas.spaceAdvance
                } else {
                    val g = atlas.glyphs[c]
                    if (g != null) {
                        if (!g.path.isEmpty) {
                            tmp.set(g.path)
                            tmp.offset(xOff, yOff)
                            out.addPath(tmp)
                        }
                        xOff += g.advance
                    }
                }
                if (j < line.lastIndex) xOff += atlas.letterSpacingPx
            }
            yOff += atlas.lineAdvance
        }
        if (out.isEmpty) return TextShape(out, 0f, 0f, 0f)
        val b = RectF()
        out.computeBounds(b, true)
        val shiftY = -b.top
        out.offset(0f, shiftY)
        return TextShape(out, maxW.coerceAtLeast(b.right), b.height(), shiftY)
    }

    fun shape(text: String, node: LayerNode, u: Float, @Suppress("UNUSED_PARAMETER") paint: Paint = Paint()): TextShape {
        val targetPx = (node.size * u).coerceAtLeast(1f)
        val stretchY = node.stretch.coerceIn(1f, 3f)
        val comp = node.strokeCompensation.coerceIn(0f, 1.2f)
        val key = "${atlasKey(node, u)}|$text"
        cache.get(key)?.let { return it }

        tryAssembleFromAtlas(text, node, u)?.let { assembled ->
            cache.put(key, assembled)
            return assembled
        }

        val gp = glyphPaint(node)
        val fm = gp.fontMetrics
        val spacing = node.letterSpacing * EM
        val lines = text.split('\n').map { layoutLine(gp, it, spacing) }
        val maxW = lines.maxOfOrNull { it.width } ?: 0f
        val lineAdvance = (fm.descent - fm.ascent) * stretchY + node.lineSpacing * EM
        var baseline = -fm.ascent * stretchY
        val out = Path().apply { fillType = Path.FillType.WINDING }
        val tmp = Path()
        for (line in lines) {
            var x = when (node.align) {
                Align.START -> 0f
                Align.CENTER -> (maxW - line.width) / 2f
                Align.END -> maxW - line.width
            }
            for ((gi, g) in line.glyphs.withIndex()) {
                if (g.isNotBlank()) {
                    val p = stretchedGlyph(node, gp, g, stretchY, comp)
                    if (!p.isEmpty) {
                        tmp.set(p)
                        tmp.offset(x, baseline)
                        out.addPath(tmp)
                    }
                }
                x += line.advances[gi] + spacing
            }
            baseline += lineAdvance
        }

        val scale = targetPx / EM
        val res = if (out.isEmpty) TextShape(out, 0f, 0f, 0f) else {
            out.transform(Matrix().apply { setScale(scale, scale) })
            val b = RectF()
            out.computeBounds(b, true)
            val shiftY = -b.top
            out.offset(0f, shiftY)
            TextShape(out, (maxW * scale).coerceAtLeast(b.right), b.height(), shiftY)
        }
        cache.put(key, res)
        return res
    }

    fun measureStrokeWidthPx(node: LayerNode, u: Float): Float {
        val targetPx = (node.size * u).coerceAtLeast(1f)
        return fontLines(node, glyphPaint(node)).stroke * (targetPx / EM)
    }
}
