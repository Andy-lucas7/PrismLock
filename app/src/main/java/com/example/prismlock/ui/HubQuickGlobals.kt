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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.prismlock.data.Env
import com.example.prismlock.engine.KustomFormulaEngine
import com.example.prismlock.model.GlobalType
import com.example.prismlock.model.GlobalVar
import com.example.prismlock.model.Project
import java.time.LocalDateTime

/**
 * "Ajustes rápidos" do cartão do Hub: só as globais marcadas como [GlobalVar.exposed].
 * Cada mudança gera um novo [Project] entregue a [onCommit]; cores ficam em rascunho
 * enquanto o seletor está aberto e só persistem ao concluir.
 */
@Composable
internal fun HubQuickGlobals(
    project: Project,
    onCommit: (Project) -> Unit,
    modifier: Modifier = Modifier
) {
    val exposed = project.globals.filter { it.exposed }
    if (exposed.isEmpty()) return

    var editingText by remember(project.id) { mutableStateOf<GlobalVar?>(null) }
    var editingColor by remember(project.id) { mutableStateOf<GlobalVar?>(null) }
    var colorDraft by remember(project.id) { mutableStateOf<Project?>(null) }

    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            "Ajustes rápidos",
            color = PrismColors.MutedZinc,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(bottom = 6.dp)
        )
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            exposed.forEach { g ->
                QuickGlobalChip(
                    g = g,
                    onSet = { v -> onCommit(project.setGlobalValue(g.name, v)) },
                    onCycle = { step -> onCommit(project.cycleGlobal(g.name, step)) },
                    onEditText = { editingText = g },
                    onEditColor = { editingColor = g }
                )
            }
        }
    }

    editingText?.let { g ->
        FocusedInputDialog(
            title = "Valor de ${g.name}",
            initialValue = g.value,
            placeholder = if (g.type == GlobalType.NUMBER) "100" else "Valor",
            keyboardType = if (g.type == GlobalType.NUMBER) KeyboardType.Decimal else KeyboardType.Text,
            allowNegative = true,
            onDismiss = { editingText = null },
            onConfirm = { raw ->
                onCommit(project.setGlobalValue(g.name, raw.trim()))
                editingText = null
            }
        )
    }

    editingColor?.let { g ->
        val base = colorDraft ?: project
        val live = base.globals.firstOrNull { it.name.equals(g.name, ignoreCase = true) } ?: g
        val cur = KustomFormulaEngine.evalColor(live.value, Env(), LocalDateTime.now()) ?: 0xFFFFFFFF.toInt()
        val finish = {
            colorDraft?.let(onCommit)
            colorDraft = null
            editingColor = null
        }
        Dialog(onDismissRequest = finish) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .frostedChrome(shape = RoundedCornerShape(24.dp), dense = true, elevation = 24.dp)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Cor · ${g.name}", color = PrismColors.PureWhite, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                ColorPickerPanel(g.name, cur, emptyList(), initiallyExpanded = true) { argb ->
                    val next = base.setGlobalValue(g.name, String.format("#%08X", argb))
                    colorDraft = next
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = finish) { Text("Concluir", color = PrismColors.PureWhite) }
                }
            }
        }
    }
}

@Composable
private fun QuickGlobalChip(
    g: GlobalVar,
    onSet: (String) -> Unit,
    onCycle: (Int) -> Unit,
    onEditText: () -> Unit,
    onEditColor: () -> Unit
) {
    val shape = RoundedCornerShape(50)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(Color(0x6E1E1E24))
            .border(1.dp, PrismColors.GlassBorder, shape)
            .padding(start = 12.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            g.name,
            color = PrismColors.PureWhite,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        when (g.type) {
            GlobalType.SWITCH -> Switch(
                checked = g.value == "1",
                onCheckedChange = { onSet(if (it) "1" else "0") },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = PrismColors.CarbonBlack,
                    checkedTrackColor = PrismColors.PureWhite
                ),
                modifier = Modifier.padding(vertical = 0.dp)
            )
            GlobalType.NUMBER -> {
                StepButton("−") { onCycle(-1) }
                Text(
                    g.value,
                    color = PrismColors.PureWhite,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable(onClick = onEditText).padding(horizontal = 2.dp)
                )
                StepButton("+") { onCycle(1) }
            }
            GlobalType.LIST -> Text(
                g.value.ifBlank { "—" } + "  ›",
                color = PrismColors.PureWhite,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(shape)
                    .background(Color(0x22FFFFFF))
                    .clickable { onCycle(1) }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
            GlobalType.TEXT -> Text(
                g.value.ifBlank { "—" },
                color = PrismColors.PureWhite,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .clip(shape)
                    .background(Color(0x22FFFFFF))
                    .clickable(onClick = onEditText)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
            GlobalType.COLOR -> {
                val argb = remember(g.value) { KustomFormulaEngine.evalColor(g.value, Env(), LocalDateTime.now()) ?: 0xFFFFFFFF.toInt() }
                Box(
                    Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(Color(argb))
                        .border(1.dp, PrismColors.GlassBorder, CircleShape)
                        .clickable(onClick = onEditColor)
                )
            }
        }
    }
}

@Composable
private fun StepButton(label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(Color(0x22FFFFFF))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = PrismColors.PureWhite, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}
