package com.example.prismlock.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.prismlock.data.ProjectStore
import com.example.prismlock.model.Project
import com.example.prismlock.ui.PrismColors
import com.example.prismlock.ui.PrismLockTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Escolhe qual widget salvo esta instância fixada mostra. Aberta pelo launcher ao adicionar o widget
 * (opcional: `configuration_optional`) e ao "Reconfigurar" com toque longo (`reconfigurable`).
 */
class WidgetConfigActivity : ComponentActivity() {
    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        appWidgetId = intent?.extras?.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        setResult(RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        enableEdgeToEdge()
        setContent {
            PrismLockTheme {
                val widgets by ProjectStore.widgetsFlow(this).collectAsStateWithLifecycle(initialValue = emptyList())
                val boundId = remember { ProjectStore.readWidgetBindings(applicationContext)[appWidgetId] }
                val scope = rememberCoroutineScope()
                WidgetPicker(widgets = widgets, boundId = boundId) { chosen ->
                    scope.launch {
                        withContext(Dispatchers.IO) { ProjectStore.bindWidgetInstance(applicationContext, appWidgetId, chosen) }
                        PrismWidgetProvider.updateAll(applicationContext)
                        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
                        finish()
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetPicker(widgets: List<Project>, boundId: String?, onPick: (Project) -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(PrismColors.PureBlack)
            .safeDrawingPadding()
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Text("Qual widget mostrar aqui?", color = PrismColors.PureWhite, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(4.dp))
        Text(
            "Cada widget fixado pode mostrar um projeto diferente. Edições no Estúdio chegam a todos os que usam o mesmo projeto.",
            color = PrismColors.MutedZinc,
            fontSize = 13.sp
        )
        Spacer(Modifier.height(16.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(widgets, key = { it.id }) { w ->
                val selected = w.id == boundId
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (selected) PrismColors.SurfaceElevated else PrismColors.CarbonBlack)
                        .border(1.dp, if (selected) PrismColors.GlassBorderStrong else PrismColors.GlassBorder, RoundedCornerShape(16.dp))
                        .clickable { onPick(w) }
                        .padding(16.dp)
                ) {
                    Text(w.title.ifBlank { "Widget sem nome" }, color = PrismColors.PureWhite, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                    Text(
                        "${w.layers.size} camadas · proporção %.1f:1".format(w.widgetAspect) + if (selected) " · em uso aqui" else "",
                        color = PrismColors.MutedZinc,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}
