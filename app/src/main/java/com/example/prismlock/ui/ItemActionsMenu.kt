package com.example.prismlock.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons as MIcons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FilterNone
import androidx.compose.material.icons.rounded.FormatPaint
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LayersClear
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.SubdirectoryArrowLeft
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.prismlock.model.LayerNode
import com.example.prismlock.model.LayerType

internal enum class ItemAction {
    SELECT_PARENT, LOCK_TOGGLE, COPY, CUT, PASTE, DUPLICATE, RENAME, SELECT_ALL,
    GROUP, UNGROUP, FORWARD, BACKWARD, COPY_STYLE, PASTE_STYLE,
    EDIT_FORMULA, REPLACE_SVG, REPLACE_IMAGE, DELETE
}

/**
 * Menu de ações do item selecionado (ou da multiseleção): área de transferência, ordem, grupo, estilo
 * e as ações próprias de cada tipo. Fica na barra de cima, no lugar do antigo cadeado.
 */
@Composable
internal fun ItemActionsButton(
    selected: LayerNode,
    multiCount: Int,
    hasParent: Boolean,
    isRoot: Boolean,
    canPaste: Boolean,
    canPasteStyle: Boolean,
    onAction: (ItemAction) -> Unit,
    inHeader: Boolean = false
) {
    var open by remember { mutableStateOf(false) }
    val many = multiCount > 1
    Box {
        if (inHeader) {
            IconButton(onClick = { open = true }, modifier = Modifier.size(32.dp)) {
                Icon(
                    if (selected.locked) MIcons.Rounded.Lock else MIcons.Rounded.MoreHoriz,
                    contentDescription = "Mais ações do item",
                    tint = if (selected.locked) PrismColors.PureWhite else PrismColors.MutedZinc,
                    modifier = Modifier.size(18.dp)
                )
            }
        } else IconButton(
            onClick = { open = true },
            modifier = Modifier
                .size(40.dp)
                .frostedChrome(
                    shape = CircleShape,
                    elevation = 8.dp,
                    borderColor = if (selected.locked) PrismColors.PureWhite else PrismColors.GlassBorder
                )
                .background(if (selected.locked) PrismColors.PureWhite else Color.Transparent, CircleShape)
        ) {
            Icon(
                if (selected.locked) MIcons.Rounded.Lock else MIcons.Rounded.TouchApp,
                contentDescription = "Ações do item",
                tint = if (selected.locked) PrismColors.PureBlack else PrismColors.PureWhite,
                modifier = Modifier.size(18.dp)
            )
        }
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            shape = RoundedCornerShape(18.dp),
            containerColor = PrismColors.CarbonBlack
        ) {
            @Composable
            fun item(label: String, icon: ImageVector, action: ItemAction, enabled: Boolean = true) {
                DropdownMenuItem(
                    text = { Text(label, fontSize = 13.sp, color = if (enabled) PrismColors.PureWhite else PrismColors.MutedZinc) },
                    leadingIcon = { Icon(icon, null, tint = if (enabled) PrismColors.PureWhite else PrismColors.MutedZinc, modifier = Modifier.size(18.dp)) },
                    enabled = enabled,
                    onClick = {
                        open = false
                        onAction(action)
                    }
                )
            }
            if (hasParent && !many) item("Selecionar grupo", MIcons.Rounded.SubdirectoryArrowLeft, ItemAction.SELECT_PARENT)
            item(if (selected.locked) "Destravar" else "Travar", if (selected.locked) MIcons.Rounded.LockOpen else MIcons.Rounded.Lock, ItemAction.LOCK_TOGGLE)
            HorizontalDivider(color = PrismColors.GlassBorder)
            item("Copiar", MIcons.Rounded.ContentCopy, ItemAction.COPY)
            item("Recortar", MIcons.Rounded.ContentCut, ItemAction.CUT)
            item("Colar", MIcons.Rounded.ContentPaste, ItemAction.PASTE, enabled = canPaste)
            item("Duplicar", MIcons.Rounded.FilterNone, ItemAction.DUPLICATE)
            if (!many) item("Renomear", MIcons.Rounded.Edit, ItemAction.RENAME)
            item("Selecionar tudo", MIcons.Rounded.SelectAll, ItemAction.SELECT_ALL)
            HorizontalDivider(color = PrismColors.GlassBorder)
            if (many) item("Agrupar em pilha", MIcons.Rounded.ViewAgenda, ItemAction.GROUP)
            if (!many && selected.type == LayerType.STACK) item("Desagrupar", MIcons.Rounded.LayersClear, ItemAction.UNGROUP)
            item(if (isRoot) "Trazer para frente" else "Subir na pilha", MIcons.Rounded.ArrowUpward, ItemAction.FORWARD)
            item(if (isRoot) "Enviar para trás" else "Descer na pilha", MIcons.Rounded.ArrowDownward, ItemAction.BACKWARD)
            HorizontalDivider(color = PrismColors.GlassBorder)
            if (!many) item("Copiar estilo", MIcons.Rounded.FormatPaint, ItemAction.COPY_STYLE)
            item("Colar estilo", MIcons.Rounded.ContentPaste, ItemAction.PASTE_STYLE, enabled = canPasteStyle)
            if (!many) when (selected.type) {
                LayerType.TEXT -> item("Editar fórmula ƒx…", MIcons.Rounded.Code, ItemAction.EDIT_FORMULA)
                LayerType.SVG -> item("Trocar SVG…", MIcons.Rounded.Category, ItemAction.REPLACE_SVG)
                LayerType.IMAGE -> item("Trocar imagem…", MIcons.Rounded.Image, ItemAction.REPLACE_IMAGE)
                else -> Unit
            }
            HorizontalDivider(color = PrismColors.GlassBorder)
            item("Excluir", MIcons.Rounded.DeleteOutline, ItemAction.DELETE)
        }
    }
}
