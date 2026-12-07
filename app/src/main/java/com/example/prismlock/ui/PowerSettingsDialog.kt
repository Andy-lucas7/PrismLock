package com.example.prismlock.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.prismlock.data.PowerSettings
import com.example.prismlock.data.ProjectStore
import com.example.prismlock.data.SaverMode

/** Economia de bateria e limite de FPS do vídeo de fundo; grava no arquivo IPC lido pelo :wallpaper. */
@Composable
internal fun PowerSettingsDialog(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val flow = remember(ctx) { ProjectStore.powerSettingsFlow(ctx) }
    val settings by flow.collectAsStateWithLifecycle()
    fun save(next: PowerSettings) = ProjectStore.writePowerSettings(ctx, next)

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .frostedChrome(shape = RoundedCornerShape(24.dp), dense = true, elevation = 24.dp)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Desempenho e bateria", color = PrismColors.PureWhite, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)

            Text("Economia de bateria", color = PrismColors.PureWhite, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            OptionRow(
                options = listOf(SaverMode.OFF to "Desligada", SaverMode.AUTO to "Automática", SaverMode.ALWAYS to "Sempre"),
                selected = settings.saver,
                onSelect = { save(settings.copy(saver = it)) }
            )
            if (settings.saver == SaverMode.AUTO) {
                OptionRow(
                    options = listOf(10, 15, 20, 30).map { it to "≤ $it%" },
                    selected = settings.saverThreshold,
                    onSelect = { save(settings.copy(saverThreshold = it)) }
                )
            }
            Text(
                when (settings.saver) {
                    SaverMode.OFF -> "Vídeo e parallax sempre ligados."
                    SaverMode.AUTO -> "Liga com a economia do sistema ou com a bateria em ${settings.saverThreshold}% ou menos, fora da tomada."
                    SaverMode.ALWAYS -> "Sempre economizando."
                } + " Na economia o vídeo de fundo fica parado no quadro inicial e o parallax 3D desliga.",
                color = PrismColors.MutedZinc,
                fontSize = 11.sp
            )

            Text("FPS do vídeo de fundo", color = PrismColors.PureWhite, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            OptionRow(
                options = PowerSettings.FPS_OPTIONS.map { it to if (it == 0) "Original" else "$it" },
                selected = settings.videoFps,
                onSelect = { save(settings.copy(videoFps = it)) }
            )
            Text(
                "Quadros acima do limite são descartados antes do desfoque e do redesenho, reduzindo CPU e GPU.",
                color = PrismColors.MutedZinc,
                fontSize = 11.sp
            )

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text("Concluir", color = PrismColors.PureWhite) }
            }
        }
    }
}

@Composable
private fun <T> OptionRow(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        options.forEach { (value, label) ->
            val on = value == selected
            val shape = RoundedCornerShape(12.dp)
            Text(
                label,
                color = if (on) PrismColors.PureBlack else PrismColors.PureWhite,
                fontSize = 12.sp,
                fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .weight(1f)
                    .clip(shape)
                    .background(if (on) PrismColors.PureWhite else Color(0x14FFFFFF))
                    .border(1.dp, if (on) PrismColors.PureWhite else PrismColors.GlassBorder, shape)
                    .clickable { if (!on) onSelect(value) }
                    .padding(vertical = 9.dp)
            )
        }
    }
}
