package com.example.prismlock.ui

import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons as MIcons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.automirrored.rounded.NoteAdd
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesomeMotion
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LibraryAddCheck
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.zIndex
import com.example.prismlock.data.Env
import com.example.prismlock.data.EnvProvider
import com.example.prismlock.engine.Dynamic
import com.example.prismlock.engine.FontManager
import com.example.prismlock.engine.Icons
import com.example.prismlock.engine.KustomFormulaEngine
import com.example.prismlock.engine.LaunchableApp
import com.example.prismlock.engine.LiquidGlassRenderer
import com.example.prismlock.engine.TouchActionExecutor
import com.example.prismlock.engine.WallpaperBaker
import com.example.prismlock.SaveState
import com.example.prismlock.model.Align
import com.example.prismlock.model.Anchor
import com.example.prismlock.model.Blend
import com.example.prismlock.model.Cond
import com.example.prismlock.model.Dir
import com.example.prismlock.model.Fill
import com.example.prismlock.model.Glass
import com.example.prismlock.model.GlobalType
import com.example.prismlock.model.GlobalVar
import com.example.prismlock.model.GradientKind
import com.example.prismlock.model.LayerNode
import com.example.prismlock.model.LayerType
import com.example.prismlock.model.Presets
import com.example.prismlock.model.Project
import com.example.prismlock.model.ShapeKind
import com.example.prismlock.model.TouchAction
import com.example.prismlock.model.TouchActionType
import com.example.prismlock.model.copyDeep
import com.example.prismlock.model.find
import com.example.prismlock.model.ungroupStack
import com.example.prismlock.model.topLevelOf
import com.example.prismlock.model.removeAll
import com.example.prismlock.model.isRoot
import com.example.prismlock.model.insertSmart
import com.example.prismlock.model.groupIntoStack
import com.example.prismlock.model.duplicateAll
import com.example.prismlock.model.aligned
import com.example.prismlock.model.distributed
import com.example.prismlock.model.flipped
import com.example.prismlock.model.mapAll
import com.example.prismlock.model.matchedSize
import com.example.prismlock.model.mixedProperties
import com.example.prismlock.model.withStyleOf
import com.example.prismlock.model.flatten
import com.example.prismlock.model.insertAfter
import com.example.prismlock.model.isAboveSubject
import com.example.prismlock.model.mapNode
import com.example.prismlock.model.move
import com.example.prismlock.model.parentOf
import com.example.prismlock.model.removeNode
import com.example.prismlock.model.setAboveSubject
import com.example.prismlock.wallpaper.WallpaperCarousel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import kotlin.math.roundToInt

private enum class StudioTab(val label: String) {
    LAYERS("Camadas"),
    CONTENT("Conteúdo"),
    SHAPE_FONT("Forma & Fonte"),
    GLASS_COLOR("Cor & Material"),
    POSITION_TOUCH("Posição & Toque")
}

/** Ajustes do projeto inteiro, separados das abas do item selecionado. */
private enum class ProjectContextPanel {
    BACKGROUND,
    MOTION,
    DATA
}

internal fun anchorLabel(a: Anchor): String = when (a) {
    Anchor.TOP_LEFT -> "Topo Esquerda"
    Anchor.TOP_CENTER -> "Topo Centro"
    Anchor.TOP_RIGHT -> "Topo Direita"
    Anchor.CENTER_LEFT -> "Centro Esquerda"
    Anchor.CENTER -> "Centro"
    Anchor.CENTER_RIGHT -> "Centro Direita"
    Anchor.BOTTOM_LEFT -> "Base Esquerda"
    Anchor.BOTTOM_CENTER -> "Base Centro"
    Anchor.BOTTOM_RIGHT -> "Base Direita"
}

internal fun condLabel(c: Cond): String = when (c) {
    Cond.ALWAYS -> "Sempre"
    Cond.LOCK_ONLY -> "Apenas Bloqueio"
    Cond.HOME_ONLY -> "Apenas Início"
    Cond.CHARGING -> "Carregando"
    Cond.NOT_CHARGING -> "Na Bateria"
    Cond.LOW_BATTERY -> "Bateria Baixa"
    Cond.DAY -> "Durante o Dia"
    Cond.NIGHT -> "À Noite"
}

internal fun blendLabel(b: Blend): String = when (b) {
    Blend.NORMAL -> "Normal"
    Blend.MULTIPLY -> "Multiplicar"
    Blend.SCREEN -> "Tela"
    Blend.OVERLAY -> "Sobrepor"
    Blend.DARKEN -> "Escurecer"
    Blend.LIGHTEN -> "Clarear"
    Blend.COLOR_DODGE -> "Subexposição de Cor"
    Blend.COLOR_BURN -> "Superexposição de Cor"
    Blend.SOFT_LIGHT -> "Luz Suave"
    Blend.HARD_LIGHT -> "Luz Dura"
    Blend.DIFFERENCE -> "Diferença"
    Blend.EXCLUSION -> "Exclusão"
    Blend.PLUS -> "Adicionar"
    Blend.HUE -> "Matiz"
    Blend.SATURATION -> "Saturação"
    Blend.COLOR -> "Cor"
    Blend.LUMINOSITY -> "Luminosidade"
}

internal fun gradientLabel(g: GradientKind): String = when (g) {
    GradientKind.LINEAR -> "Linear"
    GradientKind.RADIAL -> "Radial"
    GradientKind.SWEEP -> "Circular"
}

internal fun shapeLabel(s: ShapeKind): String = when (s) {
    ShapeKind.RECT -> "Retângulo"
    ShapeKind.CIRCLE -> "Círculo"
    ShapeKind.LINE -> "Linha"
    ShapeKind.BAR -> "Barra"
    ShapeKind.RING -> "Anel"
    ShapeKind.SIGNAL -> "Sinal"
}

internal fun dirLabel(d: Dir): String = when (d) {
    Dir.VERTICAL -> "Vertical"
    Dir.HORIZONTAL -> "Horizontal"
}

internal fun alignLabel(a: Align): String = when (a) {
    Align.START -> "Esquerda"
    Align.CENTER -> "Centro"
    Align.END -> "Direita"
}

internal fun iconLabel(ic: String): String = Icons.label(ic)

internal fun fontDisplayLabel(f: String): String = when (f) {
    "sans-serif" -> "Sans Padrão"
    "sans-serif-light" -> "Sans Leve"
    "sans-serif-condensed" -> "Sans Condensada"
    "sans-serif-medium" -> "Sans Média"
    "serif" -> "Serifada"
    "monospace" -> "Monoespaçada"
    "cursive" -> "Cursiva"
    "casual" -> "Casual"
    "serif-monospace" -> "Mono Serifada"
    else -> FontManager.label(f)
}

