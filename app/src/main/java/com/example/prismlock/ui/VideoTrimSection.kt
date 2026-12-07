package com.example.prismlock.ui

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.prismlock.model.Project
import com.example.prismlock.model.VideoTrim
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs

private const val TRIM_THUMBS = 8
private const val MIN_SEGMENT_MS = 300L

private fun formatMs(ms: Long): String {
    val totalTenths = ms / 100
    val tenths = totalTenths % 10
    val secs = (totalTenths / 10) % 60
    val mins = totalTenths / 600
    return "%d:%02d.%d".format(mins, secs, tenths)
}

/**
 * Corte do vídeo no estilo galeria/WhatsApp: tira de quadros com alças de início e fim.
 * O trecho vale para a tela de bloqueio; "Tocar uma vez" para no fim do trecho a cada vez que a tela liga.
 */
@Composable
internal fun VideoTrimSection(
    uri: String,
    mediaKey: String,
    project: Project,
    onCommit: (Project) -> Unit
) {
    val ctx = LocalContext.current
    val trim = project.videoTrims[mediaKey] ?: VideoTrim()
    val durationMs by produceState(initialValue = 0L, uri) {
        value = withContext(Dispatchers.IO) {
            val r = MediaMetadataRetriever()
            try {
                r.setDataSource(ctx, Uri.parse(uri))
                r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            } catch (e: RuntimeException) {
                android.util.Log.w("PrismVideoTrim", "Sem duração para o vídeo", e)
                0L
            } finally {
                r.release()
            }
        }
    }
    val thumbs by produceState<List<Bitmap>>(initialValue = emptyList(), uri, durationMs) {
        if (durationMs <= 0L) return@produceState
        value = withContext(Dispatchers.IO) {
            val r = MediaMetadataRetriever()
            try {
                r.setDataSource(ctx, Uri.parse(uri))
                (0 until TRIM_THUMBS).mapNotNull { i ->
                    val tUs = (durationMs * 1000L) * (2 * i + 1) / (2 * TRIM_THUMBS)
                    r.getScaledFrameAtTime(tUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 72, 128)
                }
            } catch (e: RuntimeException) {
                android.util.Log.w("PrismVideoTrim", "Sem quadros para a tira", e)
                emptyList()
            } finally {
                r.release()
            }
        }
    }
    if (durationMs <= 0L) return

    val committedStart = (trim.startMs.toFloat() / durationMs).coerceIn(0f, 1f)
    val committedEnd = if (trim.endMs > 0L) (trim.endMs.toFloat() / durationMs).coerceIn(0f, 1f) else 1f
    var startF by remember(mediaKey, durationMs) { mutableFloatStateOf(committedStart) }
    var endF by remember(mediaKey, durationMs) { mutableFloatStateOf(committedEnd) }
    LaunchedEffect(committedStart, committedEnd) {
        startF = committedStart
        endF = committedEnd
    }
    val minF = (MIN_SEGMENT_MS.toFloat() / durationMs).coerceAtMost(0.5f)
    val currentProject by rememberUpdatedState(project)
    val currentTrim by rememberUpdatedState(trim)
    val currentOnCommit by rememberUpdatedState(onCommit)

    fun commit(next: VideoTrim) {
        val p = currentProject
        val map = if (next.isDefault) p.videoTrims - mediaKey else p.videoTrims + (mediaKey to next)
        currentOnCommit(p.copy(videoTrims = map))
    }

    StudioSection(
        title = "Trecho do vídeo",
        summary = if (trim.isDefault) "Vídeo inteiro" else if (trim.loop) "Repete trecho" else "Toca e congela",
        initiallyExpanded = true
    ) {
        val startMs = (startF * durationMs).toLong()
        val endMs = (endF * durationMs).toLong()
        Text(
            "${formatMs(startMs)} – ${formatMs(endMs)} · ${"%.1f".format((endMs - startMs) / 1000f)} s",
            color = PrismColors.PureWhite,
            fontSize = 12.sp
        )
        Box(
            Modifier
                .fillMaxWidth()
                .height(56.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(PrismColors.CarbonBlack)
                .pointerInput(mediaKey, durationMs) {
                    var dragStart = true
                    detectDragGestures(
                        onDragStart = { pos ->
                            val f = pos.x / size.width
                            dragStart = abs(f - startF) <= abs(f - endF)
                        },
                        onDragEnd = {
                            val s = (startF * durationMs).toLong()
                            val e = (endF * durationMs).toLong()
                            commit(currentTrim.copy(startMs = if (startF <= 0.001f) 0L else s, endMs = if (endF >= 0.999f) 0L else e))
                        },
                        onDragCancel = {
                            val t = currentTrim
                            startF = (t.startMs.toFloat() / durationMs).coerceIn(0f, 1f)
                            endF = if (t.endMs > 0L) (t.endMs.toFloat() / durationMs).coerceIn(0f, 1f) else 1f
                        }
                    ) { change, amount ->
                        change.consume()
                        val d = amount.x / size.width
                        if (dragStart) startF = (startF + d).coerceIn(0f, endF - minF)
                        else endF = (endF + d).coerceIn(startF + minF, 1f)
                    }
                }
                .drawWithContent {
                    drawContent()
                    val w = size.width
                    val h = size.height
                    val l = startF * w
                    val r = endF * w
                    val dim = Color(0xB3000000)
                    if (l > 0f) drawRect(dim, Offset.Zero, Size(l, h))
                    if (r < w) drawRect(dim, Offset(r, 0f), Size(w - r, h))
                    val handle = 12.dp.toPx()
                    drawRoundRect(Color.White, Offset(l, 0f), Size((r - l).coerceAtLeast(1f), h), CornerRadius(8.dp.toPx()), style = Stroke(3.dp.toPx()))
                    drawRoundRect(Color.White, Offset(l, 0f), Size(handle, h), CornerRadius(6.dp.toPx()))
                    drawRoundRect(Color.White, Offset(r - handle, 0f), Size(handle, h), CornerRadius(6.dp.toPx()))
                    val grip = Color(0xFF111111)
                    drawLine(grip, Offset(l + handle / 2, h * 0.35f), Offset(l + handle / 2, h * 0.65f), strokeWidth = 2.dp.toPx())
                    drawLine(grip, Offset(r - handle / 2, h * 0.35f), Offset(r - handle / 2, h * 0.65f), strokeWidth = 2.dp.toPx())
                }
        ) {
            Row(Modifier.fillMaxWidth().fillMaxHeight()) {
                thumbs.forEach { bmp ->
                    Image(
                        bitmap = remember(bmp) { bmp.asImageBitmap() },
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            FilterChip(
                selected = trim.loop,
                onClick = { commit(trim.copy(loop = true)) },
                label = { Text("Repetir trecho", fontSize = 11.sp) },
                colors = prismFilterChipColors(),
                border = prismFilterChipBorder(trim.loop)
            )
            FilterChip(
                selected = !trim.loop,
                onClick = { commit(trim.copy(loop = false)) },
                label = { Text("Tocar uma vez e congelar", fontSize = 11.sp) },
                colors = prismFilterChipColors(),
                border = prismFilterChipBorder(!trim.loop)
            )
        }
        if (!trim.isDefault) {
            TextButton(onClick = { commit(VideoTrim()) }) {
                Text("Voltar ao vídeo inteiro", color = PrismColors.MutedZinc, fontSize = 11.sp)
            }
        }
        Text(
            if (trim.loop) "O trecho escolhido fica repetindo enquanto a tela de bloqueio está acesa."
            else "Cada vez que a tela liga, o vídeo toca do início ao fim do trecho e para no último quadro.",
            color = PrismColors.MutedZinc,
            fontSize = 10.sp
        )
    }
}
