package com.example.prismlock.ui

import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.rounded.NoteAdd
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
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Tune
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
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
import com.example.prismlock.model.flatten
import com.example.prismlock.model.insertAfter
import com.example.prismlock.model.isAboveSubject
import com.example.prismlock.model.mapNode
import com.example.prismlock.model.move
import com.example.prismlock.model.parentOf
import com.example.prismlock.model.removeNode
import com.example.prismlock.model.setAboveSubject
import com.example.prismlock.wallpaper.WallpaperCarousel
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Circle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CropSquare
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.HorizontalRule
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LayersClear
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.ViewColumn
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import com.example.prismlock.model.DropMode
import com.example.prismlock.model.duplicateAll
import com.example.prismlock.model.groupIntoStack
import com.example.prismlock.model.insertSmart
import com.example.prismlock.model.isRoot
import com.example.prismlock.model.liftOutOfStack
import com.example.prismlock.model.mapAll
import com.example.prismlock.model.panelRows
import com.example.prismlock.model.relocate
import com.example.prismlock.model.removeAll
import com.example.prismlock.model.topLevelOf
import com.example.prismlock.model.ungroupStack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import kotlin.math.roundToInt


internal fun layerTypeIcon(type: LayerType): ImageVector = when (type) {
    LayerType.TEXT -> MIcons.Rounded.TextFields
    LayerType.STACK -> MIcons.Rounded.ViewAgenda
    LayerType.SHAPE -> MIcons.Rounded.Category
    LayerType.ICON -> MIcons.Rounded.WbSunny
    LayerType.SVG -> MIcons.Rounded.Code
    LayerType.IMAGE -> MIcons.Rounded.Wallpaper
    LayerType.DEPTH -> MIcons.Rounded.Layers
}

internal fun layerSubtitle(node: LayerNode, env: Env, globals: Map<String, String> = emptyMap()): String {
    val base = when (node.type) {
        LayerType.TEXT -> "${node.text}  →  ${Dynamic.eval(node.text, env, LocalDateTime.now(), globals)}"
        LayerType.STACK -> "Pilha ${dirLabel(node.dir).lowercase()} · ${node.children.size} itens"
        LayerType.SHAPE -> "Forma ${shapeLabel(node.shape)}"
        LayerType.ICON -> "Ícone ${iconLabel(node.icon)}"
        LayerType.SVG -> "Vetor SVG"
        LayerType.IMAGE -> "Imagem / Ativo Dinâmico"
        LayerType.DEPTH -> "Recorte 3D · itens acima dele na lista ficam à frente"
    }
    return if (node.touch.isActive) "$base  · ⚡ ${TouchActionExecutor.describe(node.touch)}" else base
}

private class QuickAdd(
    val label: String,
    val icon: ImageVector,
    val rotate: Float = 0f,
    val make: (() -> LayerNode)?
)