@Composable
fun StudioScreen(
    renderer: LiquidGlassRenderer,
    project: Project,
    selectedId: String?,
    bgBitmap: Bitmap?,
    depthBitmap: Bitmap?,
    activePreviewUri: String?,
    importedFonts: List<String>,
    wallPalette: List<Int>,
    env: Env,
    onSelectLayer: (String?) -> Unit,
    onUpdateLayer: (String, (LayerNode) -> LayerNode) -> Unit,
    onUpdateSelected: ((LayerNode) -> LayerNode) -> Unit,
    onStageProject: (Project) -> Unit,
    onCommitProject: (Project) -> Unit,
    onFlushSave: () -> Unit,
    onBack: () -> Unit,
    onRenameTheme: (String) -> Unit,
    onSaveExplicit: () -> Unit,
    onSaveAsNew: (String) -> Unit,
    onApply: () -> Unit,
    onExportFile: () -> Unit,
    onToggleDepth: (String, Boolean) -> Unit,
    onSelectPreview: (String, Int) -> Unit,
    onPickFolder: () -> Unit,
    onPickImage: () -> Unit,
    onPickImageFile: () -> Unit = {},
    onClearWallpaper: () -> Unit = {},
    onImportFont: () -> Unit,
    hasFontFolder: Boolean = false,
    onPickFontFolder: () -> Unit = {},
    onRefreshFontFolder: (Boolean) -> Unit = {},
    onImportSvg: () -> Unit,
    onPickLayerImage: () -> Unit = {},
    onAddCustomAsset: (String) -> Unit = {},
    onBokehDragStateChange: (Boolean) -> Unit = {},
    canUndo: Boolean = false,
    canRedo: Boolean = false,
    onUndo: () -> Unit = {},
    onRedo: () -> Unit = {},
    onNextWallpaper: (() -> Unit)? = null,
    saveState: SaveState = SaveState.Idle,
    onReplaceSvg: () -> Unit = {},
    onRetrySave: () -> Unit = {}
) {
    val ctx = LocalContext.current
    var tab by remember(project.id) { mutableStateOf(StudioTab.LAYERS) }
    var activeContextPanel by remember(project.id) { mutableStateOf<ProjectContextPanel?>(null) }
    var fullView by remember(project.id) { mutableStateOf(false) }
    var multiMode by remember(project.id) { mutableStateOf(false) }
    var showDictionary by remember(project.id) { mutableStateOf(false) }
    val unlockAnim = remember(project.id) { androidx.compose.animation.core.Animatable(0f) }
    val unlockTestScope = rememberCoroutineScope()
    val unlockAnimating by remember(unlockAnim) { androidx.compose.runtime.derivedStateOf { unlockAnim.value > 0f } }
    androidx.activity.compose.BackHandler(enabled = fullView) { fullView = false }
    androidx.activity.compose.BackHandler(enabled = multiMode && !fullView) { multiMode = false }
    val hostView = androidx.compose.ui.platform.LocalView.current
    DisposableEffect(fullView) {
        val window = (hostView.context as? android.app.Activity)?.window
        val controller = window?.let { androidx.core.view.WindowCompat.getInsetsController(it, hostView) }
        if (fullView && controller != null) {
            controller.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            if (fullView) controller?.show(androidx.core.view.WindowInsetsCompat.Type.systemBars())
        }
    }
    val globalsMap = remember(project.globals) { project.globalsMap() }
    var multiIdsRaw by remember(project.id) { mutableStateOf(emptySet<String>()) }
    val multiIds = remember(multiIdsRaw, project.layers) {
        multiIdsRaw.filterTo(LinkedHashSet()) { project.layers.find(it) != null }
    }
    val canvasProbe = remember(project.id) { CanvasProbe() }
    val selectSingle: (String?) -> Unit = { id ->
        multiIdsRaw = emptySet()
        onSelectLayer(id)
    }
    val toggleMulti: (String) -> Unit = { id ->
        val base = if (multiIds.isEmpty()) setOfNotNull(selectedId) else multiIds
        val next = if (id in base) base - id else base + id
        multiIdsRaw = if (next.size <= 1) emptySet() else next
        onSelectLayer(if (id in next) id else next.lastOrNull())
    }
    var styleClipboard by remember { mutableStateOf<LayerNode?>(null) }
    val latestProject by rememberUpdatedState(project)
    val latestMulti by rememberUpdatedState(multiIds)
    /** Edição das abas do item: com vários selecionados, a mesma mudança vai para todos (um passo no desfazer). */
    val updateTargets: ((LayerNode) -> LayerNode) -> Unit = { f ->
        val targets = latestMulti
        if (targets.size > 1) {
            onStageProject(latestProject.copy(layers = latestProject.layers.mapAll(targets, f)))
        } else {
            onUpdateSelected(f)
        }
    }
    fun commitLayers(next: List<LayerNode>) {
        if (next != latestProject.layers) onCommitProject(latestProject.copy(layers = next))
    }
    var layerClipboard by remember { mutableStateOf<List<LayerNode>>(emptyList()) }
    var renamingLayer by remember(project.id) { mutableStateOf<LayerNode?>(null) }
    var formulaLayer by remember(project.id) { mutableStateOf<LayerNode?>(null) }
    var deletedLabel by remember(project.id) { mutableStateOf<String?>(null) }
    var panelCollapsed by remember(project.id) { mutableStateOf(false) }
    var deletedFocusId by remember(project.id) { mutableStateOf<String?>(null) }
    var pendingReselect by remember(project.id) { mutableStateOf<String?>(null) }
    LaunchedEffect(pendingReselect, project.layers) {
        val id = pendingReselect ?: return@LaunchedEffect
        if (project.layers.find(id) != null) {
            pendingReselect = null
            onSelectLayer(id)
        }
    }
    LaunchedEffect(deletedLabel) {
        if (deletedLabel != null) {
            kotlinx.coroutines.delay(6000)
            deletedLabel = null
        }
    }
    fun runItemAction(action: ItemAction) {
        val p = latestProject
        val sel = p.layers.find(selectedId) ?: return
        val ids = if (latestMulti.size > 1) latestMulti else setOf(sel.id)
        val top = p.layers.topLevelOf(ids)
        val stackUnit = 1080f to 1080f * canvasProbe.baseH / canvasProbe.baseW.coerceAtLeast(1)
        when (action) {
            ItemAction.SELECT_PARENT -> p.layers.parentOf(sel.id)?.let { selectSingle(it.id) }
            ItemAction.LOCK_TOGGLE -> {
                val lock = !sel.locked
                commitLayers(p.layers.mapAll(ids) { it.copy(locked = lock) })
            }
            ItemAction.COPY, ItemAction.CUT -> {
                layerClipboard = top.mapNotNull { p.layers.find(it) }
                if (action == ItemAction.CUT) {
                    commitLayers(p.layers.removeAll(top))
                    selectSingle(null)
                }
                Toast.makeText(ctx, if (action == ItemAction.CUT) "Recortado" else "Copiado", Toast.LENGTH_SHORT).show()
            }
            ItemAction.PASTE -> {
                var layers = p.layers
                val pasted = layerClipboard.map { src ->
                    src.copyDeep().copy(x = (src.x + 0.02f).coerceIn(0f, 1f), y = (src.y + 0.02f).coerceIn(0f, 1f))
                }
                var anchorId: String? = sel.id
                for (n in pasted) {
                    layers = layers.insertSmart(anchorId, n)
                    anchorId = n.id
                }
                commitLayers(layers)
                if (pasted.size > 1) {
                    multiIdsRaw = pasted.mapTo(LinkedHashSet()) { it.id }
                    onSelectLayer(pasted.last().id)
                } else {
                    pasted.firstOrNull()?.let { selectSingle(it.id) }
                }
            }
            ItemAction.DUPLICATE -> {
                val (next, copies) = p.layers.duplicateAll(top)
                commitLayers(next)
                if (copies.size > 1) {
                    multiIdsRaw = copies.toCollection(LinkedHashSet())
                    onSelectLayer(copies.last())
                } else {
                    copies.firstOrNull()?.let { selectSingle(it) }
                }
            }
            ItemAction.RENAME -> renamingLayer = sel
            ItemAction.SELECT_ALL -> {
                val all = p.layers.filter { it.type != LayerType.DEPTH }.mapTo(LinkedHashSet()) { it.id }
                multiMode = true
                multiIdsRaw = all
                onSelectLayer(all.lastOrNull())
            }
            ItemAction.GROUP -> {
                val res = p.layers.groupIntoStack(top, canvasProbe.normBoxes(), stackUnit)
                if (res == null) {
                    Toast.makeText(ctx, "Para agrupar, escolha itens do mesmo nível", Toast.LENGTH_SHORT).show()
                } else {
                    commitLayers(res.first)
                    multiMode = false
                    selectSingle(res.second)
                }
            }
            ItemAction.UNGROUP -> {
                commitLayers(p.layers.ungroupStack(sel.id, canvasProbe.normBoxes()))
                selectSingle(null)
            }
            ItemAction.FORWARD, ItemAction.BACKWARD -> {
                var layers = p.layers
                val sign = if (action == ItemAction.FORWARD) 1 else -1
                for (id in top) layers = layers.move(id, if (layers.isRoot(id)) sign else -sign)
                commitLayers(layers)
            }
            ItemAction.COPY_STYLE -> {
                styleClipboard = sel
                Toast.makeText(ctx, "Estilo copiado", Toast.LENGTH_SHORT).show()
            }
            ItemAction.PASTE_STYLE -> styleClipboard?.let { src -> commitLayers(p.layers.mapAll(ids) { it.withStyleOf(src) }) }
            ItemAction.EDIT_FORMULA -> formulaLayer = sel
            ItemAction.REPLACE_SVG -> onReplaceSvg()
            ItemAction.REPLACE_IMAGE -> onPickLayerImage()
            ItemAction.DELETE -> {
                deletedLabel = if (top.size > 1) "${top.size} itens excluídos" else "\"${sel.name}\" excluído"
                deletedFocusId = sel.id
                commitLayers(p.layers.removeAll(top))
                multiMode = false
                selectSingle(null)
            }
        }
    }
    var showOverflowMenu by remember(project.id) { mutableStateOf(false) }
    var showRenameDialog by remember(project.id) { mutableStateOf(false) }
    var showSaveAsDialog by remember(project.id) { mutableStateOf(false) }
    var showPresetsModal by remember(project.id) { mutableStateOf(false) }
    var pendingPreset by remember(project.id) { mutableStateOf<Pair<String, () -> List<LayerNode>>?>(null) }
    var isActivelyDraggingLayer by remember(project.id) { mutableStateOf(false) }
    var blurRefreshTick by remember(project.id) { mutableIntStateOf(0) }
    var liveSensorPreview by remember(project.id) { mutableStateOf(false) }
    val previewMotionSource = remember(ctx) { com.example.prismlock.wallpaper.MotionSource(ctx) }
    val liveMotionOffset by previewMotionSource.offset.collectAsState()
    val sensorActiveNow = !project.isWidget && project.motion.enabled && liveSensorPreview &&
        activeContextPanel == ProjectContextPanel.MOTION
    DisposableEffect(sensorActiveNow, project.motion) {
        if (sensorActiveNow) {
            previewMotionSource.start(project.motion)
        } else {
            previewMotionSource.stop()
        }
        onDispose { previewMotionSource.stop() }
    }
    val onBlurDragStateChange: (Boolean) -> Unit = remember(renderer) {
        { dragging ->
            renderer.interactiveBlur = dragging
            if (!dragging) blurRefreshTick++
        }
    }
    DisposableEffect(renderer) {
        onDispose { renderer.interactiveBlur = false }
    }
    var previewLocked by remember(project.id) { mutableStateOf(true) }
    var testTouchMode by remember(project.id) { mutableStateOf(false) }
    val chromeAlpha by animateFloatAsState(
        targetValue = if (isActivelyDraggingLayer) 0f else 1f,
        animationSpec = tween(180),
        label = "EditorChromeAlpha"
    )

    val selected = project.layers.find(selectedId)

    fun runLayerTouch(targetNode: LayerNode) {
        TouchActionExecutor.execute(
            ctx = ctx,
            node = targetNode,
            project = project,
            env = env.copy(locked = previewLocked),
            now = LocalDateTime.now(),
            onMutateProject = { updated -> onCommitProject(updated) },
            onNextWallpaper = { onNextWallpaper?.invoke() },
            onFeedback = { msg -> Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show() }
        )
    }

    Box(Modifier.fillMaxSize().background(PrismColors.PureBlack)) {
        if (project.isWidget) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 74.dp, start = 18.dp, end = 18.dp)
                    .aspectRatio(project.widgetAspect.coerceIn(com.example.prismlock.model.WIDGET_ASPECT_MIN, com.example.prismlock.model.WIDGET_ASPECT_MAX))
                    .clip(RoundedCornerShape(28.dp))
                    .border(1.dp, PrismColors.GlassBorderStrong, RoundedCornerShape(28.dp))
            ) {
                InteractiveLockPreview(
                    renderer = renderer,
                    project = project,
                    selectedId = selectedId,
                    bgBitmap = bgBitmap,
                    depthBitmap = depthBitmap,
                    activePreviewUri = activePreviewUri,
                    env = env,
                    previewLocked = false,
                    testTouchMode = testTouchMode && activeContextPanel == null && tab == StudioTab.POSITION_TOUCH,
                    onTriggerLayerTouch = ::runLayerTouch,
                    onSelectLayer = selectSingle,
                    onUpdateLayer = onUpdateLayer,
                    onFlushSave = onFlushSave,
                    onDragStateChange = { isActivelyDraggingLayer = it },
                    blurRefreshTick = blurRefreshTick,
                    multiIds = multiIds,
                    onToggleMulti = toggleMulti,
                    multiSelectMode = multiMode,
                    probe = canvasProbe,
                    modifier = Modifier.fillMaxSize()
                )
            }
        } else {
            if (unlockAnimating && bgBitmap != null && !bgBitmap.isRecycled) {
                androidx.compose.foundation.Image(
                    bitmap = remember(bgBitmap) { bgBitmap.asImageBitmap() },
                    contentDescription = null,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            InteractiveLockPreview(
                renderer = renderer,
                project = project,
                selectedId = selectedId,
                bgBitmap = bgBitmap,
                depthBitmap = depthBitmap,
                activePreviewUri = activePreviewUri,
                env = env,
                previewLocked = previewLocked,
                testTouchMode = testTouchMode && activeContextPanel == null && tab == StudioTab.POSITION_TOUCH,
                onTriggerLayerTouch = ::runLayerTouch,
                onSelectLayer = selectSingle,
                onUpdateLayer = onUpdateLayer,
                onFlushSave = onFlushSave,
                onDragStateChange = { isActivelyDraggingLayer = it },
                blurRefreshTick = blurRefreshTick,
                multiIds = multiIds,
                onToggleMulti = toggleMulti,
                multiSelectMode = multiMode,
                probe = canvasProbe,
                motionNormX = if (sensorActiveNow) liveMotionOffset.first else 0f,
                motionNormY = if (sensorActiveNow) liveMotionOffset.second else 0f,
                allowTiltDrag = !project.isWidget && project.motion.enabled && activeContextPanel == ProjectContextPanel.MOTION,
                modifier = Modifier.fillMaxSize().unlockPreviewTransform(project.unlockStyle) { unlockAnim.value }
            )
        }

        if (fullView) {
            FullViewControls(
                canUndo = canUndo,
                canRedo = canRedo,
                onUndo = onUndo,
                onRedo = onRedo,
                multiMode = multiMode,
                onToggleMultiMode = { multiMode = !multiMode },
                onExit = { fullView = false },
                modifier = Modifier.align(Alignment.TopEnd).graphicsLayer { alpha = chromeAlpha }
            )
        }

        // Floating monochrome TopBar with subtle dark gradient scrim
        if (!fullView) Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .graphicsLayer { alpha = chromeAlpha }
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xDD000000), Color(0x6E000000), Color.Transparent)
                    )
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left: Back to Theme Hub + Theme Name Pill (cede espaço aos botões da direita)
                Row(
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(40.dp)
                            .frostedChrome(shape = CircleShape, elevation = 8.dp)
                    ) {
                        Icon(
                            MIcons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Voltar ao Carrossel",
                            tint = PrismColors.PureWhite,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .frostedChrome(shape = RoundedCornerShape(18.dp), elevation = 6.dp)
                            .clickable { showRenameDialog = true }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(
                                text = project.title,
                                color = PrismColors.PureWhite,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Icon(
                                MIcons.Rounded.Edit,
                                contentDescription = "Renomear Tela",
                                tint = PrismColors.MutedZinc,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                    SaveStatusChip(state = saveState, onRetry = onRetrySave)
                }

                // Right: Undo/Redo, Layer Lock, Collapse inspector, 3-dots menu
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (canUndo || canRedo) {
                        IconButton(
                            onClick = onUndo,
                            enabled = canUndo,
                            modifier = Modifier
                                .size(36.dp)
                                .frostedChrome(shape = CircleShape, elevation = 6.dp)
                        ) {
                            Icon(
                                MIcons.AutoMirrored.Rounded.Undo,
                                contentDescription = "Desfazer",
                                tint = if (canUndo) PrismColors.PureWhite else PrismColors.TrackZinc,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        IconButton(
                            onClick = onRedo,
                            enabled = canRedo,
                            modifier = Modifier
                                .size(36.dp)
                                .frostedChrome(shape = CircleShape, elevation = 6.dp)
                        ) {
                            Icon(
                                MIcons.AutoMirrored.Rounded.Redo,
                                contentDescription = "Refazer",
                                tint = if (canRedo) PrismColors.PureWhite else PrismColors.TrackZinc,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = { fullView = true },
                        modifier = Modifier
                            .size(40.dp)
                            .frostedChrome(shape = CircleShape, elevation = 8.dp)
                    ) {
                        Icon(
                            MIcons.Rounded.Fullscreen,
                            contentDescription = "Visualização completa",
                            tint = PrismColors.PureWhite,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    MultiSelectToggle(active = multiMode, count = multiIds.size, onClick = { multiMode = !multiMode })

                    Box {
                        IconButton(
                            onClick = { showOverflowMenu = true },
                            modifier = Modifier
                                .size(40.dp)
                                .frostedChrome(shape = CircleShape, elevation = 8.dp)
                        ) {
                            Icon(
                                MIcons.Rounded.MoreVert,
                                contentDescription = "Ações do Tema",
                                tint = PrismColors.PureWhite,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false },
                            shape = RoundedCornerShape(18.dp),
                            containerColor = Color(0xF00D0D0F),
                            modifier = Modifier.border(1.dp, PrismColors.GlassBorder, RoundedCornerShape(18.dp))
                        ) {
                            DropdownMenuItem(
                                leadingIcon = { Icon(MIcons.Rounded.Edit, null, tint = PrismColors.PureWhite, modifier = Modifier.size(18.dp)) },
                                text = { Text("Renomear Tela", color = PrismColors.PureWhite, fontSize = 13.sp) },
                                onClick = {
                                    showOverflowMenu = false
                                    showRenameDialog = true
                                }
                            )
                            DropdownMenuItem(
                                leadingIcon = { Icon(MIcons.Rounded.Save, null, tint = PrismColors.PureWhite, modifier = Modifier.size(18.dp)) },
                                text = { Text("Salvar", color = PrismColors.PureWhite, fontSize = 13.sp) },
                                onClick = {
                                    showOverflowMenu = false
                                    onSaveExplicit()
                                }
                            )
                            DropdownMenuItem(
                                leadingIcon = { Icon(MIcons.AutoMirrored.Rounded.NoteAdd, null, tint = PrismColors.PureWhite, modifier = Modifier.size(18.dp)) },
                                text = { Text("Salvar como Novo Tema", color = PrismColors.PureWhite, fontSize = 13.sp) },
                                onClick = {
                                    showOverflowMenu = false
                                    showSaveAsDialog = true
                                }
                            )
                            HorizontalDivider(color = PrismColors.GlassBorder)
                            DropdownMenuItem(
                                leadingIcon = { Icon(MIcons.Rounded.CheckCircle, null, tint = PrismColors.PureWhite, modifier = Modifier.size(18.dp)) },
                                text = { Text(if (project.isWidget) "Aplicar & Fixar Widget" else "Aplicar na Tela de Bloqueio", color = PrismColors.PureWhite, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) },
                                onClick = {
                                    showOverflowMenu = false
                                    onApply()
                                }
                            )
                            DropdownMenuItem(
                                leadingIcon = { Icon(MIcons.Rounded.FileUpload, null, tint = PrismColors.PureWhite, modifier = Modifier.size(18.dp)) },
                                text = { Text("Exportar Pacote (.prism)", color = PrismColors.PureWhite, fontSize = 13.sp) },
                                onClick = {
                                    showOverflowMenu = false
                                    onExportFile()
                                }
                            )
                        }
                    }
                }
            }
        }

        // Bottom Frosted Monochrome Inspector Sheet
        AnimatedVisibility(
            visible = !fullView,
            enter = slideInVertically(initialOffsetY = { it / 2 }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it / 2 }) + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .graphicsLayer { alpha = chromeAlpha }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .frostedChrome(
                        shape = RoundedCornerShape(26.dp),
                        dense = true,
                        elevation = 20.dp
                    )
                    .padding(bottom = 8.dp)
            ) {
                // Alça: toque ou arraste para baixo recolhe o painel e mostra a tela inteira; para cima, abre de novo.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(22.dp)
                        .clickable(interactionSource = null, indication = null) { panelCollapsed = !panelCollapsed }
                        .pointerInput(Unit) {
                            var total = 0f
                            detectVerticalDragGestures(
                                onDragStart = { total = 0f },
                                onDragEnd = {
                                    if (total > 24f) panelCollapsed = true
                                    if (total < -24f) panelCollapsed = false
                                }
                            ) { change, dy -> change.consume(); total += dy }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(Modifier.size(width = 36.dp, height = 4.dp).clip(RoundedCornerShape(2.dp)).background(PrismColors.TrackZinc))
                }
                // Barra de Contexto do Projeto (3 pílulas fixas acima das abas do item)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val contextPills = buildList {
                        add(ProjectContextPanel.BACKGROUND to (if (project.isWidget) "Formato e fundo" else "Fundo"))
                        if (!project.isWidget) add(ProjectContextPanel.MOTION to "Movimento")
                        add(ProjectContextPanel.DATA to (if (project.globals.isEmpty()) "Dados" else "Dados (${project.globals.size})"))
                    }
                    contextPills.forEach { (panel, pillLabel) ->
                        val activePill = activeContextPanel == panel
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (activePill) PrismColors.PureWhite else Color(0x16FFFFFF))
                                .border(
                                    width = 1.dp,
                                    color = if (activePill) PrismColors.PureWhite else PrismColors.GlassBorder,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable {
                                    activeContextPanel = if (activePill) null else panel
                                }
                                .padding(horizontal = 6.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = pillLabel,
                                color = if (activePill) PrismColors.PureBlack else PrismColors.PureWhite,
                                fontSize = 10.5.sp,
                                fontWeight = if (activePill) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0x16FFFFFF))
                            .border(1.dp, PrismColors.GlassBorder, RoundedCornerShape(12.dp))
                            .clickable { showDictionary = true }
                            .padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(MIcons.AutoMirrored.Rounded.MenuBook, contentDescription = null, tint = PrismColors.PureWhite, modifier = Modifier.size(14.dp))
                        Text("ƒx", color = PrismColors.PureWhite, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                HorizontalDivider(color = PrismColors.GlassBorder)

                val deleted = deletedLabel
                if (activeContextPanel == null && deleted != null) {
                    DeletedUndoBar(label = deleted) {
                        deletedLabel = null
                        onUndo()
                        pendingReselect = deletedFocusId
                    }
                    HorizontalDivider(color = PrismColors.GlassBorder)
                } else if (activeContextPanel == null && selected != null) {
                    SelectedLayerHeader(
                        node = selected,
                        multiCount = multiIds.size,
                        onRename = { renamingLayer = selected },
                        onToggleHidden = {
                            val ids = if (multiIds.size > 1) multiIds else setOf(selected.id)
                            val hide = !selected.hidden
                            commitLayers(project.layers.mapAll(ids) { it.copy(hidden = hide) })
                        },
                        onDuplicate = { runItemAction(ItemAction.DUPLICATE) },
                        onDelete = { runItemAction(ItemAction.DELETE) },
                        moreActions = {
                            ItemActionsButton(
                                selected = selected,
                                multiCount = multiIds.size,
                                hasParent = project.layers.parentOf(selected.id) != null,
                                isRoot = project.layers.isRoot(selected.id),
                                canPaste = layerClipboard.isNotEmpty(),
                                canPasteStyle = styleClipboard != null,
                                onAction = { runItemAction(it) },
                                inHeader = true
                            )
                        }
                    )
                    HorizontalDivider(color = PrismColors.GlassBorder)
                }

                AnimatedVisibility(
                    visible = !panelCollapsed,
                    enter = fadeIn(PrismMotion.fastTween()) + androidx.compose.animation.expandVertically(PrismMotion.fastTween()),
                    exit = fadeOut(PrismMotion.fastTween()) + androidx.compose.animation.shrinkVertically(PrismMotion.fastTween())
                ) {
                    Column {
                PrimaryScrollableTabRow(
                    selectedTabIndex = tab.ordinal,
                    containerColor = Color.Transparent,
                    contentColor = PrismColors.PureWhite,
                    edgePadding = 12.dp,
                    divider = { HorizontalDivider(color = PrismColors.GlassBorder) },
                    indicator = {
                        if (activeContextPanel == null) {
                            TabRowDefaults.PrimaryIndicator(
                                modifier = Modifier.tabIndicatorOffset(tab.ordinal, matchContentSize = true),
                                height = 2.dp,
                                color = PrismColors.PureWhite
                            )
                        }
                    }
                ) {
                    StudioTab.entries.forEach { t ->
                        val active = activeContextPanel == null && tab == t
                        Tab(
                            selected = active,
                            onClick = {
                                activeContextPanel = null
                                tab = t
                            },
                            text = {
                                Text(
                                    text = t.label,
                                    fontSize = 12.sp,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (active) PrismColors.PureWhite else PrismColors.MutedZinc
                                )
                            }
                        )
                    }
                }

                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(268.dp)
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    val panel = activeContextPanel
                    if (panel != null) {
                        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = when (panel) {
                                        ProjectContextPanel.BACKGROUND -> if (project.isWidget) "Formato e fundo do widget" else "Fundo: mídia, carrossel e profundidade"
                                        ProjectContextPanel.MOTION -> "Movimento: parallax 3D e desbloqueio"
                                        ProjectContextPanel.DATA -> "Dados das fórmulas: variáveis e local"
                                    },
                                    color = PrismColors.PureWhite,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Voltar às Abas",
                                    color = PrismColors.PureWhite,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(Color(0x1EFFFFFF))
                                        .border(1.dp, PrismColors.GlassBorder, RoundedCornerShape(9.dp))
                                        .clickable { activeContextPanel = null }
                                        .padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                            Box(Modifier.weight(1f).fillMaxWidth()) {
                                when (panel) {
                                    ProjectContextPanel.BACKGROUND -> BackgroundContextPanel(
                                        project = project,
                                        activePreviewUri = activePreviewUri,
                                        onStage = onStageProject,
                                        onCommit = onCommitProject,
                                        onSaveFinished = onFlushSave,
                                        onToggleDepth = onToggleDepth,
                                        onSelectPreview = onSelectPreview,
                                        onPickFolder = onPickFolder,
                                        onPickImage = onPickImage,
                                        onPickImageFile = onPickImageFile,
                                        onClearWallpaper = onClearWallpaper,
                                        onBokehDragStateChange = onBokehDragStateChange,
                                        onApplyWallpaper = onApply
                                    )
                                    ProjectContextPanel.MOTION -> MotionContextPanel(
                                        project = project,
                                        onStage = onStageProject,
                                        onCommit = onCommitProject,
                                        onSaveFinished = onFlushSave,
                                        liveSensorPreview = liveSensorPreview,
                                        onToggleLiveSensorPreview = { liveSensorPreview = !liveSensorPreview },
                                        onTestUnlock = {
                                            unlockTestScope.launch {
                                                unlockAnim.snapTo(0f)
                                                unlockAnim.animateTo(
                                                    1f,
                                                    tween(
                                                        com.example.prismlock.engine.UnlockTransition.durationMs(project.unlockStyle).toInt(),
                                                        easing = androidx.compose.animation.core.CubicBezierEasing(0.22f, 0f, 0f, 1f)
                                                    )
                                                )
                                                kotlinx.coroutines.delay(450)
                                                unlockAnim.animateTo(0f, tween(PrismMotion.Duration.BASE))
                                            }
                                        }
                                    )
                                    ProjectContextPanel.DATA -> GlobalsTab(
                                        project = project,
                                        wallPalette = wallPalette,
                                        onSelectLayer = {
                                            activeContextPanel = null
                                            onSelectLayer(it)
                                        },
                                        onUpdateLayer = onUpdateLayer,
                                        onStageProject = onStageProject,
                                        onCommitProject = onCommitProject,
                                        onSaveFinished = onFlushSave,
                                        header = { WeatherLocationSection(project = project, onCommit = onCommitProject) }
                                    )
                                }
                            }
                        }
                    } else {
                        val effectiveEnv = env.copy(locked = previewLocked)
                        val reducedTabMotion = remember(ctx) { PrismMotion.isPowerSaveOrReducedMotion(ctx) }
                        Column(Modifier.fillMaxSize()) {
                        val selIds = if (multiIds.size > 1) multiIds else setOfNotNull(selectedId)
                        if (tab == StudioTab.POSITION_TOUCH && selIds.isNotEmpty()) {
                            val selNodes = remember(selIds, project.layers) { selIds.mapNotNull { project.layers.find(it) } }
                            val mixed = remember(selNodes) { mixedProperties(selNodes) }
                            ArrangeToolbar(
                                count = selIds.size,
                                mixed = mixed,
                                hasStyleClipboard = styleClipboard != null,
                                onAlign = { op -> commitLayers(project.layers.aligned(selIds, canvasProbe.normBoxes(), op, toScreen = false)) },
                                onDistribute = { h -> commitLayers(project.layers.distributed(selIds, canvasProbe.normBoxes(), h)) },
                                onMatch = { w ->
                                    val ref = selectedId?.takeIf { it in selIds } ?: selIds.first()
                                    commitLayers(project.layers.matchedSize(selIds, canvasProbe.normBoxes(), ref, w))
                                },
                                onFlip = { h -> commitLayers(project.layers.flipped(selIds, h)) },
                                onCopyStyle = {
                                    styleClipboard = selNodes.firstOrNull()
                                    Toast.makeText(ctx, "Estilo copiado", Toast.LENGTH_SHORT).show()
                                },
                                onPasteStyle = {
                                    val src = styleClipboard
                                    if (src != null) commitLayers(project.layers.mapAll(selIds) { it.withStyleOf(src) })
                                }
                            )
                        }
                        Box(Modifier.weight(1f).fillMaxWidth()) {
                        AnimatedContent(
                            targetState = tab,
                            transitionSpec = {
                                if (reducedTabMotion) {
                                    fadeIn(PrismMotion.fastTween()) togetherWith fadeOut(PrismMotion.fastTween())
                                } else {
                                    val dir = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                                    (slideInHorizontally(
                                        animationSpec = tween(PrismMotion.Duration.BASE, easing = PrismMotion.Easing.Decelerate)
                                    ) { fullW -> dir * (fullW / 5) } + fadeIn(PrismMotion.baseTween())) togetherWith
                                        (slideOutHorizontally(
                                            animationSpec = tween(PrismMotion.Duration.FAST, easing = PrismMotion.Easing.Accelerate)
                                        ) { fullW -> -dir * (fullW / 6) } + fadeOut(PrismMotion.fastTween()))
                                }
                            },
                            label = "StudioTabTransition"
                        ) { activeTab ->
                        when (activeTab) {
                            StudioTab.LAYERS -> LayersTab(
                                project = project,
                                env = effectiveEnv,
                                selectedId = selectedId,
                                multiIds = multiIds,
                                onSelect = selectSingle,
                                onToggleMulti = toggleMulti,
                                onClearMulti = {
                                    multiIdsRaw = emptySet()
                                    multiMode = false
                                },
                                onCommit = onCommitProject,
                                onAdded = { tab = StudioTab.CONTENT },
                                onOpenPresets = { showPresetsModal = true },
                                onImportSvg = onImportSvg,
                                probe = canvasProbe,
                                multiMode = multiMode
                            )
                            StudioTab.CONTENT -> ContentTab(
                                node = selected,
                                project = project,
                                env = effectiveEnv,
                                globalsMap = globalsMap,
                                wallPalette = wallPalette,
                                update = updateTargets,
                                onSaveFinished = onFlushSave,
                                onImportSvg = onImportSvg,
                                onPickLayerImage = onPickLayerImage,
                                onAddCustomAsset = onAddCustomAsset,
                                onRenameCustomAsset = { oldAlias, newAlias ->
                                    val clean = newAlias.trim().lowercase()
                                    val oldVal = project.customAssets[oldAlias]
                                    if (clean.isNotEmpty() && clean != oldAlias && oldVal != null) {
                                        val nextMap = (project.customAssets - oldAlias) + (clean to oldVal)
                                        val nextLayers = project.layers.mapAllNodes { ln ->
                                            when {
                                                ln.imageUri == oldAlias -> ln.copy(imageUri = clean)
                                                else -> ln
                                            }
                                        }
                                        onCommitProject(project.copy(customAssets = nextMap, layers = nextLayers))
                                    }
                                },
                                onRemoveCustomAsset = { alias ->
                                    onCommitProject(project.copy(customAssets = project.customAssets - alias))
                                }
                            )
                            StudioTab.SHAPE_FONT -> ShapeAndFontTab(
                                node = selected,
                                project = project,
                                env = effectiveEnv,
                                globalsMap = globalsMap,
                                importedFonts = importedFonts,
                                hasFontFolder = hasFontFolder,
                                update = updateTargets,
                                onSaveFinished = onFlushSave,
                                onImportFont = onImportFont,
                                onPickFontFolder = onPickFontFolder,
                                onRefreshFontFolder = onRefreshFontFolder
                            )
                            StudioTab.GLASS_COLOR -> GlassAndColorTab(
                                project = project,
                                env = effectiveEnv,
                                globalsMap = globalsMap,
                                colorGlobals = project.globals.filter { it.type == GlobalType.COLOR },
                                node = selected,
                                wallPalette = wallPalette,
                                update = updateTargets,
                                onSaveFinished = onFlushSave,
                                onBlurDragStateChange = onBlurDragStateChange
                            )
                            StudioTab.POSITION_TOUCH -> PositionAndTouchTab(
                                node = selected,
                                project = project,
                                env = effectiveEnv,
                                globalsMap = globalsMap,
                                previewLocked = previewLocked,
                                testTouchMode = testTouchMode,
                                onTogglePreviewLocked = { previewLocked = !previewLocked },
                                onToggleTestTouch = { testTouchMode = !testTouchMode },
                                onTestAction = ::runLayerTouch,
                                onOpenGlobalsPanel = { activeContextPanel = ProjectContextPanel.DATA },
                                onSelectLayer = onSelectLayer,
                                onCommit = onCommitProject,
                                update = updateTargets,
                                onSaveFinished = onFlushSave,
                                boxOf = { canvasProbe.normBoxes()[it] }
                            )
                        }
                        }
                        }
                        }
                    }
                }
                    }
                }
            }
        }

        // Rename Current Screen dialog
        renamingLayer?.let { target ->
            FocusedInputDialog(
                title = "Nome do item",
                initialValue = target.name,
                placeholder = "Camada",
                confirmLabel = "Renomear",
                onDismiss = { renamingLayer = null },
                onConfirm = { v ->
                    val clean = v.trim()
                    if (clean.isNotEmpty()) commitLayers(latestProject.layers.mapNode(target.id) { it.copy(name = clean) })
                    renamingLayer = null
                }
            )
        }

        formulaLayer?.let { target ->
            FxExpressionDialog(
                title = "Texto da camada",
                initialValue = target.text,
                placeholder = "\$df(\"HH:mm\")\$",
                exampleHint = "Texto livre com blocos \$...\$ e tags {HH}. Abra o Dicionário para ver todas as funções.",
                env = env,
                globals = globalsMap,
                projectGlobals = project.globals,
                onDismiss = { formulaLayer = null },
                onConfirm = { v ->
                    commitLayers(latestProject.layers.mapNode(target.id) { it.copy(text = v) })
                    formulaLayer = null
                }
            )
        }

        if (showDictionary) {
            val selectedText = selected?.takeIf { it.type == LayerType.TEXT }
            FxDictionaryDialog(
                env = env,
                globals = globalsMap,
                onInsert = { snippet ->
                    if (selectedText != null) {
                        onUpdateSelected { it.copy(text = it.text + snippet) }
                        onFlushSave()
                        Toast.makeText(ctx, "Inserido em \"${selectedText.name}\"", Toast.LENGTH_SHORT).show()
                    } else {
                        ctx.getSystemService(android.content.ClipboardManager::class.java)
                            ?.setPrimaryClip(android.content.ClipData.newPlainText("ƒx", snippet))
                        Toast.makeText(ctx, "Copiado. Selecione um texto para inserir direto.", Toast.LENGTH_SHORT).show()
                    }
                    showDictionary = false
                },
                onDismiss = { showDictionary = false }
            )
        }

        if (showRenameDialog) {
            FocusedInputDialog(
                title = "Renomear Tela",
                initialValue = project.title,
                placeholder = "Default Screen",
                exampleHint = "Ex: Minimal Cristal, Relógio Editorial",
                confirmLabel = "Salvar Nome",
                onDismiss = { showRenameDialog = false },
                onConfirm = { raw ->
                    onRenameTheme(raw.trim().ifBlank { "Default Screen" })
                    showRenameDialog = false
                }
            )
        }

        // Save as New Theme dialog
        if (showSaveAsDialog) {
            FocusedInputDialog(
                title = "Salvar como Novo Tema",
                initialValue = "${project.title} (Cópia)",
                placeholder = "Novo Tema",
                exampleHint = "Ex: Minha Tela V2",
                confirmLabel = "Salvar",
                onDismiss = { showSaveAsDialog = false },
                onConfirm = { raw ->
                    onSaveAsNew(raw.trim().ifEmpty { "Novo Tema" })
                    showSaveAsDialog = false
                }
            )
        }

        // Separate Presets Modal Sheet
        if (showPresetsModal) {
            Dialog(onDismissRequest = { showPresetsModal = false }) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .frostedChrome(shape = RoundedCornerShape(24.dp), dense = true, elevation = 24.dp)
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(if (project.isWidget) "Modelos de Widget" else "Modelos Prontos", color = PrismColors.PureWhite, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Escolha um layout base profissional. Você poderá ajustar cada camada depois.",
                        color = PrismColors.MutedZinc,
                        fontSize = 12.sp
                    )
                    (if (project.isWidget) Presets.allWidgets else Presets.all).forEach { preset ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0x14FFFFFF))
                                .border(1.dp, PrismColors.GlassBorder, RoundedCornerShape(14.dp))
                                .clickable {
                                    showPresetsModal = false
                                    pendingPreset = preset
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(preset.first, color = PrismColors.PureWhite, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                Icon(MIcons.Rounded.AutoAwesomeMotion, null, tint = PrismColors.MutedZinc, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { showPresetsModal = false }) {
                            Text("Fechar", color = PrismColors.MutedZinc)
                        }
                    }
                }
            }
        }

        // Explicit confirmation AlertDialog before overwriting layers with a preset
        pendingPreset?.let { (presetName, builder) ->
            AlertDialog(
                onDismissRequest = { pendingPreset = null },
                containerColor = PrismColors.CarbonBlack,
                titleContentColor = PrismColors.PureWhite,
                textContentColor = PrismColors.MutedZinc,
                shape = RoundedCornerShape(22.dp),
                title = { Text("Aplicar modelo \"$presetName\"?", fontWeight = FontWeight.SemiBold) },
                text = { Text("As camadas atuais deste tema serão substituídas pelas camadas do modelo escolhido.") },
                confirmButton = {
                    Button(
                        onClick = {
                            val ls = builder()
                            onCommitProject(project.copy(layers = ls))
                            onSelectLayer(ls.firstOrNull()?.id)
                            pendingPreset = null
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PrismColors.PureWhite,
                            contentColor = PrismColors.PureBlack
                        ),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Substituir", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { pendingPreset = null }) {
                        Text("Cancelar", color = PrismColors.MutedZinc)
                    }
                }
            )
        }
    }
}


