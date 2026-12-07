package com.example.prismlock.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.SizeF
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import android.widget.Toast
import com.example.prismlock.engine.HitBox
import com.example.prismlock.MainActivity
import com.example.prismlock.R
import com.example.prismlock.data.EnvProvider
import com.example.prismlock.data.ProjectStore
import com.example.prismlock.engine.FontManager
import com.example.prismlock.engine.LiquidGlassRenderer
import com.example.prismlock.engine.TouchActionExecutor
import com.example.prismlock.model.Project
import com.example.prismlock.model.WIDGET_ASPECT_MAX
import com.example.prismlock.model.WIDGET_ASPECT_MIN
import com.example.prismlock.model.flatten
import com.example.prismlock.wallpaper.WallpaperCarousel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import kotlin.math.roundToInt
import kotlin.math.sqrt

class PrismWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateIdsAsync(context, appWidgetManager, appWidgetIds)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        updateIdsAsync(context, appWidgetManager, intArrayOf(appWidgetId))
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        ProjectStore.unbindWidgetInstances(context.applicationContext, appWidgetIds)
        appWidgetIds.forEach { lastWidgetRenderSig.remove(it) }
        super.onDeleted(context, appWidgetIds)
    }

    override fun onDisabled(context: Context) {
        cancelMinuteTick(context.applicationContext)
        super.onDisabled(context)
    }

    private fun updateIdsAsync(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        if (appWidgetIds.isEmpty()) return
        val pending = goAsync()
        val appCtx = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                renderAndPushWidgets(appCtx, appWidgetManager, appWidgetIds)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_WIDGET_TAP = "com.example.prismlock.ACTION_WIDGET_TAP"
        const val ACTION_WIDGET_REFRESH = "com.example.prismlock.ACTION_WIDGET_REFRESH"
        /** Tique por minuto quando o PrismLock não é o papel de parede (aí o serviço já atualiza). */
        const val ACTION_WIDGET_TICK = "com.example.prismlock.ACTION_WIDGET_TICK"
        private const val TICK_REQUEST_CODE = 702
        private val CLOCK_TOKENS = Regex(
            "df\\(|tf\\(|\\{(HH|H|hh|h|mm|m|ss|s|a|EEE|EEEE|dd|d|MM|MMM|MMMM|yyyy|yy|dayprog)[^}]*\\}|\\{=",
        )
        const val EXTRA_NODE_ID = "com.example.prismlock.EXTRA_NODE_ID"
        private const val MIN_TARGET_DP = 40f
        private val lastWidgetRenderSig = java.util.concurrent.ConcurrentHashMap<Int, String>()
        private val HIT_VIEW_IDS = intArrayOf(
            R.id.widget_hit_0, R.id.widget_hit_1, R.id.widget_hit_2,
            R.id.widget_hit_3, R.id.widget_hit_4, R.id.widget_hit_5
        )

        internal fun handleActionIntent(context: Context, intent: Intent, pending: PendingResult) {
            val appCtx = context.applicationContext
            CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
                try {
                    when (intent.action) {
                        ACTION_WIDGET_TICK -> {
                            val mgr = AppWidgetManager.getInstance(appCtx)
                            val ids = mgr.getAppWidgetIds(ComponentName(appCtx, PrismWidgetProvider::class.java))
                            if (ids.isNotEmpty()) renderAndPushWidgets(appCtx, mgr, ids) else cancelMinuteTick(appCtx)
                        }
                        ACTION_WIDGET_REFRESH -> {
                            lastWidgetRenderSig.clear()
                            val mgr = AppWidgetManager.getInstance(appCtx)
                            val ids = mgr.getAppWidgetIds(ComponentName(appCtx, PrismWidgetProvider::class.java))
                            if (ids.isNotEmpty()) renderAndPushWidgets(appCtx, mgr, ids)
                        }
                        ACTION_WIDGET_TAP -> {
                            lastWidgetRenderSig.clear()
                            val instanceId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
                            val widget = if (instanceId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                                ProjectStore.getWidgetForInstance(appCtx, instanceId)
                            } else {
                                ProjectStore.getActiveWidget(appCtx)
                            }
                            val tappedId = intent.getStringExtra(EXTRA_NODE_ID)
                            val actionable = tappedId?.let { id ->
                                widget.layers.flatten().map { it.first }.firstOrNull { it.id == id && !it.hidden && it.touch.isActive }
                            }
                            if (actionable != null) {
                                val env = EnvProvider.env.value.copy(locked = false)
                                var mutated: Project? = null
                                TouchActionExecutor.execute(
                                    ctx = appCtx,
                                    node = actionable,
                                    project = widget,
                                    env = env,
                                    now = LocalDateTime.now(),
                                    onMutateProject = { updated -> mutated = updated },
                                    onNextWallpaper = {
                                        val ours = runCatching {
                                            android.app.WallpaperManager.getInstance(appCtx).wallpaperInfo?.packageName == appCtx.packageName
                                        }.getOrDefault(false)
                                        if (ours) {
                                            appCtx.sendBroadcast(
                                                Intent(com.example.prismlock.wallpaper.PrismWallpaperService.ACTION_NEXT_WALLPAPER)
                                                    .setPackage(appCtx.packageName)
                                            )
                                        } else {
                                            Handler(Looper.getMainLooper()).post {
                                                Toast.makeText(appCtx, "Defina o PrismLock como papel de parede para trocar o fundo", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                    onFeedback = { msg ->
                                        Handler(Looper.getMainLooper()).post {
                                            Toast.makeText(appCtx, msg, Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                )
                                mutated?.let { updated ->
                                    if (instanceId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                                        ProjectStore.saveWidgetForInstance(appCtx, instanceId, updated)
                                    } else {
                                        ProjectStore.saveActiveWidget(appCtx, updated)
                                    }
                                }
                                val mgr = AppWidgetManager.getInstance(appCtx)
                                val ids = mgr.getAppWidgetIds(ComponentName(appCtx, PrismWidgetProvider::class.java))
                                if (ids.isNotEmpty()) renderAndPushWidgets(appCtx, mgr, ids)
                            } else {
                                val launch = Intent(appCtx, MainActivity::class.java).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                                }
                                runCatching { appCtx.startActivity(launch) }
                            }
                        }
                    }
                } finally {
                    pending.finish()
                }
            }
        }

        private class HitTarget(val nodeId: String, val leftDp: Float, val topDp: Float, val wDp: Float, val hDp: Float)

        private fun buildTargets(
            widget: Project,
            hits: List<HitBox>,
            bmpW: Int,
            bmpH: Int,
            widgetWDp: Float,
            widgetHDp: Float
        ): List<HitTarget> {
            val scale = minOf(widgetWDp / bmpW, widgetHDp / bmpH)
            val offX = (widgetWDp - bmpW * scale) * 0.5f
            val offY = (widgetHDp - bmpH * scale) * 0.5f
            val out = ArrayList<HitTarget>(HIT_VIEW_IDS.size)
            for (node in widget.layers.flatten().map { it.first }) {
                if (out.size >= HIT_VIEW_IDS.size) break
                if (node.hidden || !node.touch.isActive) continue
                val box = hits.lastOrNull { it.id == node.id } ?: continue
                var w = box.rect.width() * scale
                var h = box.rect.height() * scale
                val cx = offX + box.rect.centerX() * scale
                val cy = offY + box.rect.centerY() * scale
                w = w.coerceAtLeast(MIN_TARGET_DP).coerceAtMost(widgetWDp)
                h = h.coerceAtLeast(MIN_TARGET_DP).coerceAtMost(widgetHDp)
                val left = (cx - w * 0.5f).coerceIn(0f, (widgetWDp - w).coerceAtLeast(0f))
                val top = (cy - h * 0.5f).coerceIn(0f, (widgetHDp - h).coerceAtLeast(0f))
                out.add(HitTarget(node.id, left, top, w, h))
            }
            return out
        }

        private fun Project.dependsOnClock(): Boolean = layers.flatten().any { (n, _) ->
            !n.hidden && listOf(n.text, n.value, n.visibilityExpr, n.fxColor, n.fxOpacity, n.fxRotation,
                n.fxScale, n.fxOffsetX, n.fxOffsetY, n.fxSize, n.fxAsset).any { it.isNotBlank() && CLOCK_TOKENS.containsMatchIn(it) }
        }

        private fun tickIntent(ctx: Context): PendingIntent = PendingIntent.getBroadcast(
            ctx,
            TICK_REQUEST_CODE,
            Intent(ctx, PrismWidgetActionReceiver::class.java).setAction(ACTION_WIDGET_TICK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        private fun cancelMinuteTick(ctx: Context) {
            runCatching { ctx.getSystemService(android.app.AlarmManager::class.java)?.cancel(tickIntent(ctx)) }
        }

        /**
         * Alarme NÃO-wakeup na virada do próximo minuto (janela de 5 s, sem permissão de alarme exato):
         * com a tela apagada ele só dispara ao acordar, então não gasta bateria no bolso. Só existe se o
         * widget mostra hora/data e o wallpaper ativo não é o PrismLock (que já atualiza no TIME_TICK).
         */
        private fun scheduleMinuteTick(ctx: Context, needsClock: Boolean) {
            val ourWallpaper = runCatching {
                android.app.WallpaperManager.getInstance(ctx).wallpaperInfo?.packageName == ctx.packageName
            }.getOrDefault(false)
            if (ourWallpaper || !needsClock) {
                cancelMinuteTick(ctx)
                return
            }
            val am = ctx.getSystemService(android.app.AlarmManager::class.java) ?: return
            val now = System.currentTimeMillis()
            val nextMinute = (now / 60_000L + 1L) * 60_000L + 200L
            runCatching { am.setWindow(android.app.AlarmManager.RTC, nextMinute, 5_000L, tickIntent(ctx)) }
        }

        fun hasPinnedWidgets(ctx: Context): Boolean {
            val mgr = AppWidgetManager.getInstance(ctx)
            val ids = mgr.getAppWidgetIds(ComponentName(ctx, PrismWidgetProvider::class.java))
            return ids.isNotEmpty()
        }

        fun updateAll(ctx: Context) {
            val mgr = AppWidgetManager.getInstance(ctx)
            val ids = mgr.getAppWidgetIds(ComponentName(ctx, PrismWidgetProvider::class.java))
            if (ids.isEmpty()) return
            ctx.sendBroadcast(Intent(ctx, PrismWidgetActionReceiver::class.java).setAction(ACTION_WIDGET_REFRESH))
        }

        fun requestPin(ctx: Context): Boolean {
            val mgr = AppWidgetManager.getInstance(ctx)
            if (!mgr.isRequestPinAppWidgetSupported) return false
            val provider = ComponentName(ctx, PrismWidgetProvider::class.java)
            val callback = PendingIntent.getBroadcast(
                ctx,
                701,
                Intent(ctx, PrismWidgetActionReceiver::class.java).setAction(ACTION_WIDGET_REFRESH),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            return mgr.requestPinAppWidget(provider, null, callback)
        }

        suspend fun resolveReferenceBg(
            ctx: Context,
            widgetProject: Project,
            reqW: Int,
            reqH: Int,
            cacheInMemory: Boolean = true
        ): Bitmap? = resolveReferenceBgFor(ctx, ownImageUri(ctx, widgetProject), reqW, reqH, cacheInMemory)

        /**
         * The widget's own image only. The lock-screen theme photo is NOT what sits behind a home-screen
         * widget (the launcher wallpaper is unreadable), so borrowing it painted the last lock photo into
         * every widget card/preview. Without an own image, glass refracts a neutral backdrop instead.
         */
        suspend fun ownImageUri(ctx: Context, widgetProject: Project): String? =
            widgetProject.imageUri?.takeIf { it.isNotBlank() }
                ?: widgetProject.folderUri?.let { WallpaperCarousel.currentUri(ctx, widgetProject, advance = false, persist = false) }

        /** Loads an already-resolved [ownImageUri] (so callers keying a cache on it render the same image). */
        suspend fun resolveReferenceBgFor(
            ctx: Context,
            uri: String?,
            reqW: Int,
            reqH: Int,
            cacheInMemory: Boolean = true
        ): Bitmap {
            val own = uri?.let {
                WallpaperCarousel.loadBitmap(ctx, it, reqW, reqH, preferRgb565 = true, cacheInMemory = cacheInMemory)
            }
            return own ?: neutralBackdrop(reqW, reqH, shared = cacheInMemory)
        }

        @Volatile private var sharedBackdrop: Bitmap? = null

        /** Soft graphite gradient used as the refraction source when a widget has no image of its own. */
        fun neutralBackdrop(w: Int, h: Int, shared: Boolean = false): Bitmap {
            val bw = w.coerceAtLeast(16)
            val bh = h.coerceAtLeast(16)
            if (shared) {
                sharedBackdrop?.let { if (!it.isRecycled && it.width == bw && it.height == bh) return it }
            }
            val bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
            val c = android.graphics.Canvas(bmp)
            val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
            p.shader = android.graphics.LinearGradient(
                0f, 0f, bw.toFloat(), bh.toFloat(),
                intArrayOf(0xFF1E2433.toInt(), 0xFF121620.toInt(), 0xFF0A0D14.toInt()),
                floatArrayOf(0f, 0.55f, 1f),
                android.graphics.Shader.TileMode.CLAMP
            )
            c.drawRect(0f, 0f, bw.toFloat(), bh.toFloat(), p)
            p.shader = android.graphics.RadialGradient(
                bw * 0.25f, bh * 0.2f, maxOf(bw, bh) * 0.6f,
                0x33A9B8FF, 0x00000000, android.graphics.Shader.TileMode.CLAMP
            )
            c.drawRect(0f, 0f, bw.toFloat(), bh.toFloat(), p)
            bmp.setHasAlpha(false)
            if (shared) sharedBackdrop = bmp
            return bmp
        }

        /**
         * Tamanho real do widget na orientação atual. No retrato a célula usa a largura mínima e a
         * altura máxima (e o inverso na paisagem); OPTION_APPWIDGET_SIZES, quando existe, já traz as duas.
         */
        private fun slotSizeDp(ctx: Context, opts: android.os.Bundle): Pair<Float, Float> {
            val portrait = ctx.resources.configuration.orientation != android.content.res.Configuration.ORIENTATION_LANDSCAPE
            val sizes = opts.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, SizeF::class.java)
                ?.filter { it.width > 10f && it.height > 10f }
            if (!sizes.isNullOrEmpty()) {
                val pick = if (portrait) sizes.maxBy { it.height / it.width } else sizes.minBy { it.height / it.width }
                return pick.width to pick.height
            }
            val minW = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 280).coerceAtLeast(40).toFloat()
            val maxW = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, minW.toInt()).coerceAtLeast(40).toFloat()
            val minH = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 140).coerceAtLeast(40).toFloat()
            val maxH = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, minH.toInt()).coerceAtLeast(40).toFloat()
            return if (portrait) minW to maxH else maxW to minH
        }

        /**
         * Bitmap no tamanho de pixels real do widget (texto nítido, sem esticar), limitado ao orçamento
         * do binder: widgets grandes reduzem proporcionalmente, pequenos não gastam memória à toa.
         */
        internal fun widgetBitmapSize(slotWDp: Float, aspect: Float, density: Float): Pair<Int, Int> {
            val maxPixels = 300_000f
            val realW = slotWDp * density
            val realH = realW / aspect
            val fit = kotlin.math.min(1f, sqrt(maxPixels / (realW * realH).coerceAtLeast(1f)))
            val w = (realW * fit).roundToInt().coerceIn(96, 1080)
            val h = (w / aspect).roundToInt().coerceIn(48, 1080)
            return w to h
        }

        private suspend fun renderAndPushWidgets(
            ctx: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            FontManager.init(ctx)
            EnvProvider.refreshBattery(ctx)
            EnvProvider.refreshAlarm(ctx)
            EnvProvider.refreshAudio(ctx)
            EnvProvider.refreshNetwork(ctx)

            val now = LocalDateTime.now()
            var anyClock = false
            val env = EnvProvider.env.value.copy(locked = false)
            val renderer = LiquidGlassRenderer().apply { attachContext(ctx) }
            try {
                for (id in appWidgetIds) {
                    val widget = ProjectStore.getWidgetForInstance(ctx, id)
                    if (!anyClock && widget.dependsOnClock()) anyClock = true
                    val opts = appWidgetManager.getAppWidgetOptions(id)
                    val (slotWDp, slotHDp) = slotSizeDp(ctx, opts)
                    val aspect = (slotWDp / slotHDp).takeIf { it > 0.25f }
                        ?.coerceIn(WIDGET_ASPECT_MIN, WIDGET_ASPECT_MAX)
                        ?: widget.widgetAspect.coerceIn(WIDGET_ASPECT_MIN, WIDGET_ASPECT_MAX)
                    val (targetW, targetH) = widgetBitmapSize(slotWDp, aspect, ctx.resources.displayMetrics.density)

                    val globals = widget.globalsMap()
                    val evalSig = buildString {
                        append(widget.hashCode()).append('|')
                        append(targetW).append('x').append(targetH).append('|')
                        widget.layers.flatten().forEach { (n, _) ->
                            if (!n.hidden) {
                                append(com.example.prismlock.engine.Dynamic.eval(n.text, env, now, globals)).append(';')
                                if (n.value.isNotBlank()) append(com.example.prismlock.engine.Dynamic.eval(n.value, env, now, globals)).append(';')
                                if (n.visibilityExpr.isNotBlank()) append(com.example.prismlock.engine.Dynamic.eval(n.visibilityExpr, env, now, globals)).append(';')
                            }
                        }
                    }
                    if (lastWidgetRenderSig[id] == evalSig) continue

                    // Uncached + recycled after the render: widget updates run in the :wallpaper process
                    // and must not leave photos/backdrops behind between minutes.
                    val refBg = resolveReferenceBg(ctx, widget, targetW, targetH, cacheInMemory = false)
                    val hits = ArrayList<HitBox>()
                    val bmp = try {
                        renderer.renderWidgetBitmap(targetW, targetH, widget, refBg, env, now, hits)
                    } finally {
                        renderer.clearShaderCachesForHome()
                        renderer.releaseOffscreenResources()
                        if (refBg != null && !refBg.isRecycled) refBg.recycle()
                    }
                    val targets = buildTargets(widget, hits, targetW, targetH, slotWDp, slotHDp)

                    val tapIntent = Intent(ctx, PrismWidgetActionReceiver::class.java).apply {
                        action = ACTION_WIDGET_TAP
                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                    }
                    val pi = PendingIntent.getBroadcast(
                        ctx,
                        id,
                        tapIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    val views = RemoteViews(ctx.packageName, R.layout.prism_widget).apply {
                        setImageViewBitmap(R.id.widget_canvas_img, bmp)
                        setOnClickPendingIntent(R.id.widget_root, pi)
                        HIT_VIEW_IDS.forEachIndexed { idx, viewId ->
                            val t = targets.getOrNull(idx)
                            if (t == null) {
                                setViewVisibility(viewId, View.GONE)
                            } else {
                                setViewVisibility(viewId, View.VISIBLE)
                                setViewLayoutWidth(viewId, t.wDp, TypedValue.COMPLEX_UNIT_DIP)
                                setViewLayoutHeight(viewId, t.hDp, TypedValue.COMPLEX_UNIT_DIP)
                                setViewLayoutMargin(viewId, RemoteViews.MARGIN_START, t.leftDp, TypedValue.COMPLEX_UNIT_DIP)
                                setViewLayoutMargin(viewId, RemoteViews.MARGIN_TOP, t.topDp, TypedValue.COMPLEX_UNIT_DIP)
                                val nodeIntent = Intent(ctx, PrismWidgetActionReceiver::class.java).apply {
                                    action = ACTION_WIDGET_TAP
                                    data = Uri.fromParts("prismwidget", "$id/${t.nodeId}", null)
                                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                                    putExtra(EXTRA_NODE_ID, t.nodeId)
                                }
                                setOnClickPendingIntent(
                                    viewId,
                                    PendingIntent.getBroadcast(
                                        ctx,
                                        id * 8 + idx + 1,
                                        nodeIntent,
                                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                                    )
                                )
                            }
                        }
                    }
                    appWidgetManager.updateAppWidget(id, views)
                    lastWidgetRenderSig[id] = evalSig
                    bmp.recycle()
                }
            } finally {
                renderer.release()
                scheduleMinuteTick(ctx, anyClock)
            }
        }
    }
}