private val quickAdds: List<QuickAdd> = listOf(
    QuickAdd("Relógio", MIcons.Rounded.Schedule) { LayerNode(name = "Relógio", text = "{HH}:{mm}", size = 120f) },
    QuickAdd("Texto", MIcons.Rounded.TextFields) { LayerNode(name = "Texto", text = "Seu texto", size = 56f) },
    QuickAdd("Pilha V", MIcons.Rounded.ViewAgenda) { LayerNode(name = "Pilha V", type = LayerType.STACK, dir = Dir.VERTICAL, spacing = 10f) },
    QuickAdd("Pilha H", MIcons.Rounded.ViewColumn) { LayerNode(name = "Pilha H", type = LayerType.STACK, dir = Dir.HORIZONTAL, spacing = 12f) },
    QuickAdd("Retângulo", MIcons.Rounded.CropSquare) { LayerNode(name = "Retângulo", type = LayerType.SHAPE, shape = ShapeKind.RECT, w = 300f, h = 120f, corner = 32f) },
    QuickAdd("Círculo", MIcons.Rounded.RadioButtonUnchecked) { LayerNode(name = "Círculo", type = LayerType.SHAPE, shape = ShapeKind.CIRCLE, w = 120f, h = 120f) },
    QuickAdd("Divisor", MIcons.Rounded.HorizontalRule, rotate = 90f) {
        LayerNode(name = "Divisor", type = LayerType.SHAPE, shape = ShapeKind.LINE, w = 4f, h = 140f, corner = 2f, color = 0xB3FFFFFF.toInt())
    },
    QuickAdd("Status", MIcons.Rounded.Circle) {
        LayerNode(
            name = "Status bloqueio",
            type = LayerType.SHAPE,
            shape = ShapeKind.CIRCLE,
            w = 28f,
            h = 28f,
            fxColor = "\$if(si(locked), \"#FFFF6B6B\", \"#FF4ADE80\")\$"
        )
    },
    QuickAdd("Sinal", MIcons.Rounded.SignalCellularAlt) {
        LayerNode(
            name = "Sinal Wi-Fi",
            type = LayerType.SHAPE,
            shape = ShapeKind.SIGNAL,
            w = 96f,
            h = 72f,
            corner = 4f,
            segments = 5,
            value = "\$si(wifi)\$",
            trackColor = 0x40FFFFFF
        )
    },
    QuickAdd("Progresso", MIcons.Rounded.BatteryStd) { LayerNode(name = "Barra", type = LayerType.SHAPE, shape = ShapeKind.BAR, w = 320f, h = 18f, corner = 9f, value = "bat") },
    QuickAdd("Ícone", MIcons.Rounded.WbSunny) { LayerNode(name = "Ícone", type = LayerType.ICON, icon = "weather", w = 72f, h = 72f) },
    QuickAdd("Imagem", MIcons.Rounded.Image) { LayerNode(name = "Imagem Dinâmica", type = LayerType.IMAGE, w = 220f, h = 220f, corner = 36f) },
    QuickAdd("SVG", MIcons.Rounded.Code, make = null)
)

/** Onde o próximo item vai entrar, em palavras, para a pessoa não ter surpresa. */
private fun insertionHint(project: Project, selectedId: String?): String {
    val sel = project.layers.find(selectedId) ?: return "Novos itens entram na frente de tudo"
    return when {
        sel.type == LayerType.STACK -> "Novos itens entram na pilha «${sel.name}»"
        sel.type == LayerType.DEPTH -> "Novos itens entram na frente de tudo"
        project.layers.parentOf(sel.id) != null -> "Novos itens entram na pilha, depois de «${sel.name}»"
        else -> "Novos itens entram logo à frente de «${sel.name}»"
    }
}