/** Camada por cima do preview na visualização completa: bloqueia edição e mostra como sair. */
/** Controles da tela cheia: a tela continua editável (tocar, arrastar, pinçar); só a interface some. */
@Composable
private fun FullViewControls(
    canUndo: Boolean,
    canRedo: Boolean,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    multiMode: Boolean,
    onToggleMultiMode: () -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .statusBarsPadding()
            .padding(10.dp)
            .frostedChrome(shape = RoundedCornerShape(22.dp), elevation = 10.dp)
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onUndo, enabled = canUndo, modifier = Modifier.size(38.dp)) {
            Icon(MIcons.AutoMirrored.Rounded.Undo, "Desfazer", tint = if (canUndo) PrismColors.PureWhite else PrismColors.MutedZinc, modifier = Modifier.size(18.dp))
        }
        IconButton(onClick = onRedo, enabled = canRedo, modifier = Modifier.size(38.dp)) {
            Icon(MIcons.AutoMirrored.Rounded.Redo, "Refazer", tint = if (canRedo) PrismColors.PureWhite else PrismColors.MutedZinc, modifier = Modifier.size(18.dp))
        }
        IconButton(
            onClick = onToggleMultiMode,
            modifier = Modifier.size(38.dp).background(if (multiMode) PrismColors.PureWhite else Color.Transparent, CircleShape)
        ) {
            Icon(MIcons.Rounded.LibraryAddCheck, "Selecionar vários", tint = if (multiMode) PrismColors.PureBlack else PrismColors.PureWhite, modifier = Modifier.size(18.dp))
        }
        Row(
            Modifier
                .clip(RoundedCornerShape(16.dp))
                .clickable(onClick = onExit)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(MIcons.Rounded.FullscreenExit, null, tint = PrismColors.PureWhite, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Sair", color = PrismColors.PureWhite, fontSize = 12.sp)
        }
    }
}

