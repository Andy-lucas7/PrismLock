package com.example.prismlock.data

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import com.example.prismlock.engine.FontManager
import com.example.prismlock.engine.Icons
import com.example.prismlock.model.LayerNode
import com.example.prismlock.model.LayerType
import com.example.prismlock.model.Project
import com.example.prismlock.model.flatten
import com.example.prismlock.model.migrated
import com.example.prismlock.wallpaper.WallpaperCarousel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.BufferedInputStream
import java.io.File
import java.io.InputStream
import java.util.UUID
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

@Serializable
data class PackagedMediaItem(
    val entryPath: String,
    val originalKey: String = "",
    val depthEnabled: Boolean = true
)

@Serializable
data class PrismBundleManifest(
    val version: Int = 2,
    val packageType: String = "WALLPAPER",
    val isWidget: Boolean = false,
    val widgetAspect: Float = 2.0f,
    val title: String = "Default Screen",
    val hasFolder: Boolean = false,
    val media: List<PackagedMediaItem> = emptyList(),
    val fontMap: Map<String, String> = emptyMap(),
    val customAssetMap: Map<String, String> = emptyMap(),
    val layerImageMap: Map<String, String> = emptyMap()
)

data class BackupResult(val written: Int, val failed: List<String>)

@Serializable
data class BackupEntry(val file: String, val title: String = "", val isWidget: Boolean = false)

@Serializable
data class BackupManifest(val version: Int = 1, val createdAt: Long = 0L, val entries: List<BackupEntry> = emptyList())

private const val BACKUP_MANIFEST = "prism_backup.json"

object PrismPackageManager {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun sanitizeArchiveFileName(title: String): String =
        title.trim()
            .ifBlank { "Default Screen" }
            .replace(Regex("\\s+"), "_")
            .replace(Regex("[^A-Za-z0-9_-]"), "_")
            .replace(Regex("_+"), "_")
            .trim('_')
            .ifBlank { "Default_Screen" }

