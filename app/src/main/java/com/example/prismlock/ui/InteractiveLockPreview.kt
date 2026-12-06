package com.example.prismlock.ui

import android.graphics.Bitmap
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.prismlock.data.Env
import com.example.prismlock.engine.Dynamic
import com.example.prismlock.engine.HitBox
import com.example.prismlock.engine.KustomFormulaEngine
import com.example.prismlock.engine.LiquidGlassRenderer
import com.example.prismlock.engine.TouchActionExecutor
import com.example.prismlock.engine.WallpaperBaker
import com.example.prismlock.model.Fill
import com.example.prismlock.model.LayerNode
import com.example.prismlock.model.LayerType
import com.example.prismlock.model.Project
import com.example.prismlock.model.find
import com.example.prismlock.model.flatten
import com.example.prismlock.model.parentOf
import com.example.prismlock.wallpaper.VideoWallpaperRenderer
import com.example.prismlock.wallpaper.WallpaperCarousel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import kotlin.math.abs
import kotlin.math.roundToInt

private data class PreparedPreview(
    val project: Project,
    val bg: Bitmap?,
    val depth: Bitmap?,
    val env: Env,
    val version: Int
)

private fun hitTestLayer(
    hits: List<HitBox>,
    layers: List<LayerNode>,
    x: Float,
    y: Float,
    minTouchPx: Float
): HitBox? {
    val pt = floatArrayOf(x, y)
    for (box in hits.asReversed()) {
        val node = layers.find(box.id) ?: continue
        if (node.locked || node.type == LayerType.DEPTH) continue
        pt[0] = x
        pt[1] = y
        box.invMatrix.mapPoints(pt)
        val padX = ((minTouchPx - box.localW) * 0.5f).coerceAtLeast(12f)
        val padY = ((minTouchPx - box.localH) * 0.5f).coerceAtLeast(12f)
        if (pt[0] in -padX..(box.localW + padX) && pt[1] in -padY..(box.localH + padY)) return box
    }
    return null
}