/** Liga o modo "Selecionar vários": cada toque na tela ou na lista entra/sai da seleção. */
@Composable
private fun MultiSelectToggle(active: Boolean, count: Int, onClick: () -> Unit) {
    Box {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .size(40.dp)
                .frostedChrome(
                    shape = CircleShape,
                    elevation = 8.dp,
                    borderColor = if (active) PrismColors.PureWhite else PrismColors.GlassBorder
                )
                .background(if (active) PrismColors.PureWhite else Color.Transparent, CircleShape)
        ) {
            Icon(
                MIcons.Rounded.LibraryAddCheck,
                contentDescription = if (active) "Sair da seleção múltipla" else "Selecionar vários",
                tint = if (active) PrismColors.PureBlack else PrismColors.PureWhite,
                modifier = Modifier.size(19.dp)
            )
        }
        if (count > 1) {
            Text(
                "$count",
                color = PrismColors.PureBlack,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .clip(CircleShape)
                    .background(PrismColors.PureWhite)
                    .border(1.dp, PrismColors.PureBlack, CircleShape)
                    .padding(horizontal = 4.dp)
            )
        }
    }
}

/** Salvando / Salvo / Falhou: some sozinho quando está tudo salvo; em falha vira botão de tentar de novo. */
@Composable
private fun SaveStatusChip(state: SaveState, onRetry: () -> Unit) {
    var showSaved by remember { mutableStateOf(false) }
    LaunchedEffect(state) {
        if (state is SaveState.Saved) {
            showSaved = true
            kotlinx.coroutines.delay(1_600)
            showSaved = false
        }
    }
    val failed = state as? SaveState.Failed
    val label = when {
        failed != null -> "Falhou · tentar"
        state is SaveState.Saving || state is SaveState.Pending -> "Salvando…"
        showSaved -> "Salvo"
        else -> null
    }
    AnimatedVisibility(
        visible = label != null,
        enter = fadeIn(PrismMotion.fastTween()),
        exit = fadeOut(PrismMotion.baseTween())
    ) {
        Row(
            Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(if (failed != null) Color(0x33FF5A5A) else Color(0x14FFFFFF))
                .border(1.dp, if (failed != null) Color(0x99FF5A5A) else PrismColors.GlassBorder, RoundedCornerShape(14.dp))
                .clickable(enabled = failed != null, onClickLabel = "Tentar salvar de novo", onClick = onRetry)
                .padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label.orEmpty(), color = if (failed != null) Color(0xFFFFB4B4) else PrismColors.MutedZinc, fontSize = 10.sp, maxLines = 1)
        }
    }
}
