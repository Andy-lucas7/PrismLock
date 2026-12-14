package com.example.prismlock.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons as MIcons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.prismlock.data.Env
import com.example.prismlock.engine.FontManager
import com.example.prismlock.model.Align
import com.example.prismlock.model.Fill
import com.example.prismlock.model.LayerNode
import com.example.prismlock.model.Project
import com.example.prismlock.model.TEXT_SIZE_RANGE
import com.example.prismlock.model.withScaleFolded
import kotlin.math.roundToInt

private val BaseSwatches = listOf(
    0xFFFFFFFF.toInt(), 0xFF111111.toInt(), 0xFFF4B6C2.toInt(), 0xFF9AD0EC.toInt(),
    0xFFB9A7F2.toInt(), 0xFFC5E1A5.toInt(), 0xFFFFD180.toInt(), 0xFFFF8A80.toInt()
)

/**
 * Estilo do texto no formato "Fonte e Cor": carrossel de fontes com prévia, um tamanho real só,
 * espessura, elasticidade, alinhamento e cor rápida. O ajuste fino fica recolhido.
 */
@Composable
internal fun TextStyleEditor(
    node: LayerNode,
    project: Project,
    env: Env,
    globalsMap: Map<String, String>,
    fonts: List<String>,
    wallPalette: List<Int>,
    hasFontFolder: Boolean,
    update: ((LayerNode) -> LayerNode) -> Unit,
    onSaveFinished: () -> Unit,
    onImportFont: () -> Unit,
    onPickFontFolder: () -> Unit,
    onRefreshFontFolder: (Boolean) -> Unit,
    onOpenColorTab: () -> Unit
) {
    var showAllFonts by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LabelRow("Fonte", "Todas (${fonts.size}) ›") {
            if (hasFontFolder) onRefreshFontFolder(false)
            showAllFonts = true
        }
        val initialIndex = remember(node.id) { fonts.indexOf(node.font).coerceAtLeast(0) }
        val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialIndex)
        LazyRow(state = listState, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(fonts, key = { it }) { f ->
                FontCard(font = f, weight = node.weight, selected = node.font == f) {
                    update { it.copy(font = f) }
                    onSaveFinished()
                }
            }
            item(key = "__import") {
                Column(
                    modifier = Modifier
                        .size(width = 64.dp, height = 78.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.dp, PrismColors.GlassBorder, RoundedCornerShape(16.dp))
                        .clickable(onClick = onImportFont),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(MIcons.Rounded.Add, null, tint = PrismColors.PureWhite, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.height(4.dp))
                    Text("Importar", color = PrismColors.MutedZinc, fontSize = 9.sp)
                }
            }
        }

        PrecisionSliderField(
            label = "Tamanho",
            value = node.size * node.scale,
            range = TEXT_SIZE_RANGE,
            suffix = "px",
            decimals = 0,
            onValueChangeFinished = onSaveFinished,
            fxExpression = node.fxSize,
            fxHint = "Tamanho em px. Ex: \$if(bi(charging), 520, 420)\$ ou \$gv(tamanho)\$",
            env = env,
            globals = globalsMap,
            projectGlobals = project.globals,
            onFxChange = { expr ->
                update { it.copy(fxSize = expr) }
                onSaveFinished()
            }
        ) { v -> update { it.withScaleFolded().copy(size = v) } }

        val wghtAxis = remember(node.font) { FontManager.axes(node.font).firstOrNull { it.tag == "wght" } }
        val weightRange = if (wghtAxis != null) {
            val minW = wghtAxis.min.coerceIn(1f, 999f)
            minW..wghtAxis.max.coerceIn(minW + 1f, 1000f)
        } else 100f..900f
        PrecisionSliderField("Espessura", node.weight.toFloat().coerceIn(weightRange), weightRange, "", 0, onSaveFinished) { v ->
            update { it.copy(weight = v.roundToInt(), axes = it.axes - "wght") }
        }
        PrecisionSliderField("Elasticidade", node.stretch, 1f..3f, "x", 2, onSaveFinished) { v ->
            update { it.copy(stretch = v) }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Alinhamento", modifier = Modifier.width(88.dp), fontSize = 11.sp, color = PrismColors.MutedZinc)
            Align.entries.forEach { a ->
                val sel = node.align == a
                FilterChip(
                    selected = sel,
                    onClick = { update { it.copy(align = a) }; onSaveFinished() },
                    label = { Text(alignLabel(a), fontSize = 11.sp) },
                    colors = prismFilterChipColors(),
                    border = prismFilterChipBorder(sel)
                )
            }
        }

        if (node.fill != Fill.GLASS && node.fill != Fill.CRYSTAL) {
            LabelRow("Cor", "Vidro e mais ›", onOpenColorTab)
            val swatches = remember(wallPalette) { (BaseSwatches + wallPalette).distinct().take(12) }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(swatches, key = { it }) { c ->
                    val sel = node.color == c && node.fxColor.isBlank()
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .border(if (sel) 2.dp else 1.dp, if (sel) PrismColors.PureWhite else PrismColors.GlassBorder, CircleShape)
                            .padding(if (sel) 4.dp else 0.dp)
                            .clip(CircleShape)
                            .background(Color(c))
                            .clickable {
                                update { it.copy(color = c, fxColor = "") }
                                onSaveFinished()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (sel) {
                            Icon(
                                MIcons.Rounded.Check,
                                null,
                                tint = if (Color(c).luminance() > 0.5f) PrismColors.PureBlack else PrismColors.PureWhite,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }

        StudioSection(title = "Ajuste fino", summary = "Traço, kerning, entrelinha", initiallyExpanded = false) {
            PrecisionSliderField("Comp. Traço", node.strokeCompensation, 0f..1.2f, "x", 2, onSaveFinished) { v -> update { it.copy(strokeCompensation = v) } }
            PrecisionSliderField("Kerning", node.letterSpacing, -0.15f..0.6f, "em", 2, onSaveFinished) { v -> update { it.copy(letterSpacing = v) } }
            PrecisionSliderField("Entrelinha", node.lineSpacing, -0.6f..1f, "", 2, onSaveFinished) { v -> update { it.copy(lineSpacing = v) } }
            FontManager.axes(node.font).filter { it.tag != "wght" }.forEach { ax ->
                val cur = node.axes[ax.tag] ?: ax.def
                PrecisionSliderField("Eixo ${ax.tag}", cur, ax.min..ax.max, "", 1, onSaveFinished) { v -> update { it.copy(axes = it.axes + (ax.tag to v)) } }
            }
        }
    }

    if (showAllFonts) {
        AllFontsDialog(
            fonts = fonts,
            current = node.font,
            hasFontFolder = hasFontFolder,
            onPick = { f ->
                update { it.copy(font = f) }
                onSaveFinished()
                showAllFonts = false
            },
            onImportFont = onImportFont,
            onPickFontFolder = onPickFontFolder,
            onRefreshFontFolder = { onRefreshFontFolder(true) },
            onDismiss = { showAllFonts = false }
        )
    }
}

@Composable
private fun LabelRow(label: String, action: String, onAction: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 11.sp, color = PrismColors.MutedZinc)
        Text(
            action,
            fontSize = 11.sp,
            color = PrismColors.PureWhite,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onAction).padding(horizontal = 6.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun FontCard(font: String, weight: Int, selected: Boolean, onClick: () -> Unit) {
    val family = remember(font, weight) { FontManager.composeFontFamily(font, weight) }
    Column(
        modifier = Modifier
            .size(width = 64.dp, height = 78.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) Color(0x22FFFFFF) else Color.Transparent)
            .border(if (selected) 2.dp else 1.dp, if (selected) PrismColors.PureWhite else PrismColors.GlassBorder, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("12", fontFamily = family, fontSize = 28.sp, color = PrismColors.PureWhite, maxLines = 1)
        Spacer(Modifier.height(4.dp))
        Text(fontDisplayLabel(font), fontSize = 9.sp, color = PrismColors.MutedZinc, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun AllFontsDialog(
    fonts: List<String>,
    current: String,
    hasFontFolder: Boolean,
    onPick: (String) -> Unit,
    onImportFont: () -> Unit,
    onPickFontFolder: () -> Unit,
    onRefreshFontFolder: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(500.dp)
                .frostedChrome(shape = RoundedCornerShape(24.dp), dense = true, elevation = 24.dp)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Fontes (${fonts.size})", color = PrismColors.PureWhite, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                TextButton(onClick = onDismiss) { Text("Fechar", color = PrismColors.MutedZinc) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                DialogButton("Importar TTF/OTF", MIcons.Rounded.Add, onImportFont)
                DialogButton(if (hasFontFolder) "Trocar pasta" else "Pasta de fontes", MIcons.Rounded.FolderOpen, onPickFontFolder)
                if (hasFontFolder) DialogButton("Atualizar", MIcons.Rounded.Refresh, onRefreshFontFolder)
            }
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(fonts, key = { it }) { f ->
                    val sel = current == f
                    val family = remember(f) { FontManager.composeFontFamily(f, 400) }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (sel) PrismColors.PureWhite else Color(0x16FFFFFF))
                            .border(1.dp, if (sel) PrismColors.PureWhite else PrismColors.GlassBorder, RoundedCornerShape(14.dp))
                            .clickable { onPick(f) }
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            fontDisplayLabel(f),
                            fontFamily = family,
                            color = if (sel) PrismColors.PureBlack else PrismColors.PureWhite,
                            fontSize = 16.sp,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text("12:45", fontFamily = family, color = if (sel) PrismColors.PureBlack else PrismColors.MutedZinc, fontSize = 16.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun DialogButton(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, PrismColors.GlassBorderStrong),
        contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp)
    ) {
        Icon(icon, null, tint = PrismColors.PureWhite, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(4.dp))
        Text(label, fontSize = 10.sp, color = PrismColors.PureWhite, maxLines = 1)
    }
}