    suspend fun exportPackage(ctx: Context, project: Project, outputUri: Uri): Boolean = withContext(Dispatchers.IO) {
        FontManager.init(ctx)
        val cleanTitle = project.title.trim().ifBlank { if (project.isWidget) "Prism Widget" else "Default Screen" }

        runCatching {
            val usedFonts = LinkedHashMap<String, File>()
            val fontMap = LinkedHashMap<String, String>()
            val allNodes = project.layers.flatten().map { it.first }
            for (node in allNodes) {
                val fId = node.font
                if ((fId.startsWith("file:") || fId.startsWith("custom:")) && !usedFonts.containsKey(fId)) {
                    FontManager.file(fId)?.takeIf { it.isFile && it.canRead() }?.let { f ->
                        usedFonts[fId] = f
                        fontMap[fId] = "fonts/${f.name}"
                    }
                }
            }

            val mediaUris = if (!project.folderUri.isNullOrBlank()) {
                WallpaperCarousel.listImages(ctx, project.folderUri).map { it.toString() }
            } else if (!project.imageUri.isNullOrBlank()) {
                listOf(project.imageUri)
            } else {
                emptyList()
            }

            val packagedMedia = ArrayList<PackagedMediaItem>(mediaUris.size)
            val customAssetMap = LinkedHashMap<String, String>()
            val portableCustomAssets = LinkedHashMap<String, String>()
            val layerImageMap = LinkedHashMap<String, String>()

            ctx.contentResolver.openOutputStream(outputUri)?.use { rawOut ->
                ZipOutputStream(rawOut).use { zip ->
                    zip.setLevel(Deflater.BEST_SPEED)

                    // 1. Fontes personalizadas usadas nas camadas
                    val writtenFontPaths = HashSet<String>()
                    for ((_, fontFile) in usedFonts) {
                        val entryPath = "fonts/${fontFile.name}"
                        if (writtenFontPaths.add(entryPath)) {
                            zip.putNextEntry(ZipEntry(entryPath))
                            fontFile.inputStream().use { it.copyTo(zip) }
                            zip.closeEntry()
                        }
                    }

                    // 2. Papéis de parede / imagem de referência / vídeos
                    mediaUris.forEachIndexed { idx, uriStr ->
                        val origKey = WallpaperCarousel.imageKey(ctx, uriStr)
                        val fileName = safeMediaName(ctx, uriStr, origKey, idx)
                        val entryPath = "assets/$fileName"
                        val stream = openInputStreamAny(ctx, uriStr)
                        if (stream != null) {
                            stream.use { input ->
                                zip.putNextEntry(ZipEntry(entryPath))
                                input.copyTo(zip)
                                zip.closeEntry()
                            }
                            packagedMedia += PackagedMediaItem(
                                entryPath = entryPath,
                                originalKey = origKey,
                                depthEnabled = project.isDepthEnabledFor(origKey)
                            )
                        }
                    }

                    // 3. Biblioteca de ativos nomeados (PNG/WebP empacotados + SVGs inline)
                    var customIdx = 0
                    project.customAssets.forEach { (alias, spec) ->
                        if (Icons.isSvgAsset(spec)) {
                            portableCustomAssets[alias] = spec
                        } else {
                            val ext = resolveAssetExtension(ctx, spec)
                            val safeAlias = alias.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "asset" }
                            val entryPath = "custom_assets/asset_${customIdx++}_$safeAlias.$ext"
                            val stream = openInputStreamAny(ctx, spec)
                            if (stream != null) {
                                stream.use { input ->
                                    zip.putNextEntry(ZipEntry(entryPath))
                                    input.copyTo(zip)
                                    zip.closeEntry()
                                }
                                customAssetMap[alias] = entryPath
                                portableCustomAssets[alias] = entryPath
                            }
                        }
                    }

                    // 4. Imagens diretas de camadas LayerType.IMAGE
                    for (node in allNodes) {
                        if (node.type == LayerType.IMAGE && node.imageUri.isNotBlank()) {
                            val isAlias = project.customAssets.containsKey(node.imageUri) ||
                                project.customAssets.containsKey(node.imageUri.lowercase())
                            if (!isAlias && !layerImageMap.containsKey(node.id)) {
                                val stream = openInputStreamAny(ctx, node.imageUri)
                                if (stream != null) {
                                    val ext = resolveAssetExtension(ctx, node.imageUri)
                                    val safeId = node.id.replace(Regex("[^A-Za-z0-9._-]"), "_")
                                    val entryPath = "layer_assets/layer_$safeId.$ext"
                                    stream.use { input ->
                                        zip.putNextEntry(ZipEntry(entryPath))
                                        input.copyTo(zip)
                                        zip.closeEntry()
                                    }
                                    layerImageMap[node.id] = entryPath
                                }
                            }
                        }
                    }

                    // 5. Metadados do pacote + theme.json / widget.json portáteis
                    val bundle = PrismBundleManifest(
                        version = 2,
                        packageType = if (project.isWidget) "WIDGET" else "WALLPAPER",
                        isWidget = project.isWidget,
                        widgetAspect = project.widgetAspect,
                        title = cleanTitle,
                        hasFolder = !project.folderUri.isNullOrBlank(),
                        media = packagedMedia,
                        fontMap = fontMap,
                        customAssetMap = customAssetMap,
                        layerImageMap = layerImageMap
                    )
                    zip.putNextEntry(ZipEntry("bundle.json"))
                    zip.write(json.encodeToString(PrismBundleManifest.serializer(), bundle).toByteArray(Charsets.UTF_8))
                    zip.closeEntry()

                    val portableProject = project.copy(
                        title = cleanTitle,
                        folderUri = null,
                        imageUri = null,
                        customAssets = portableCustomAssets
                    )
                    val projectJsonBytes = json.encodeToString(Project.serializer(), portableProject).toByteArray(Charsets.UTF_8)
                    zip.putNextEntry(ZipEntry("theme.json"))
                    zip.write(projectJsonBytes)
                    zip.closeEntry()

                    if (project.isWidget) {
                        zip.putNextEntry(ZipEntry("widget.json"))
                        zip.write(projectJsonBytes)
                        zip.closeEntry()
                    }
                    zip.finish()
                }
            } ?: error("Cannot open export stream")
            true
        }.getOrDefault(false)
    }

    /**
     * Backup completo: cada view e widget vira um .prism completo (mídia, fontes, ativos) dentro de
     * um único arquivo. Restaurar reaproveita o importador de pacotes, então nada fica de fora.
     */
    suspend fun exportBackup(ctx: Context, projects: List<Project>, outputUri: Uri): BackupResult = withContext(Dispatchers.IO) {
        val workDir = File(ctx.cacheDir, "backup_export").apply { deleteRecursively(); mkdirs() }
        val failed = ArrayList<String>()
        val entries = ArrayList<BackupEntry>(projects.size)
        try {
            val out = ctx.contentResolver.openOutputStream(outputUri) ?: return@withContext BackupResult(0, projects.map { it.title })
            out.use { rawOut ->
                ZipOutputStream(rawOut).use { zip ->
                    // Cada .prism já vem comprimido: guardar sem recomprimir economiza CPU e bateria.
                    zip.setLevel(Deflater.NO_COMPRESSION)
                    projects.forEachIndexed { idx, project ->
                        val suffix = if (project.isWidget) ".widget.prism" else ".prism"
                        val name = "%03d_%s%s".format(idx, sanitizeArchiveFileName(project.title), suffix)
                        val tmp = File(workDir, name)
                        val ok = exportPackage(ctx, project, Uri.fromFile(tmp)) && tmp.length() > 0
                        if (ok) {
                            zip.putNextEntry(ZipEntry("projects/$name"))
                            tmp.inputStream().use { it.copyTo(zip) }
                            zip.closeEntry()
                            entries += BackupEntry(file = "projects/$name", title = project.title, isWidget = project.isWidget)
                        } else {
                            failed += project.title
                        }
                        tmp.delete()
                    }
                    zip.putNextEntry(ZipEntry(BACKUP_MANIFEST))
                    val manifest = BackupManifest(version = 1, createdAt = System.currentTimeMillis(), entries = entries)
                    zip.write(json.encodeToString(BackupManifest.serializer(), manifest).toByteArray(Charsets.UTF_8))
                    zip.closeEntry()
                    zip.finish()
                }
            }
            BackupResult(entries.size, failed)
        } catch (e: java.io.IOException) {
            android.util.Log.w("PrismPackage", "Backup falhou", e)
            BackupResult(0, projects.map { it.title })
        } finally {
            workDir.deleteRecursively()
        }
    }

    /** Lê um backup completo e devolve os projetos prontos para salvar (ids novos, ativos extraídos). */
    suspend fun readBackup(ctx: Context, uri: Uri): List<Project>? = withContext(Dispatchers.IO) {
        val workDir = File(ctx.cacheDir, "backup_restore").apply { deleteRecursively(); mkdirs() }
        try {
            val input = ctx.contentResolver.openInputStream(uri) ?: return@withContext null
            val restored = ArrayList<Project>()
            var sawManifest = false
            ZipInputStream(BufferedInputStream(input, 64 * 1024)).use { zis ->
                var entry: ZipEntry? = zis.nextEntry
                while (entry != null) {
                    val rel = entry.name.replace('\\', '/').trimStart('/')
                    if (!entry.isDirectory && rel.split('/').none { it == ".." }) {
                        if (rel == BACKUP_MANIFEST) {
                            sawManifest = true
                        } else if (rel.startsWith("projects/") && rel.endsWith(".prism", ignoreCase = true)) {
                            val fileName = File(rel).name.replace(Regex("[^A-Za-z0-9._-]"), "_")
                            val tmp = File(workDir, fileName)
                            if (copyBoundedToFile(zis, tmp, 1024L * 1024 * 1024)) {
                                importFromDocument(ctx, Uri.fromFile(tmp))?.let { restored += it }
                            }
                            tmp.delete()
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
            if (!sawManifest && restored.isEmpty()) null else restored
        } catch (e: java.io.IOException) {
            android.util.Log.w("PrismPackage", "Restauração falhou", e)
            null
        } finally {
            workDir.deleteRecursively()
        }
    }

    suspend fun importFromDocument(ctx: Context, uri: Uri): Project? = withContext(Dispatchers.IO) {
        FontManager.init(ctx)
        runCatching {
            val docName = queryDisplayName(ctx, uri).orEmpty()
            val nameHintWidget = ".widget." in docName.lowercase() || ".widget." in uri.toString().lowercase()
            val rawStream = ctx.contentResolver.openInputStream(uri) ?: return@withContext null
            BufferedInputStream(rawStream, 16 * 1024).use { bis ->
                bis.mark(8)
                val header = ByteArray(4)
                val read = bis.read(header)
                bis.reset()

                val isZip = read >= 4 &&
                    header[0] == 0x50.toByte() &&
                    header[1] == 0x4B.toByte() &&
                    (header[2] == 0x03.toByte() || header[2] == 0x05.toByte() || header[2] == 0x07.toByte())

                if (!isZip) {
                    val rawJson = bis.bufferedReader().readText()
                    val imported = json.decodeFromString(Project.serializer(), rawJson).migrated()
                    val isW = imported.isWidget || nameHintWidget
                    return@withContext imported.copy(
                        id = UUID.randomUUID().toString(),
                        sourceId = imported.sourceId ?: imported.id,
                        isWidget = isW,
                        title = imported.title.trim().ifBlank { if (isW) "Prism Widget" else "Default Screen" },
                        layers = imported.layers.map { remapImportedLayer(it, emptyMap(), emptyMap(), emptyMap(), emptyMap()) }
                    )
                }

                val newThemeId = UUID.randomUUID().toString()
                val themeDir = File(File(ctx.filesDir, "imported_themes").apply { mkdirs() }, newThemeId).apply { mkdirs() }
                var importSucceeded = false
                try {
                val assetsDir = File(themeDir, "assets").apply { mkdirs() }
                val customAssetsDir = File(themeDir, "custom_assets").apply { mkdirs() }
                val layerAssetsDir = File(themeDir, "layer_assets").apply { mkdirs() }
                val customFontsDir = FontManager.customFontsDir(ctx)

                var themeJsonText: String? = null
                var sawWidgetJson = nameHintWidget
                var bundleManifest: PrismBundleManifest? = null
                val extractedFonts = HashMap<String, String>()
                val extractedAssets = LinkedHashMap<String, File>()
                val extractedCustomAssets = LinkedHashMap<String, File>()
                val extractedLayerAssets = LinkedHashMap<String, File>()

                ZipInputStream(bis).use { zis ->
                    var entry: ZipEntry? = zis.nextEntry
                    while (entry != null) {
                        if (!entry.isDirectory) {
                            val rel = entry.name.replace('\\', '/').trimStart('/')
                            val hasTraversal = rel.split('/').any { it == ".." }
                            if (!hasTraversal) {
                                val fileName = File(rel).name.replace(Regex("[^A-Za-z0-9._-]"), "_")
                                when {
                                    rel == "widget.json" || rel.endsWith("/widget.json") -> {
                                        sawWidgetJson = true
                                        themeJsonText = readBoundedBytes(zis, 2 * 1024 * 1024)?.toString(Charsets.UTF_8)
                                    }
                                    (rel == "theme.json" || rel.endsWith("/theme.json")) -> {
                                        if (themeJsonText == null) themeJsonText = readBoundedBytes(zis, 2 * 1024 * 1024)?.toString(Charsets.UTF_8)
                                    }
                                    rel == "bundle.json" || rel.endsWith("/bundle.json") -> {
                                        val bText = readBoundedBytes(zis, 2 * 1024 * 1024)?.toString(Charsets.UTF_8)
                                        if (bText != null) {
                                            bundleManifest = runLogging("PrismPackage") { json.decodeFromString(PrismBundleManifest.serializer(), bText) }
                                        }
                                    }
                                    ("/fonts/" in "/$rel") || rel.endsWith(".ttf", true) || rel.endsWith(".otf", true) -> {
                                        val tmp = File(customFontsDir, "$fileName.tmp")
                                        val okCopy = copyBoundedToFile(zis, tmp, 32 * 1024 * 1024)
                                        if (okCopy && runLogging("PrismPackage") { Typeface.Builder(tmp).build() } != null) {
                                            val dst = File(customFontsDir, fileName)
                                            if (!tmp.renameTo(dst)) { tmp.copyTo(dst, overwrite = true); tmp.delete() }
                                            val fontId = "custom:$fileName"
                                            FontManager.invalidateFontCache(fontId)
                                            extractedFonts[rel] = fontId
                                            extractedFonts[fileName] = fontId
                                        } else {
                                            tmp.delete()
                                        }
                                    }
                                    rel.startsWith("custom_assets/") || "/custom_assets/" in "/$rel" -> {
                                        val dst = File(customAssetsDir, fileName)
                                        if (copyBoundedToFile(zis, dst, 64 * 1024 * 1024)) {
                                            extractedCustomAssets[rel] = dst
                                            extractedCustomAssets[fileName] = dst
                                        } else dst.delete()
                                    }
                                    rel.startsWith("layer_assets/") || "/layer_assets/" in "/$rel" -> {
                                        val dst = File(layerAssetsDir, fileName)
                                        if (copyBoundedToFile(zis, dst, 64 * 1024 * 1024)) {
                                            extractedLayerAssets[rel] = dst
                                            extractedLayerAssets[fileName] = dst
                                        } else dst.delete()
                                    }
                                    ("/assets/" in "/$rel") || isMediaFileName(fileName) -> {
                                        val dst = File(assetsDir, fileName)
                                        if (copyBoundedToFile(zis, dst, 200 * 1024 * 1024)) {
                                            extractedAssets[rel] = dst
                                            extractedAssets[fileName] = dst
                                        } else dst.delete()
                                    }
                                }
                            }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }

                val parsedProject = themeJsonText?.let {
                    runLogging("PrismPackage") { json.decodeFromString(Project.serializer(), it).migrated() }
                } ?: return@withContext null

                assembleImportedProject(
                    newThemeId = newThemeId,
                    baseProject = parsedProject,
                    bundleManifest = bundleManifest,
                    sawWidgetJson = sawWidgetJson,
                    extractedFonts = extractedFonts,
                    extractedAssets = extractedAssets,
                    extractedCustomAssets = extractedCustomAssets,
                    extractedLayerAssets = extractedLayerAssets,
                    assetsDir = assetsDir
                ).also { importSucceeded = true }
                } finally {
                    if (!importSucceeded) runCatching { themeDir.deleteRecursively() }
                }
            }
        }.getOrNull()
    }

    suspend fun importFromFolder(ctx: Context, treeUri: Uri): Project? = withContext(Dispatchers.IO) {
        FontManager.init(ctx)
        runCatching {
            val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val newThemeId = UUID.randomUUID().toString()
            val themeDir = File(File(ctx.filesDir, "imported_themes").apply { mkdirs() }, newThemeId).apply { mkdirs() }
            val assetsDir = File(themeDir, "assets").apply { mkdirs() }
            val customAssetsDir = File(themeDir, "custom_assets").apply { mkdirs() }
            val layerAssetsDir = File(themeDir, "layer_assets").apply { mkdirs() }
            val customFontsDir = FontManager.customFontsDir(ctx)

            var themeJsonText: String? = null
            var sawWidgetJson = ".widget" in treeUri.toString().lowercase()
            var bundleManifest: PrismBundleManifest? = null
            val extractedFonts = HashMap<String, String>()
            val extractedAssets = LinkedHashMap<String, File>()
            val extractedCustomAssets = LinkedHashMap<String, File>()
            val extractedLayerAssets = LinkedHashMap<String, File>()

            val queue = ArrayDeque<Pair<String, String>>()
            queue.add(rootDocId to "")

            while (queue.isNotEmpty()) {
                val (docId, relPrefix) = queue.removeFirst()
                val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)
                ctx.contentResolver.query(
                    childrenUri,
                    arrayOf(
                        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                        DocumentsContract.Document.COLUMN_MIME_TYPE
                    ),
                    null, null, null
                )?.use { cursor ->
                    val idIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val nameIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val mimeIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
                    while (cursor.moveToNext()) {
                        val childId = cursor.getString(idIdx)
                        val name = cursor.getString(nameIdx) ?: continue
                        val mime = cursor.getString(mimeIdx) ?: ""
                        val rel = if (relPrefix.isEmpty()) name else "$relPrefix/$name"
                        if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                            queue.add(childId to rel)
                            continue
                        }
                        val fileUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, childId)
                        val safeName = name.replace(Regex("[^A-Za-z0-9._-]"), "_")
                        when {
                            name == "widget.json" -> {
                                sawWidgetJson = true
                                themeJsonText = ctx.contentResolver.openInputStream(fileUri)?.bufferedReader()?.use { it.readText() }
                            }
                            name == "theme.json" -> {
                                if (themeJsonText == null) {
                                    themeJsonText = ctx.contentResolver.openInputStream(fileUri)?.bufferedReader()?.use { it.readText() }
                                }
                            }
                            themeJsonText == null && name.endsWith(".json", true) && name != "bundle.json" -> {
                                themeJsonText = ctx.contentResolver.openInputStream(fileUri)?.bufferedReader()?.use { it.readText() }
                            }
                            name == "bundle.json" -> {
                                val bText = ctx.contentResolver.openInputStream(fileUri)?.bufferedReader()?.use { it.readText() }
                                if (bText != null) {
                                    bundleManifest = runLogging("PrismPackage") { json.decodeFromString(PrismBundleManifest.serializer(), bText) }
                                }
                            }
                            ("/fonts/" in "/$rel") || name.endsWith(".ttf", true) || name.endsWith(".otf", true) -> {
                                val dst = File(customFontsDir, safeName)
                                ctx.contentResolver.openInputStream(fileUri)?.use { input ->
                                    dst.outputStream().use { output -> input.copyTo(output) }
                                }
                                if (runLogging("PrismPackage") { Typeface.Builder(dst).build() } != null) {
                                    val fontId = "custom:$safeName"
                                    extractedFonts[rel] = fontId
                                    extractedFonts[safeName] = fontId
                                } else {
                                    dst.delete()
                                }
                            }
                            rel.startsWith("custom_assets/") || "/custom_assets/" in "/$rel" -> {
                                val dst = File(customAssetsDir, safeName)
                                ctx.contentResolver.openInputStream(fileUri)?.use { input ->
                                    dst.outputStream().use { output -> input.copyTo(output) }
                                }
                                extractedCustomAssets[rel] = dst
                                extractedCustomAssets[safeName] = dst
                            }
                            rel.startsWith("layer_assets/") || "/layer_assets/" in "/$rel" -> {
                                val dst = File(layerAssetsDir, safeName)
                                ctx.contentResolver.openInputStream(fileUri)?.use { input ->
                                    dst.outputStream().use { output -> input.copyTo(output) }
                                }
                                extractedLayerAssets[rel] = dst
                                extractedLayerAssets[safeName] = dst
                            }
                            ("/assets/" in "/$rel") || mime.startsWith("image/") || mime.startsWith("video/") || isMediaFileName(name) -> {
                                val dst = File(assetsDir, safeName)
                                ctx.contentResolver.openInputStream(fileUri)?.use { input ->
                                    dst.outputStream().use { output -> input.copyTo(output) }
                                }
                                extractedAssets[rel] = dst
                                extractedAssets[safeName] = dst
                            }
                        }
                    }
                }
            }

            val parsedProject = themeJsonText?.let {
                runLogging("PrismPackage") { json.decodeFromString(Project.serializer(), it).migrated() }
            } ?: return@withContext null

            assembleImportedProject(
                newThemeId = newThemeId,
                baseProject = parsedProject,
                bundleManifest = bundleManifest,
                sawWidgetJson = sawWidgetJson,
                extractedFonts = extractedFonts,
                extractedAssets = extractedAssets,
                extractedCustomAssets = extractedCustomAssets,
                extractedLayerAssets = extractedLayerAssets,
                assetsDir = assetsDir
            )
        }.getOrNull()
    }

    private fun assembleImportedProject(
        newThemeId: String,
        baseProject: Project,
        bundleManifest: PrismBundleManifest?,
        sawWidgetJson: Boolean,
        extractedFonts: Map<String, String>,
        extractedAssets: Map<String, File>,
        extractedCustomAssets: Map<String, File>,
        extractedLayerAssets: Map<String, File>,
        assetsDir: File
    ): Project {
        val resolvedIsWidget = sawWidgetJson ||
            bundleManifest?.isWidget == true ||
            bundleManifest?.packageType.equals("WIDGET", ignoreCase = true) ||
            baseProject.isWidget
        val resolvedAspect = (bundleManifest?.widgetAspect?.takeIf { it > 0f } ?: baseProject.widgetAspect).coerceIn(com.example.prismlock.model.WIDGET_ASPECT_MIN, com.example.prismlock.model.WIDGET_ASPECT_MAX)

        val remappedLayers = baseProject.layers.map { node ->
            remapImportedLayer(
                node = node,
                bundleFontMap = bundleManifest?.fontMap.orEmpty(),
                extractedFonts = extractedFonts,
                layerImageMap = bundleManifest?.layerImageMap.orEmpty(),
                extractedLayerAssets = extractedLayerAssets
            )
        }

        val assetFiles = extractedAssets.values.distinctBy { it.absolutePath }.filter { it.isFile }.sortedBy { it.name.lowercase() }
        val newOverrides = LinkedHashMap<String, Boolean>(baseProject.depthOverrides)
        val newTrims = LinkedHashMap(baseProject.videoTrims)
        bundleManifest?.media?.forEach { item ->
            val target = extractedAssets[item.entryPath] ?: extractedAssets[File(item.entryPath).name]
            target?.let { dst ->
                newOverrides[dst.name] = item.depthEnabled
                baseProject.videoTrims[item.originalKey]?.let { newTrims[dst.name] = it }
            }
        }

        val restoredCustomAssets = LinkedHashMap<String, String>()
        baseProject.customAssets.forEach { (alias, spec) ->
            if (Icons.isSvgAsset(spec)) {
                restoredCustomAssets[alias] = spec
            } else {
                val mappedPath = bundleManifest?.customAssetMap?.get(alias) ?: spec
                val file = extractedCustomAssets[mappedPath] ?: extractedCustomAssets[File(mappedPath).name]
                if (file != null) {
                    restoredCustomAssets[alias] = Uri.fromFile(file).toString()
                }
            }
        }
        bundleManifest?.customAssetMap?.forEach { (alias, relPath) ->
            if (!restoredCustomAssets.containsKey(alias)) {
                val file = extractedCustomAssets[relPath] ?: extractedCustomAssets[File(relPath).name]
                if (file != null) {
                    restoredCustomAssets[alias] = Uri.fromFile(file).toString()
                }
            }
        }

        val (restoredFolderUri, restoredImageUri) = when {
            assetFiles.size > 1 || (bundleManifest?.hasFolder == true && assetFiles.isNotEmpty()) -> {
                Uri.fromFile(assetsDir).toString() to null
            }
            assetFiles.size == 1 -> {
                null to Uri.fromFile(assetFiles.first()).toString()
            }
            else -> null to null
        }

        return baseProject.copy(
            id = newThemeId,
            sourceId = baseProject.sourceId ?: baseProject.id,
            title = (bundleManifest?.title ?: baseProject.title).trim().ifBlank { if (resolvedIsWidget) "Prism Widget" else "Default Screen" },
            isWidget = resolvedIsWidget,
            widgetAspect = resolvedAspect,
            layers = remappedLayers,
            folderUri = restoredFolderUri,
            imageUri = restoredImageUri,
            depthOverrides = newOverrides,
            videoTrims = newTrims,
            customAssets = restoredCustomAssets
        )
    }

    private fun remapImportedLayer(
        node: LayerNode,
        bundleFontMap: Map<String, String>,
        extractedFonts: Map<String, String>,
        layerImageMap: Map<String, String>,
        extractedLayerAssets: Map<String, File>
    ): LayerNode {
        val newId = UUID.randomUUID().toString()
        val bundlePath = bundleFontMap[node.font]
        val mappedFont = when {
            bundlePath != null -> {
                extractedFonts[bundlePath]
                    ?: extractedFonts[File(bundlePath).name]
                    ?: node.font
            }
            node.font.startsWith("file:") -> {
                val fName = node.font.removePrefix("file:")
                extractedFonts["fonts/$fName"] ?: extractedFonts[fName] ?: node.font
            }
            node.font.startsWith("custom:") -> {
                val fName = node.font.removePrefix("custom:")
                extractedFonts["fonts/$fName"] ?: extractedFonts[fName] ?: node.font
            }
            else -> node.font
        }
        val mappedImgRel = layerImageMap[node.id]
        val layerAssetFile = when {
            mappedImgRel != null -> extractedLayerAssets[mappedImgRel] ?: extractedLayerAssets[File(mappedImgRel).name]
            node.imageUri.startsWith("layer_assets/") -> extractedLayerAssets[node.imageUri] ?: extractedLayerAssets[File(node.imageUri).name]
            else -> null
        }
        val remappedImageUri = layerAssetFile?.let { Uri.fromFile(it).toString() } ?: node.imageUri

        return node.copy(
            id = newId,
            font = mappedFont,
            imageUri = remappedImageUri,
            children = node.children.map {
                remapImportedLayer(it, bundleFontMap, extractedFonts, layerImageMap, extractedLayerAssets)
            }
        )
    }

    private fun queryDisplayName(ctx: Context, uri: Uri): String? = runCatching {
        ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()

    private fun resolveAssetExtension(ctx: Context, uriStr: String): String {
        val pathPart = uriStr.substringBefore('?')
        val fromExt = File(pathPart).extension.lowercase()
        if (fromExt in setOf("png", "jpg", "jpeg", "webp", "heic", "heif", "bmp", "svg")) return fromExt
        val mime = runLogging("PrismPackage") { ctx.contentResolver.getType(Uri.parse(uriStr)) }
        return MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)?.lowercase() ?: "png"
    }

    private fun openInputStreamAny(ctx: Context, uriStr: String): InputStream? = runCatching {
        val uri = Uri.parse(uriStr)
        if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
            File(uri.path!!).takeIf { it.isFile && it.canRead() }?.inputStream()
        } else {
            ctx.contentResolver.openInputStream(uri)
        }
    }.getOrNull()

    private fun safeMediaName(ctx: Context, uriStr: String, origKey: String, idx: Int): String {
        val cleanBase = origKey.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val extFromKey = File(cleanBase).extension.lowercase()
        val ext = if (extFromKey.isNotBlank()) {
            extFromKey
        } else {
            val mime = runLogging("PrismPackage") { ctx.contentResolver.getType(Uri.parse(uriStr)) }
            MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)?.lowercase()
                ?: if (WallpaperCarousel.isVideoUri(ctx, uriStr)) "mp4" else "jpg"
        }
        val baseWithoutExt = cleanBase.substringBeforeLast('.', cleanBase).ifBlank { "media" }
        return "media_${idx}_${baseWithoutExt}.$ext"
    }

    private fun readBoundedBytes(input: InputStream, maxBytes: Int): ByteArray? {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        var total = 0
        while (true) {
            val n = input.read(buf)
            if (n <= 0) break
            total += n
            if (total > maxBytes) return null
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }

    private fun copyBoundedToFile(input: InputStream, dst: File, maxBytes: Long): Boolean {
        var total = 0L
        val buf = ByteArray(32 * 1024)
        dst.outputStream().use { out ->
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                total += n
                if (total > maxBytes) return false
                out.write(buf, 0, n)
            }
        }
        return true
    }

    private fun isMediaFileName(name: String): Boolean {
        val ext = File(name).extension.lowercase()
        return ext in setOf("jpg", "jpeg", "png", "webp", "heic", "heif", "bmp", "mp4", "webm", "mkv", "mov", "m4v")
    }
}