@Composable
internal fun LayersTab(
    project: Project,
    env: Env,
    selectedId: String?,
    multiIds: Set<String>,
    onSelect: (String?) -> Unit,
    onToggleMulti: (String) -> Unit,
    onClearMulti: () -> Unit,
    onCommit: (Project) -> Unit,
    onAdded: (String) -> Unit,
    onOpenPresets: () -> Unit,
    onImportSvg: () -> Unit,
    probe: CanvasProbe,
    multiMode: Boolean = false
) {
    val ctx = LocalContext.current
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    val scope = rememberCoroutineScope()
    var collapsed by remember(project.id) { mutableStateOf(setOf<String>()) }
    val rows = remember(project.layers, collapsed) { project.layers.panelRows(collapsed) }
    val globalsMap = remember(project.globals) { project.globalsMap() }
    val multiActive = multiMode || multiIds.size > 1
    val listState = rememberLazyListState()
    var draggingId by remember(project.id) { mutableStateOf<String?>(null) }
    var dragOffset by remember(project.id) { mutableFloatStateOf(0f) }
    // Alvo do soltar: id da linha e posição visual (-1 acima, 0 dentro da pilha, 1 abaixo).
    var dropId by remember(project.id) { mutableStateOf<String?>(null) }
    var dropPos by remember(project.id) { mutableIntStateOf(0) }
    val edgePx = with(density) { 56.dp.toPx() }

    fun add(node: LayerNode) {
        if (node.type == LayerType.DEPTH) {
            val existing = project.layers.firstOrNull { it.type == LayerType.DEPTH }
            if (existing != null) { onSelect(existing.id); return }
            onCommit(project.copy(layers = project.layers + node))
            onSelect(node.id)
            return
        }
        val sel = project.layers.find(selectedId)
        val placed = if (sel != null && sel.type != LayerType.STACK && project.layers.isRoot(sel.id)) {
            val box = probe.normBoxes()[sel.id]
            if (box != null) node.copy(anchor = Anchor.TOP_CENTER, x = box.cx.coerceIn(0.05f, 0.95f), y = (box.bottom + 0.015f).coerceIn(0.02f, 0.92f)) else node
        } else if (sel == null) {
            node.copy(anchor = Anchor.CENTER, x = 0.5f, y = 0.5f)
        } else node
        onCommit(project.copy(layers = project.layers.insertSmart(selectedId, placed)))
        onSelect(placed.id)
        if (placed.type != LayerType.STACK) onAdded(placed.id)
    }

    fun commitLayers(next: List<LayerNode>) = onCommit(project.copy(layers = next))

    fun finishDrop() {
        val src = draggingId
        val target = dropId
        if (src != null && target != null) {
            val targetRow = rows.firstOrNull { it.node.id == target }
            if (targetRow != null) {
                val mode = when {
                    dropPos == 0 -> DropMode.INSIDE
                    targetRow.depth == 0 -> if (dropPos < 0) DropMode.AFTER else DropMode.BEFORE
                    else -> if (dropPos < 0) DropMode.BEFORE else DropMode.AFTER
                }
                val next = project.layers.relocate(src, target, mode)
                if (next !== project.layers) {
                    commitLayers(next)
                    if (mode == DropMode.INSIDE) collapsed = collapsed - target
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                } else {
                    Toast.makeText(ctx, "Esse item não pode ir para lá", Toast.LENGTH_SHORT).show()
                }
            }
        }
        draggingId = null
        dragOffset = 0f
        dropId = null
    }

    fun updateDropTarget(id: String) {
        val info = listState.layoutInfo
        val me = info.visibleItemsInfo.firstOrNull { it.key == id } ?: return
        val center = me.offset + me.size / 2f + dragOffset
        val over = info.visibleItemsInfo.firstOrNull { it.key != id && center >= it.offset && center < it.offset + it.size }
        if (over == null) { dropId = null; return }
        val overRow = rows.firstOrNull { it.node.id == over.key } ?: return
        val frac = (center - over.offset) / over.size.toFloat()
        val pos = when {
            overRow.node.type == LayerType.STACK && frac in 0.28f..0.72f -> 0
            frac < 0.5f -> -1
            else -> 1
        }
        if (dropId != overRow.node.id || dropPos != pos) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        dropId = overRow.node.id
        dropPos = pos
        val viewportEnd = info.viewportEndOffset
        val autoScroll = when {
            center < info.viewportStartOffset + edgePx -> -18f
            center > viewportEnd - edgePx -> 18f
            else -> 0f
        }
        if (autoScroll != 0f) scope.launch { dragOffset += listState.scrollBy(autoScroll) }
    }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        var showAddMenu by remember { mutableStateOf(false) }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .border(1.dp, PrismColors.GlassBorder, RoundedCornerShape(14.dp))
                .clickable { showAddMenu = true }
                .padding(vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(MIcons.Rounded.Add, null, tint = PrismColors.PureWhite, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Adicionar camada", color = PrismColors.PureWhite, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
        if (showAddMenu) {
            androidx.compose.ui.window.Dialog(onDismissRequest = { showAddMenu = false }) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .frostedChrome(shape = RoundedCornerShape(24.dp), dense = true, elevation = 24.dp)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Adicionar camada", color = PrismColors.PureWhite, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    val tiles = quickAdds.map { qa ->
                        Triple(qa.label, qa.icon) { val make = qa.make; if (make == null) onImportSvg() else add(make()) }
                    } + listOfNotNull(
                        if (!project.isWidget && project.layers.none { it.type == LayerType.DEPTH }) {
                            Triple("3D", MIcons.Rounded.Layers) { add(LayerNode(name = "Sujeito 3D", type = LayerType.DEPTH)) }
                        } else null,
                        Triple("Modelos", MIcons.Rounded.AutoAwesomeMotion, onOpenPresets)
                    )
                    tiles.chunked(4).forEach { rowTiles ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            rowTiles.forEach { (label, icon, action) ->
                                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                    QuickAddTile(label, icon, quickAdds.firstOrNull { it.label == label }?.rotate ?: 0f) { showAddMenu = false; action() }
                                }
                            }
                            repeat(4 - rowTiles.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = multiActive,
            enter = fadeIn(PrismMotion.fastTween()) + slideInVertically(PrismMotion.fastTween()) { -it / 2 },
            exit = fadeOut(PrismMotion.fastTween()) + slideOutVertically(PrismMotion.fastTween()) { -it / 2 }
        ) {
            val picked = if (multiIds.isEmpty()) setOfNotNull(selectedId) else multiIds
            val sel = remember(picked, project.layers) { project.layers.topLevelOf(picked) }
            val allLocked = sel.isNotEmpty() && sel.all { project.layers.find(it)?.locked == true }
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0x26FF4FD8))
                    .border(1.dp, Color(0x66FF4FD8), RoundedCornerShape(14.dp))
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(if (picked.isEmpty()) "Toque nos itens" else "${picked.size} selecionado${if (picked.size > 1) "s" else ""}", color = PrismColors.PureWhite, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.width(4.dp))
                BulkAction("Agrupar", MIcons.Rounded.ViewAgenda) {
                    val norm = probe.normBoxes()
                    val unit = 1080f to 1080f * probe.baseH / probe.baseW.coerceAtLeast(1)
                    val res = project.layers.groupIntoStack(sel, norm, unit)
                    if (res == null) {
                        Toast.makeText(ctx, "Para agrupar, escolha itens do mesmo nível", Toast.LENGTH_SHORT).show()
                    } else {
                        commitLayers(res.first)
                        onClearMulti()
                        onSelect(res.second)
                    }
                }
                BulkAction(if (allLocked) "Destravar" else "Travar", if (allLocked) MIcons.Rounded.LockOpen else MIcons.Rounded.Lock) {
                    commitLayers(project.layers.mapAll(sel) { it.copy(locked = !allLocked) })
                }
                IconButton(onClick = onClearMulti, Modifier.size(30.dp)) {
                    Icon(MIcons.Rounded.Close, "Sair da seleção", tint = PrismColors.PureWhite, modifier = Modifier.size(16.dp))
                }
            }
        }

        Text(
            if (multiActive) "Toque para incluir ou tirar itens. Arraste ⠿ para mover entre pilhas." else insertionHint(project, selectedId),
            color = PrismColors.MutedZinc,
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        val depthActiveInList = !project.isWidget && project.depth && project.layers.any { it.type == LayerType.DEPTH && !it.hidden }
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            items(rows, key = { it.node.id }) { row ->
                val node = row.node
                val sel = node.id == selectedId
                val inMulti = if (multiIds.isEmpty()) multiMode && node.id == selectedId else node.id in multiIds
                val dragging = draggingId == node.id
                val isDropTarget = dropId == node.id && draggingId != null
                val isFrontOfSubject = depthActiveInList && node.type != LayerType.DEPTH && row.depth == 0 && project.layers.isAboveSubject(node.id)
                val highlight = sel || inMulti
                val accent = if (inMulti && multiActive) Color(0xFFFF4FD8) else PrismColors.PureWhite
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .zIndex(if (dragging) 1f else 0f)
                        .graphicsLayer {
                            if (dragging) {
                                translationY = dragOffset
                                scaleX = 1.02f
                                scaleY = 1.02f
                                alpha = 0.92f
                            }
                        }
                        .padding(start = (row.depth * 14).dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            when {
                                isDropTarget && dropPos == 0 -> Color(0x33FFFFFF)
                                highlight -> Color(0x22FFFFFF)
                                else -> PrismColors.CarbonBlack
                            }
                        )
                        .border(
                            width = 1.dp,
                            color = if (highlight || (isDropTarget && dropPos == 0)) accent else PrismColors.GlassBorder,
                            shape = RoundedCornerShape(14.dp)
                        )
                        .drawWithContent {
                            drawContent()
                            if (isDropTarget && dropPos != 0) {
                                val y = if (dropPos < 0) 1.5f else size.height - 1.5f
                                drawLine(Color(0xFFFF4FD8), androidx.compose.ui.geometry.Offset(0f, y), androidx.compose.ui.geometry.Offset(size.width, y), strokeWidth = 3f)
                            }
                        }
                        .combinedClickable(
                            onClick = { if (multiActive) onToggleMulti(node.id) else onSelect(node.id) },
                            onLongClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onToggleMulti(node.id)
                            }
                        )
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 2.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier
                                .size(width = 22.dp, height = 32.dp)
                                .pointerInput(node.id) {
                                    detectDragGestures(
                                        onDragStart = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            draggingId = node.id
                                            dragOffset = 0f
                                            dropId = null
                                        },
                                        onDragEnd = { finishDrop() },
                                        onDragCancel = { draggingId = null; dragOffset = 0f; dropId = null }
                                    ) { change, amount ->
                                        change.consume()
                                        dragOffset += amount.y
                                        updateDropTarget(node.id)
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(MIcons.Rounded.DragIndicator, "Arrastar", tint = PrismColors.MutedZinc, modifier = Modifier.size(16.dp))
                        }
                        if (node.type == LayerType.STACK && node.children.isNotEmpty()) {
                            val rot by animateFloatAsState(if (row.collapsed) -90f else 0f, PrismMotion.fastTween(), label = "stackChevron")
                            Icon(
                                MIcons.Rounded.KeyboardArrowDown,
                                if (row.collapsed) "Expandir pilha" else "Recolher pilha",
                                tint = PrismColors.PureWhite,
                                modifier = Modifier
                                    .size(22.dp)
                                    .graphicsLayer { rotationZ = rot }
                                    .clip(CircleShape)
                                    .clickable { collapsed = if (row.collapsed) collapsed - node.id else collapsed + node.id }
                            )
                        } else {
                            Spacer(Modifier.width(22.dp))
                        }
                        Spacer(Modifier.width(4.dp))
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (highlight) accent else PrismColors.TrackZinc),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (inMulti && multiActive) MIcons.Rounded.CheckCircle else layerTypeIcon(node.type),
                                contentDescription = null,
                                tint = if (highlight) PrismColors.PureBlack else PrismColors.PureWhite,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        Spacer(Modifier.width(9.dp))
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(
                                    node.name,
                                    color = if (node.hidden) PrismColors.MutedZinc else PrismColors.PureWhite,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (isFrontOfSubject) LayerBadge("À frente do 3D")
                            }
                            Text(layerSubtitle(node, env, globalsMap), color = PrismColors.MutedZinc, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = { commitLayers(project.layers.mapNode(node.id) { it.copy(hidden = !it.hidden) }) }, Modifier.size(30.dp)) {
                            Icon(
                                if (node.hidden) MIcons.Rounded.VisibilityOff else MIcons.Rounded.Visibility,
                                if (node.hidden) "Mostrar" else "Ocultar",
                                tint = if (node.hidden) PrismColors.TrackZinc else PrismColors.PureWhite,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        IconButton(onClick = { commitLayers(project.layers.mapNode(node.id) { it.copy(locked = !it.locked) }) }, Modifier.size(30.dp)) {
                            Icon(
                                if (node.locked) MIcons.Rounded.Lock else MIcons.Rounded.LockOpen,
                                if (node.locked) "Destravar" else "Travar",
                                tint = if (node.locked) PrismColors.PureWhite else PrismColors.MutedZinc,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    AnimatedVisibility(
                        visible = sel && !multiActive && !dragging,
                        enter = fadeIn(PrismMotion.fastTween()) + androidx.compose.animation.expandVertically(PrismMotion.fastTween()),
                        exit = fadeOut(PrismMotion.fastTween()) + androidx.compose.animation.shrinkVertically(PrismMotion.fastTween())
                    ) {
                        val isRoot = row.depth == 0
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(start = 54.dp, end = 6.dp, bottom = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            // Na raiz a lista mostra a frente no topo: "subir" = ir para frente (mais tarde na lista).
                            BulkAction(if (isRoot) "Frente" else "Subir", MIcons.Rounded.ArrowUpward) {
                                commitLayers(project.layers.move(node.id, if (isRoot) 1 else -1))
                            }
                            BulkAction(if (isRoot) "Trás" else "Descer", MIcons.Rounded.ArrowDownward) {
                                commitLayers(project.layers.move(node.id, if (isRoot) -1 else 1))
                            }
                            if (!isRoot) {
                                BulkAction("Tirar da pilha", MIcons.Rounded.LayersClear) {
                                    val box = probe.normBoxes()[node.id]
                                    val lifted = project.layers.liftOutOfStack(node.id).mapNode(node.id) {
                                        if (box != null) it.copy(anchor = Anchor.CENTER, x = box.cx, y = box.cy) else it
                                    }
                                    commitLayers(lifted)
                                }
                            }
                            if (node.type == LayerType.STACK && node.children.isNotEmpty()) {
                                BulkAction("Desagrupar", MIcons.Rounded.LayersClear) {
                                    commitLayers(project.layers.ungroupStack(node.id, probe.normBoxes()))
                                    onSelect(node.children.first().id)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickAddTile(label: String, icon: ImageVector, rotate: Float, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(58.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0x16FFFFFF))
            .border(1.dp, PrismColors.GlassBorder, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, null, tint = PrismColors.PureWhite, modifier = Modifier.size(18.dp).graphicsLayer { rotationZ = rotate })
        Spacer(Modifier.height(3.dp))
        Text(label, color = PrismColors.PureWhite, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun BulkAction(label: String, icon: ImageVector, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = PrismColors.PureWhite, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(3.dp))
        Text(label, color = PrismColors.PureWhite, fontSize = 10.sp)
    }
}

@Composable
private fun LayerBadge(text: String) {
    Text(
        text,
        color = PrismColors.PureWhite,
        fontSize = 9.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0x26FFFFFF))
            .padding(horizontal = 5.dp, vertical = 1.dp)
    )
}

@Composable
internal fun VectorPathPreview(
    paths: List<String>,
    srcW: Float,
    srcH: Float,
    tint: Color,
    modifier: Modifier = Modifier
) {
    val composePath = remember(paths) {
        Icons.path(paths).asComposePath().apply { fillType = PathFillType.EvenOdd }
    }
    Canvas(modifier = modifier) {
        val sw = srcW.coerceAtLeast(1f)
        val sh = srcH.coerceAtLeast(1f)
        val s = minOf(size.width / sw, size.height / sh) * 0.86f
        val dx = (size.width - sw * s) * 0.5f
        val dy = (size.height - sh * s) * 0.5f
        translate(left = dx, top = dy) {
            scale(scaleX = s, scaleY = s, pivot = androidx.compose.ui.geometry.Offset.Zero) {
                drawPath(path = composePath, color = tint)
            }
        }
    }
}

@Composable
internal fun NamedAssetsLibrarySection(
    node: LayerNode,
    project: Project,
    env: Env,
    globalsMap: Map<String, String>,
    update: ((LayerNode) -> LayerNode) -> Unit,
    onSaveFinished: () -> Unit,
    onAddCustomAsset: (String) -> Unit,
    onRenameCustomAsset: (String, String) -> Unit,
    onRemoveCustomAsset: (String) -> Unit
) {
    val ctx = LocalContext.current
    var showNewAliasDialog by remember { mutableStateOf(false) }
    var renameAliasTarget by remember { mutableStateOf<String?>(null) }
    var showFxAssetDialog by remember(node.id) { mutableStateOf(false) }

    StudioSection(
        title = "Biblioteca Visual de Ativos Nomeados",
        summary = if (node.fxAsset.isNotBlank()) "ƒx Ativo" else "${project.customAssets.size} ativo(s)",
        initiallyExpanded = true
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "SVGs, PNGs e Fotos para \$if(...)\$",
                fontSize = 11.sp,
                color = PrismColors.MutedZinc,
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(
                onClick = { showNewAliasDialog = true },
                shape = RoundedCornerShape(12.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, PrismColors.GlassBorderStrong),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Icon(MIcons.Rounded.Add, null, tint = PrismColors.PureWhite, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(3.dp))
                Text("Adicionar Ativo", fontSize = 10.sp, color = PrismColors.PureWhite)
            }
        }

        if (project.customAssets.isNotEmpty()) {
            val entries = remember(project.customAssets) { project.customAssets.entries.toList() }
            LazyRow(
                modifier = Modifier.fillMaxWidth().height(88.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(entries, key = { it.key }) { (alias, spec) ->
                    val decodedSvg = remember(spec) { Icons.decodeSvgAsset(spec) }
                    val thumb by produceState<Bitmap?>(initialValue = null, spec) {
                        value = if (decodedSvg != null) null else withContext(Dispatchers.IO) {
                            WallpaperCarousel.loadCustomAssetBitmap(ctx, spec, 128, 128)
                        }
                    }
                    val sel = node.fxAsset == alias ||
                        node.imageUri == alias ||
                        (node.type == LayerType.ICON && node.icon == alias)
                    Column(
                        modifier = Modifier
                            .width(82.dp)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (sel) PrismColors.PureWhite else Color(0x16FFFFFF))
                            .border(1.dp, if (sel) PrismColors.PureWhite else PrismColors.GlassBorder, RoundedCornerShape(14.dp))
                            .clickable {
                                update { cur ->
                                    when (cur.type) {
                                        LayerType.IMAGE -> cur.copy(imageUri = alias, fxAsset = "")
                                        LayerType.SVG -> if (decodedSvg != null) {
                                            cur.copy(svgData = decodedSvg.data, svgW = decodedSvg.w, svgH = decodedSvg.h, fxAsset = "")
                                        } else {
                                            cur.copy(fxAsset = alias)
                                        }
                                        LayerType.ICON -> cur.copy(fxAsset = alias)
                                        else -> cur.copy(fxAsset = alias)
                                    }
                                }
                                onSaveFinished()
                            }
                            .padding(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Box(Modifier.fillMaxWidth().weight(1f)) {
                            if (decodedSvg != null) {
                                VectorPathPreview(
                                    paths = decodedSvg.data,
                                    srcW = decodedSvg.w,
                                    srcH = decodedSvg.h,
                                    tint = if (sel) PrismColors.PureBlack else PrismColors.PureWhite,
                                    modifier = Modifier.size(34.dp).align(Alignment.Center)
                                )
                            } else if (thumb != null) {
                                Image(
                                    bitmap = thumb!!.asImageBitmap(),
                                    contentDescription = alias,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(38.dp)
                                        .align(Alignment.Center)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                            } else {
                                Icon(
                                    MIcons.Rounded.Wallpaper,
                                    contentDescription = null,
                                    tint = if (sel) PrismColors.PureBlack else PrismColors.MutedZinc,
                                    modifier = Modifier.size(24.dp).align(Alignment.Center)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(if (sel) Color(0x22000000) else Color(0x66000000))
                                    .clickable { onRemoveCustomAsset(alias) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    MIcons.Rounded.DeleteOutline,
                                    contentDescription = "Remover ativo",
                                    tint = if (sel) PrismColors.PureBlack else PrismColors.PureWhite,
                                    modifier = Modifier.size(11.dp)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { renameAliasTarget = alias }
                                .padding(horizontal = 3.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = alias,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (sel) PrismColors.PureBlack else PrismColors.PureWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Spacer(Modifier.width(2.dp))
                            Icon(
                                MIcons.Rounded.Edit,
                                contentDescription = "Renomear apelido",
                                tint = if (sel) PrismColors.PureBlack.copy(alpha = 0.7f) else PrismColors.MutedZinc,
                                modifier = Modifier.size(10.dp)
                            )
                        }
                    }
                }
            }
        }

        // Controle Ativo Dinâmico (fxAsset) com botão calculadora ƒx
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0x16FFFFFF))
                .border(1.dp, PrismColors.GlassBorder, RoundedCornerShape(12.dp))
                .clickable { showFxAssetDialog = true }
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(Modifier.weight(1f)) {
                Text("Ativo / Ícone Dinâmico (fxAsset)", fontSize = 10.sp, color = PrismColors.MutedZinc)
                Text(
                    text = node.fxAsset.ifBlank { "Opcional: \$if(wi(code) > 50, \"chuva\", \"sol\")\$" },
                    fontSize = 12.sp,
                    color = if (node.fxAsset.isBlank()) PrismColors.MutedZinc else PrismColors.PureWhite,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            FxCalculatorButton(
                active = node.fxAsset.isNotBlank(),
                onClick = { showFxAssetDialog = true }
            )
        }
    }

    if (showNewAliasDialog) {
        FocusedInputDialog(
            title = "Apelido do Ativo (SVG / Imagem)",
            initialValue = "",
            placeholder = "sol",
            exampleHint = "Ex: sol, lua, chuva, capa (em seguida escolha SVG, PNG ou WebP)",
            confirmLabel = "Escolher Arquivo",
            onDismiss = { showNewAliasDialog = false },
            onConfirm = { raw ->
                val alias = raw.trim().lowercase().replace(" ", "_").ifBlank { "ativo_${project.customAssets.size + 1}" }
                showNewAliasDialog = false
                onAddCustomAsset(alias)
            }
        )
    }

    renameAliasTarget?.let { oldAlias ->
        FocusedInputDialog(
            title = "Editar Apelido do Ativo",
            initialValue = oldAlias,
            placeholder = "chuva",
            exampleHint = "Use este apelido em \$if(..., \"$oldAlias\", \"sol\")\$",
            confirmLabel = "Renomear",
            onDismiss = { renameAliasTarget = null },
            onConfirm = { raw ->
                onRenameCustomAsset(oldAlias, raw)
                renameAliasTarget = null
            }
        )
    }

    if (showFxAssetDialog) {
        FxExpressionDialog(
            title = "Ativo / Ícone Dinâmico",
            initialValue = node.fxAsset,
            placeholder = "\$if(ai(isday), \"sol\", \"lua\")\$",
            exampleHint = "Retorne o apelido de um ativo (ex: \"sol\", \"chuva\") ou nome de ícone (ex: \"sun\", \"rain\")",
            env = env,
            globals = globalsMap,
            projectGlobals = project.globals,
            onDismiss = { showFxAssetDialog = false },
            onConfirm = { next ->
                update { it.copy(fxAsset = next) }
                onSaveFinished()
                showFxAssetDialog = false
            }
        )
    }
}