@OptIn(FlowPreview::class)
@Composable
fun InteractiveLockPreview(
    renderer: LiquidGlassRenderer,
    project: Project,
    selectedId: String?,
    bgBitmap: Bitmap?,
    depthBitmap: Bitmap?,
    activePreviewUri: String? = null,
    env: Env,
    previewLocked: Boolean = true,
    testTouchMode: Boolean = false,
    onTriggerLayerTouch: (LayerNode) -> Unit = {},
    onSelectLayer: (String?) -> Unit,
    onUpdateLayer: (String, (LayerNode) -> LayerNode) -> Unit,
    onFlushSave: () -> Unit,
    onDragStateChange: (Boolean) -> Unit = {},
    blurRefreshTick: Int = 0,
    motionNormX: Float = 0f,
    motionNormY: Float = 0f,
    allowTiltDrag: Boolean = false,
    modifier: Modifier = Modifier
) {
    val ctx = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val minTouchPx = with(density) { 48.dp.toPx() }
    val marginPx = with(density) { 24.dp.toPx() }
    val snapRadiusPx = with(density) { 12.dp.toPx() }

    val currentProject by rememberUpdatedState(project)
    val currentSelectedId by rememberUpdatedState(selectedId)
    val currentBg by rememberUpdatedState(bgBitmap)
    val currentDepth by rememberUpdatedState(depthBitmap)
    val currentPreviewLocked by rememberUpdatedState(previewLocked)
    val currentTestTouchMode by rememberUpdatedState(testTouchMode)
    val currentAllowTiltDrag by rememberUpdatedState(allowTiltDrag)
    val currentEnv by rememberUpdatedState(env.copy(locked = previewLocked))
    val tiltX = remember { androidx.compose.animation.core.Animatable(0f) }
    val tiltY = remember { androidx.compose.animation.core.Animatable(0f) }
    val tiltScope = androidx.compose.runtime.rememberCoroutineScope()

    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var preparedVersion by remember(project.id) { mutableStateOf(0) }
    val currentBlurRefreshTick by rememberUpdatedState(blurRefreshTick)
    val blurUiHandler = remember { android.os.Handler(android.os.Looper.getMainLooper()) }
    DisposableEffect(renderer, project.id) {
        renderer.onInteractiveBlurReady = {
            blurUiHandler.post { preparedVersion++ }
        }
        onDispose {
            renderer.onInteractiveBlurReady = null
        }
    }
    var videoFrameTick by remember { mutableIntStateOf(0) }
    var secondsTick by remember { mutableIntStateOf(0) }
    val hasSecondsLayer = remember(project.layers) {
        Dynamic.hasSeconds(project)
    }
    LaunchedEffect(hasSecondsLayer, lifecycleOwner) {
        if (!hasSecondsLayer) return@LaunchedEffect
        // Ticks only while visible, aligned to the wall-clock second (one wake per second, none in background).
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                kotlinx.coroutines.delay(1000L - System.currentTimeMillis() % 1000L)
                secondsTick++
            }
        }
    }
    val hitBoxes = remember(project.id) { mutableListOf<HitBox>() }
    var selectedHitRect by remember(project.id) { mutableStateOf<RectF?>(null) }
    var snapLineX by remember(project.id) { mutableStateOf<Float?>(null) }
    var snapLineY by remember(project.id) { mutableStateOf<Float?>(null) }
    var activeDraggingLayerId by remember(project.id) { mutableStateOf<String?>(null) }
    val currentActiveDragId by rememberUpdatedState(activeDraggingLayerId)
    val currentOnUpdateLayer by rememberUpdatedState(onUpdateLayer)
    val currentOnSelectLayer by rememberUpdatedState(onSelectLayer)
    val currentOnFlushSave by rememberUpdatedState(onFlushSave)
    val currentOnTriggerLayerTouch by rememberUpdatedState(onTriggerLayerTouch)
    var isDraggingStretch by remember(project.id) { mutableStateOf(false) }
    val currentDraggingStretch by rememberUpdatedState(isDraggingStretch)
    var isCanvasGestureActive by remember(project.id) { mutableStateOf(false) }
    val currentOnDragStateChange by rememberUpdatedState(onDragStateChange)
    val isEditorDragging = isCanvasGestureActive || isDraggingStretch
    LaunchedEffect(isEditorDragging) { currentOnDragStateChange(isEditorDragging) }
    DisposableEffect(Unit) {
        onDispose { currentOnDragStateChange(false) }
    }

    val isVideoPreview by produceState(initialValue = false, activePreviewUri) {
        value = activePreviewUri != null && withContext(Dispatchers.IO) {
            WallpaperCarousel.isVideoUri(ctx, activePreviewUri)
        }
    }
    val mainHandler = remember { android.os.Handler(android.os.Looper.getMainLooper()) }
    var previewVideoRenderer by remember { mutableStateOf<VideoWallpaperRenderer?>(null) }

    DisposableEffect(isVideoPreview) {
        if (!isVideoPreview) {
            previewVideoRenderer?.release()
            previewVideoRenderer = null
            renderer.clearLiveVideoMode()
            onDispose { }
        } else {
            val vr = VideoWallpaperRenderer(
                context = ctx,
                onPlaybackError = { _, _ ->
                    mainHandler.post {
                        android.widget.Toast.makeText(
                            ctx,
                            "Este vídeo não toca neste aparelho. A tela vai usar o primeiro quadro.",
                            android.widget.Toast.LENGTH_LONG
                        ).show()
                    }
                }
            ) {
                mainHandler.post { videoFrameTick++ }
            }
            previewVideoRenderer = vr
            onDispose {
                vr.release()
                if (previewVideoRenderer === vr) previewVideoRenderer = null
                renderer.clearLiveVideoMode()
            }
        }
    }

    DisposableEffect(lifecycleOwner, previewVideoRenderer, isVideoPreview) {
        val observer = LifecycleEventObserver { _, event ->
            val vr = previewVideoRenderer ?: return@LifecycleEventObserver
            when (event) {
                Lifecycle.Event.ON_RESUME -> if (isVideoPreview) vr.play()
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> vr.pause()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val primaryBlurPx = WallpaperBaker.resolvePrimaryBlurPx(project, 1f)
    LaunchedEffect(isVideoPreview, activePreviewUri, canvasSize, previewVideoRenderer, primaryBlurPx) {
        val vr = previewVideoRenderer ?: return@LaunchedEffect
        val uri = activePreviewUri ?: return@LaunchedEffect
        if (isVideoPreview && canvasSize.width > 0 && canvasSize.height > 0) {
            val (bw, bh) = WallpaperBaker.baseSizeForPhysical(canvasSize.width, canvasSize.height)
            val blurPx = WallpaperBaker.resolvePrimaryBlurPx(currentProject, bw / 1080f)
            vr.setSource(uri, bw, bh, blurPx)
            vr.play()
        }
    }

    LaunchedEffect(renderer, project.id) {
        renderer.clearShaderCachesForHome()
        renderer.setAllowStaleLensOnMiss(true)
        snapshotFlow {
            Triple(
                PreparedPreview(currentProject, currentBg, currentDepth, currentEnv, currentBlurRefreshTick),
                canvasSize,
                currentActiveDragId != null || currentDraggingStretch || renderer.interactiveBlur
            )
        }.filter { !it.third }.debounce(160).conflate().collect { (frame, sz, _) ->
            val needsLensOrBlur = frame.project.layers.flatten().any { (n, _) ->
                !n.hidden && (n.fill == Fill.CRYSTAL || n.fill == Fill.GLASS)
            }
            if (needsLensOrBlur && sz.width > 0 && sz.height > 0) {
                val (bw, bh) = WallpaperBaker.baseSizeForPhysical(sz.width, sz.height)
                withContext(Dispatchers.Default) {
                    renderer.prepareFrameAssets(
                        w = bw,
                        h = bh,
                        project = frame.project,
                        bg = frame.bg,
                        env = frame.env,
                        now = LocalDateTime.now()
                    )
                }
                preparedVersion++
            }
        }
    }

    val selected = project.layers.find(selectedId)

    Box(modifier = modifier.fillMaxSize().background(Color.Black)) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer()
                .onSizeChanged { canvasSize = it }
                .pointerInput(minTouchPx, marginPx, snapRadiusPx) {
                    val touchSlop = viewConfiguration.touchSlop
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val vw = size.width.toFloat().coerceAtLeast(1f)
                        val vh = size.height.toFloat().coerceAtLeast(1f)
                        val (bwInt, bhInt) = WallpaperBaker.baseSizeForPhysical(size.width, size.height)
                        val cw = bwInt.toFloat().coerceAtLeast(1f)
                        val ch = bhInt.toFloat().coerceAtLeast(1f)
                        val sxScale = vw / cw
                        val syScale = vh / ch

                        val startPos = down.position
                        val picked = hitTestLayer(
                            hitBoxes,
                            currentProject.layers,
                            startPos.x / sxScale,
                            startPos.y / syScale,
                            minTouchPx / sxScale
                        )
                        val rootId = picked?.id?.let { pid ->
                            generateSequence(pid) { cur -> currentProject.layers.parentOf(cur)?.id }.last()
                        }
                        val rootNode = rootId?.let { currentProject.layers.find(it) }?.takeIf { !it.locked }
                        val lockedDragId = if (!currentTestTouchMode && rootNode != null) rootId else null
                        activeDraggingLayerId = lockedDragId

                        val rootBox = lockedDragId?.let { id -> hitBoxes.firstOrNull { it.id == id }?.rect }
                        var rawX = rootNode?.x ?: 0f
                        var rawY = rootNode?.y ?: 0f
                        var boxW = rootBox?.width() ?: 0f
                        var boxH = rootBox?.height() ?: 0f
                        var boxOffsetX = if (rootBox != null && rootNode != null) rootBox.left - rootNode.x * cw else 0f
                        var boxOffsetY = if (rootBox != null && rootNode != null) rootBox.top - rootNode.y * ch else 0f
                        var wasMultiTouch = false
                        val baseMarginX = marginPx / sxScale
                        val baseMarginY = marginPx / syScale
                        val baseSnapX = snapRadiusPx / sxScale
                        val baseSnapY = snapRadiusPx / syScale
                        var movedPastSlop = false
                        var totalPan = Offset.Zero
                        var lastSnapX: Float? = null
                        var lastSnapY: Float? = null

                        try {
                            do {
                                val event = awaitPointerEvent()
                                val pressedCount = event.changes.count { it.pressed }
                                if (pressedCount >= 2) {
                                    wasMultiTouch = true
                                    movedPastSlop = true
                                    isCanvasGestureActive = true
                                    val targetId = lockedDragId ?: currentSelectedId?.let { sid ->
                                        generateSequence(sid) { cur -> currentProject.layers.parentOf(cur)?.id }.last()
                                    }
                                    val targetNode = targetId?.let { currentProject.layers.find(it) }
                                    if (targetNode != null && !targetNode.locked) {
                                        val zoom = event.calculateZoom()
                                        val rot = event.calculateRotation()
                                        if (zoom != 1f || rot != 0f) {
                                            currentOnUpdateLayer(targetNode.id) {
                                                val rawRot = (it.rotation + rot + 180f).mod(360f) - 180f
                                                it.copy(
                                                    scale = (it.scale * zoom).coerceIn(0.25f, 4f),
                                                    rotation = rawRot
                                                )
                                            }
                                        }
                                    }
                                    event.changes.forEach { it.consume() }
                                } else if (pressedCount == 1) {
                                    if (wasMultiTouch) {
                                        // Pinch/rotate changed the box: re-anchor the one-finger drag to the fresh geometry.
                                        wasMultiTouch = false
                                        val freshNode = lockedDragId?.let { currentProject.layers.find(it) }
                                        val freshBox = lockedDragId?.let { id -> hitBoxes.firstOrNull { it.id == id }?.rect }
                                        if (freshNode != null && freshBox != null) {
                                            rawX = freshNode.x
                                            rawY = freshNode.y
                                            boxW = freshBox.width()
                                            boxH = freshBox.height()
                                            boxOffsetX = freshBox.left - freshNode.x * cw
                                            boxOffsetY = freshBox.top - freshNode.y * ch
                                        }
                                    }
                                    val pan = event.calculatePan()
                                    totalPan += pan
                                    if (!movedPastSlop && totalPan.getDistance() > touchSlop) {
                                        movedPastSlop = true
                                        if (picked != null) currentOnSelectLayer(picked.id)
                                        if (lockedDragId != null) isCanvasGestureActive = true
                                    }
                                    val dragId = lockedDragId
                                    if (dragId == null && currentAllowTiltDrag && pan != Offset.Zero) {
                                        movedPastSlop = true
                                        tiltScope.launch {
                                            val nx = (tiltX.value + pan.x / (vw * 0.35f)).coerceIn(-1f, 1f)
                                            val ny = (tiltY.value + pan.y / (vh * 0.35f)).coerceIn(-1f, 1f)
                                            tiltX.snapTo(nx)
                                            tiltY.snapTo(ny)
                                        }
                                        event.changes.forEach { it.consume() }
                                    } else if (movedPastSlop && dragId != null && pan != Offset.Zero) {
                                        rawX = (rawX + (pan.x / sxScale) / cw).coerceIn(0f, 1f)
                                        rawY = (rawY + (pan.y / syScale) / ch).coerceIn(0f, 1f)

                                        val rawLeft = rawX * cw + boxOffsetX
                                        val rawCenterX = rawLeft + boxW * 0.5f
                                        val rawRight = rawLeft + boxW
                                        var nx = rawX
                                        val sX: Float? = when {
                                            abs(rawCenterX - cw * 0.5f) <= baseSnapX -> {
                                                nx = ((cw * 0.5f - boxW * 0.5f - boxOffsetX) / cw).coerceIn(0f, 1f)
                                                cw * 0.5f
                                            }
                                            abs(rawLeft - baseMarginX) <= baseSnapX -> {
                                                nx = ((baseMarginX - boxOffsetX) / cw).coerceIn(0f, 1f)
                                                baseMarginX
                                            }
                                            abs(rawRight - (cw - baseMarginX)) <= baseSnapX -> {
                                                nx = ((cw - baseMarginX - boxW - boxOffsetX) / cw).coerceIn(0f, 1f)
                                                cw - baseMarginX
                                            }
                                            else -> null
                                        }

                                        val rawTop = rawY * ch + boxOffsetY
                                        val rawCenterY = rawTop + boxH * 0.5f
                                        val rawBottom = rawTop + boxH
                                        var ny = rawY
                                        val sY: Float? = when {
                                            abs(rawCenterY - ch * 0.5f) <= baseSnapY -> {
                                                ny = ((ch * 0.5f - boxH * 0.5f - boxOffsetY) / ch).coerceIn(0f, 1f)
                                                ch * 0.5f
                                            }
                                            abs(rawTop - baseMarginY) <= baseSnapY -> {
                                                ny = ((baseMarginY - boxOffsetY) / ch).coerceIn(0f, 1f)
                                                baseMarginY
                                            }
                                            abs(rawBottom - (ch - baseMarginY)) <= baseSnapY -> {
                                                ny = ((ch - baseMarginY - boxH - boxOffsetY) / ch).coerceIn(0f, 1f)
                                                ch - baseMarginY
                                            }
                                            else -> null
                                        }

                                        if ((sX != null && sX != lastSnapX) || (sY != null && sY != lastSnapY)) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        lastSnapX = sX
                                        lastSnapY = sY
                                        snapLineX = sX?.let { it * sxScale }
                                        snapLineY = sY?.let { it * syScale }
                                        currentOnUpdateLayer(dragId) { it.copy(x = nx, y = ny) }
                                        event.changes.forEach { it.consume() }
                                    }
                                }
                            } while (event.changes.any { it.pressed })
                        } finally {
                            isCanvasGestureActive = false
                            activeDraggingLayerId = null
                            snapLineX = null
                            snapLineY = null
                        }

                        if (!movedPastSlop) {
                            if (currentTestTouchMode) {
                                val hitAction = TouchActionExecutor.hitTestActionable(
                                    hitBoxes,
                                    currentProject.layers,
                                    startPos.x / sxScale,
                                    startPos.y / syScale,
                                    minTouchPx / sxScale
                                )
                                if (hitAction != null) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    currentOnSelectLayer(hitAction.id)
                                    currentOnTriggerLayerTouch(hitAction)
                                } else {
                                    currentOnSelectLayer(picked?.id)
                                }
                            } else {
                                currentOnSelectLayer(picked?.id)
                            }
                        } else {
                            currentOnFlushSave()
                        }
                        if (tiltX.value != 0f || tiltY.value != 0f) {
                            tiltScope.launch { tiltX.animateTo(0f, PrismMotion.ExpandFloatSpring) }
                            tiltScope.launch { tiltY.animateTo(0f, PrismMotion.ExpandFloatSpring) }
                        }
                    }
                }
        ) {
            val viewW = size.width.roundToInt().coerceAtLeast(1)
            val viewH = size.height.roundToInt().coerceAtLeast(1)
            val (baseW, baseH) = WallpaperBaker.baseSizeForPhysical(viewW, viewH)
            val sxScale = size.width / baseW.toFloat()
            val syScale = size.height / baseH.toFloat()

            drawRect(Color.Black, blendMode = BlendMode.Clear)
            drawRect(Color.Black)

            val ver = preparedVersion
            val vTick = videoFrameTick
            val sTick = secondsTick
            if (ver >= 0 && vTick >= 0 && sTick >= 0) {
                drawIntoCanvas { c ->
                    c.nativeCanvas.drawColor(android.graphics.Color.BLACK, android.graphics.PorterDuff.Mode.CLEAR)
                    c.nativeCanvas.drawColor(android.graphics.Color.BLACK)
                    val drewLiveVideo = if (isVideoPreview) {
                        previewVideoRenderer?.withCurrentFrame { frame ->
                            renderer.drawLiveVideoFrame(
                                canvas = c.nativeCanvas,
                                viewW = viewW,
                                viewH = viewH,
                                baseW = baseW,
                                baseH = baseH,
                                project = project,
                                sharpBmp = frame.sharpBitmap,
                                sharpShader = frame.sharpShader,
                                frostedBmp = frame.frostedBitmap,
                                frostedShader = frame.frostedShader,
                                env = env.copy(locked = currentPreviewLocked),
                                now = LocalDateTime.now(),
                                hits = hitBoxes
                            )
                            true
                        } ?: false
                    } else false

                    if (!drewLiveVideo) {
                        val now = LocalDateTime.now()
                        val timeKey = if (hasSecondsLayer) {
                            "${now.year}-${now.dayOfYear}-${now.hour}:${now.minute}:${now.second}"
                        } else {
                            "${now.year}-${now.dayOfYear}-${now.hour}:${now.minute}"
                        }
                        val lockedEnv = env.copy(locked = currentPreviewLocked)
                        val sceneCacheKey = buildString {
                            append(project.hashCode()).append('|')
                            append(System.identityHashCode(bgBitmap)).append(':')
                            append(bgBitmap?.generationId ?: 0).append('|')
                            append(System.identityHashCode(depthBitmap)).append(':')
                            append(depthBitmap?.generationId ?: 0).append('|')
                            append(baseW).append('x').append(baseH).append('|')
                            append(viewW).append('x').append(viewH).append('|')
                            append(timeKey).append('|')
                            append(lockedEnv.hashCode()).append('|')
                            append(ver).append('|')
                            append(blurRefreshTick)
                        }
                        val effMotionX = (motionNormX + tiltX.value).coerceIn(-1f, 1f)
                        val effMotionY = (motionNormY + tiltY.value).coerceIn(-1f, 1f)
                        renderer.renderScaledBaseFrame(
                            canvas = c.nativeCanvas,
                            viewW = viewW,
                            viewH = viewH,
                            baseW = baseW,
                            baseH = baseH,
                            project = project,
                            bg = bgBitmap,
                            depthMask = depthBitmap,
                            env = lockedEnv,
                            now = now,
                            hits = hitBoxes,
                            cacheKey = sceneCacheKey,
                            motionNormX = effMotionX,
                            motionNormY = effMotionY
                        )
                    }
                }
            }
            val dash = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f)
            snapLineX?.let { sx ->
                drawLine(Color(0xD9FFFFFF), Offset(sx, 0f), Offset(sx, size.height), strokeWidth = 2f, pathEffect = dash)
            }
            snapLineY?.let { sy ->
                drawLine(Color(0xD9FFFFFF), Offset(0f, sy), Offset(size.width, sy), strokeWidth = 2f, pathEffect = dash)
            }
            val selBox = hitBoxes.firstOrNull { it.id == currentSelectedId }
            val mappedRect = selBox?.rect?.let { r ->
                RectF(r.left * sxScale, r.top * syScale, r.right * sxScale, r.bottom * syScale)
            }
            if (selectedHitRect != mappedRect) {
                selectedHitRect = mappedRect
            }
            mappedRect?.let { r ->
                drawRect(
                    color = PrismColors.PureWhite,
                    topLeft = Offset(r.left - 6f, r.top - 6f),
                    size = Size(r.width() + 12f, r.height() + 12f),
                    style = Stroke(width = 2.5f)
                )
            }
        }

        val hasSelectedHitRect by remember { derivedStateOf { selectedHitRect != null } }
        if (selected != null && selected.type == LayerType.TEXT && !selected.locked && hasSelectedHitRect) {
            val stretchLayerId = selected.id
            Box(
                modifier = Modifier
                    .offset {
                        val rect = selectedHitRect ?: return@offset IntOffset.Zero
                        IntOffset(
                            rect.centerX().roundToInt() - 38.dp.roundToPx(),
                            (rect.bottom + 14f).roundToInt() - 12.dp.roundToPx()
                        )
                    }
                    .size(width = 76.dp, height = 24.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(PrismColors.PureWhite)
                    .pointerInput(stretchLayerId) {
                        try {
                            detectDragGestures(
                                onDragStart = { isDraggingStretch = true },
                                onDragEnd = { isDraggingStretch = false; currentOnFlushSave() },
                                onDragCancel = { isDraggingStretch = false; currentOnFlushSave() }
                            ) { change, dragAmount ->
                                change.consume()
                                currentOnUpdateLayer(stretchLayerId) { it.copy(stretch = (it.stretch + dragAmount.y / 140f).coerceIn(1f, 3f)) }
                            }
                        } finally {
                            if (isDraggingStretch) {
                                isDraggingStretch = false
                                currentOnFlushSave()
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Text("${"%.2f".format(selected.stretch)}x", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.Black)
            }
        }
    }
}
