package com.example.prismlock.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons as MIcons
import androidx.compose.material.icons.rounded.AlignHorizontalCenter
import androidx.compose.material.icons.rounded.AlignHorizontalLeft
import androidx.compose.material.icons.rounded.AlignHorizontalRight
import androidx.compose.material.icons.rounded.AlignVerticalBottom
import androidx.compose.material.icons.rounded.AlignVerticalCenter
import androidx.compose.material.icons.rounded.AlignVerticalTop
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.FormatPaint
import androidx.compose.material.icons.rounded.HorizontalDistribute
import androidx.compose.material.icons.rounded.VerticalDistribute
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.prismlock.model.AlignOp

/**
 * Barra de organização acima das abas do item: alinhar (à tela com 1 item, à seleção com vários),
 * distribuir, igualar tamanho, espelhar e copiar/colar estilo. Com vários itens mostra quais
 * propriedades estão diferentes entre eles ("misto"); editar nas abas aplica a todos.
 */
@Composable
internal fun ArrangeToolbar(
    count: Int,
    mixed: List<String>,
    hasStyleClipboard: Boolean,
    onAlign: (AlignOp) -> Unit,
    onDistribute: (horizontal: Boolean) -> Unit,
    onMatch: (width: Boolean) -> Unit,
    onFlip: (horizontal: Boolean) -> Unit,
    onCopyStyle: () -> Unit,
    onPasteStyle: () -> Unit
) {
    Column(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
        if (count > 1) {
            Text(
                text = if (mixed.isEmpty()) "Editando $count itens juntos" else "Editando $count itens · misto: ${mixed.joinToString(", ")}",
                color = Color(0xFFFF4FD8),
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(bottom = 4.dp)
            )
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ToolIcon(MIcons.Rounded.AlignHorizontalLeft, "Alinhar à esquerda") { onAlign(AlignOp.LEFT) }
            ToolIcon(MIcons.Rounded.AlignHorizontalCenter, "Centralizar na horizontal") { onAlign(AlignOp.CENTER_H) }
            ToolIcon(MIcons.Rounded.AlignHorizontalRight, "Alinhar à direita") { onAlign(AlignOp.RIGHT) }
            ToolIcon(MIcons.Rounded.AlignVerticalTop, "Alinhar no topo") { onAlign(AlignOp.TOP) }
            ToolIcon(MIcons.Rounded.AlignVerticalCenter, "Centralizar na vertical") { onAlign(AlignOp.CENTER_V) }
            ToolIcon(MIcons.Rounded.AlignVerticalBottom, "Alinhar embaixo") { onAlign(AlignOp.BOTTOM) }
            Divider()
            ToolIcon(MIcons.Rounded.HorizontalDistribute, "Distribuir na horizontal", enabled = count >= 3) { onDistribute(true) }
            ToolIcon(MIcons.Rounded.VerticalDistribute, "Distribuir na vertical", enabled = count >= 3) { onDistribute(false) }
            ToolText("= L", "Igualar largura", enabled = count >= 2) { onMatch(true) }
            ToolText("= A", "Igualar altura", enabled = count >= 2) { onMatch(false) }
            Divider()
            ToolIcon(MIcons.Rounded.Flip, "Espelhar na horizontal") { onFlip(true) }
            ToolIcon(MIcons.Rounded.Flip, "Espelhar na vertical", rotation = 90f) { onFlip(false) }
            Divider()
            ToolIcon(MIcons.Rounded.FormatPaint, "Copiar estilo", enabled = count == 1) { onCopyStyle() }
            ToolIcon(MIcons.Rounded.ContentPaste, "Colar estilo", enabled = hasStyleClipboard) { onPasteStyle() }
        }
    }
}

@Composable
private fun ToolIcon(icon: ImageVector, label: String, enabled: Boolean = true, rotation: Float = 0f, onClick: () -> Unit) {
    Box(
        Modifier
            .size(32.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0x14FFFFFF))
            .border(1.dp, PrismColors.GlassBorder, RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClickLabel = label, onClick = onClick)
            .alpha(if (enabled) 1f else 0.35f),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = label, tint = PrismColors.PureWhite, modifier = Modifier.size(17.dp).rotate(rotation))
    }
}

@Composable
private fun ToolText(text: String, label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .height(32.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0x14FFFFFF))
            .border(1.dp, PrismColors.GlassBorder, RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClickLabel = label, onClick = onClick)
            .alpha(if (enabled) 1f else 0.35f)
            .padding(horizontal = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = PrismColors.PureWhite, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun Divider() {
    Box(Modifier.width(1.dp).height(20.dp).background(PrismColors.GlassBorder))
}
