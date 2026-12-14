package com.example.prismlock.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons as MIcons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.prismlock.model.LayerNode
import com.example.prismlock.model.LayerType

private val DangerRed = Color(0xFFFF6B6B)

/**
 * Cabeçalho fixo do item selecionado: nome (toque renomeia) e as ações de uso diário sempre à vista.
 * Com vários itens selecionados, as ações valem para todos.
 */
@Composable
internal fun SelectedLayerHeader(
    node: LayerNode,
    multiCount: Int,
    onRename: () -> Unit,
    onToggleHidden: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    val multi = multiCount > 1
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier.size(28.dp).clip(RoundedCornerShape(8.dp)).background(PrismColors.PureWhite),
            contentAlignment = Alignment.Center
        ) {
            Icon(layerTypeIcon(node.type), null, tint = PrismColors.PureBlack, modifier = Modifier.size(15.dp))
        }
        Row(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .clickable(enabled = !multi, onClick = onRename)
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (multi) "$multiCount itens selecionados" else node.name,
                color = if (node.hidden && !multi) PrismColors.MutedZinc else PrismColors.PureWhite,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (!multi) {
                Spacer(Modifier.width(5.dp))
                Icon(MIcons.Rounded.Edit, "Renomear", tint = PrismColors.MutedZinc, modifier = Modifier.size(12.dp))
            }
        }
        HeaderAction(
            icon = if (node.hidden) MIcons.Rounded.VisibilityOff else MIcons.Rounded.Visibility,
            description = if (node.hidden) "Mostrar" else "Ocultar",
            onClick = onToggleHidden
        )
        if (node.type != LayerType.DEPTH) {
            HeaderAction(MIcons.Rounded.ContentCopy, "Duplicar", onClick = onDuplicate)
        }
        HeaderAction(MIcons.Rounded.DeleteOutline, "Excluir", tint = DangerRed, onClick = onDelete)
    }
}

@Composable
private fun HeaderAction(icon: ImageVector, description: String, tint: Color = PrismColors.PureWhite, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(Color(0x16FFFFFF))
            .border(1.dp, if (tint == PrismColors.PureWhite) PrismColors.GlassBorder else tint.copy(alpha = 0.55f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, description, tint = tint, modifier = Modifier.size(17.dp))
    }
}

/** Faixa curta que confirma a exclusão e oferece desfazer, no lugar de um diálogo de confirmação. */
@Composable
internal fun DeletedUndoBar(label: String, onUndo: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = PrismColors.PureWhite,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(vertical = 8.dp)
        )
        Text(
            text = "Desfazer",
            color = PrismColors.PureBlack,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(PrismColors.PureWhite)
                .clickable(onClick = onUndo)
                .padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}
