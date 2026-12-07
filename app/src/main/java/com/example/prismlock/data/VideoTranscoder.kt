package com.example.prismlock.data

import android.content.Context
import android.media.MediaMetadataRetriever
import android.util.Log
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Reduz vídeos maiores que a tela (4K, HEVC 10 bits etc.) para no máximo [MAX_SHORT_SIDE] px no lado
 * curto, em H.264 sem áudio, uma única vez no import. Assim o MediaPlayer do :wallpaper nunca aloca
 * buffers de decodificador 4K. Só roda no processo da interface.
 */
object VideoTranscoder {
    private const val TAG = "VideoTranscoder"
    const val MAX_SHORT_SIDE = 1080

    /** Tamanho exibido (rotação aplicada) ou null se não der para ler. */
    fun displaySize(file: File): Pair<Int, Int>? {
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(file.absolutePath)
            val w = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: return null
            val h = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: return null
            val rot = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            if (rot % 180 != 0) h to w else w to h
        } catch (e: RuntimeException) {
            Log.w(TAG, "Metadados ilegíveis em ${file.name}", e)
            null
        } finally {
            r.release()
        }
    }

    /** Tamanho alvo mantendo a proporção, com lados pares; null se já cabe. */
    fun targetSize(w: Int, h: Int, maxShort: Int = MAX_SHORT_SIDE): Pair<Int, Int>? {
        val short = min(w, h)
        if (short <= maxShort || short <= 0) return null
        val s = maxShort.toDouble() / short
        fun even(v: Double) = max(2, (v / 2.0).roundToInt() * 2)
        return even(w * s) to even(h * s)
    }

    /**
     * Transcodifica [input] para [output]. Devolve true se gerou o arquivo. [onProgress] recebe 0..100.
     * O Transformer exige um Looper, então a exportação roda na main; a decodificação é em hardware.
     */
    suspend fun downscale(ctx: Context, input: File, output: File, w: Int, h: Int, onProgress: (Int) -> Unit): Boolean =
        withContext(Dispatchers.Main) {
            coroutineScope {
                val transformer = Transformer.Builder(ctx.applicationContext)
                    .setVideoMimeType(MimeTypes.VIDEO_H264)
                    .build()
                val item = EditedMediaItem.Builder(MediaItem.fromUri(android.net.Uri.fromFile(input)))
                    .setRemoveAudio(true)
                    .setEffects(Effects(emptyList(), listOf(Presentation.createForWidthAndHeight(w, h, Presentation.LAYOUT_SCALE_TO_FIT))))
                    .build()
                val poll = launch {
                    val holder = ProgressHolder()
                    while (true) {
                        if (transformer.getProgress(holder) == Transformer.PROGRESS_STATE_AVAILABLE) onProgress(holder.progress)
                        delay(250)
                    }
                }
                val ok = suspendCancellableCoroutine { cont ->
                    transformer.addListener(object : Transformer.Listener {
                        override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                            if (cont.isActive) cont.resume(true)
                        }

                        override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                            Log.w(TAG, "Falha ao reduzir ${input.name}", exportException)
                            if (cont.isActive) cont.resume(false)
                        }
                    })
                    cont.invokeOnCancellation { transformer.cancel() }
                    transformer.start(item, output.absolutePath)
                }
                poll.cancel()
                ok && output.isFile && output.length() > 0L
            }
        }
}
