package com.example.prismlock.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.prismlock.data.Env
import com.example.prismlock.engine.Dynamic
import com.example.prismlock.engine.FxDocs
import java.time.LocalDateTime

/**
 * Dicionário de funções e sintaxe do ƒx. Toque num exemplo ou opção para inserir no campo.
 * Cada exemplo mostra o resultado ao vivo com os dados atuais do aparelho.
 */
@Composable
fun FxDictionaryDialog(
    env: Env,
    globals: Map<String, String>,
    onInsert: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var group by remember { mutableStateOf<String?>(null) }
    var expanded by remember { mutableStateOf<String?>(null) }
    val results = remember(query, group) { FxDocs.search(query, group) }
    val now = remember { LocalDateTime.now() }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color(0xB3000000))
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 14.dp, vertical = 18.dp)
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .frostedChrome(shape = RoundedCornerShape(24.dp), dense = true, elevation = 24.dp, borderColor = PrismColors.GlassBorderStrong)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("ƒx · Dicionário", color = PrismColors.PureWhite, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    TextButton(onClick = onDismiss) { Text("Fechar", color = PrismColors.MutedZinc, fontSize = 13.sp) }
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    placeholder = { Text("Buscar: bateria, hora, wifi, cor…", color = PrismColors.MutedZinc, fontSize = 13.sp) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PrismColors.PureWhite,
                        unfocusedBorderColor = PrismColors.GlassBorderStrong,
                        focusedTextColor = PrismColors.PureWhite,
                        unfocusedTextColor = PrismColors.PureWhite,
                        cursorColor = PrismColors.PureWhite
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = group == null,
                        onClick = { group = null },
                        label = { Text("Tudo", fontSize = 11.sp) },
                        colors = prismFilterChipColors(),
                        border = prismFilterChipBorder(group == null)
                    )
                    FxDocs.GROUPS.forEach { g ->
                        FilterChip(
                            selected = group == g,
                            onClick = { group = if (group == g) null else g },
                            label = { Text(g, fontSize = 11.sp) },
                            colors = prismFilterChipColors(),
                            border = prismFilterChipBorder(group == g)
                        )
                    }
                }
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(results, key = { it.id }) { entry ->
                        val open = expanded == entry.id || query.isNotBlank() || results.size == 1
                        FxEntryCard(entry, open, env, globals, now, onToggle = { expanded = if (expanded == entry.id) null else entry.id }, onInsert = onInsert)
                    }
                    if (results.isEmpty()) {
                        item { Text("Nada encontrado. Tente outra palavra.", color = PrismColors.MutedZinc, fontSize = 12.sp) }
                    }
                    item { Text(FxDocs.SAMPLE_NOTE, color = PrismColors.TrackZinc, fontSize = 9.sp, modifier = Modifier.padding(top = 6.dp)) }
                }
            }
        }
    }
}

@Composable
private fun FxEntryCard(
    entry: FxDocs.Entry,
    open: Boolean,
    env: Env,
    globals: Map<String, String>,
    now: LocalDateTime,
    onToggle: () -> Unit,
    onInsert: (String) -> Unit
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0x14FFFFFF))
            .border(1.dp, PrismColors.GlassBorder, RoundedCornerShape(16.dp))
            .clickable(onClick = onToggle)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(entry.signature, color = PrismColors.PureWhite, fontSize = 14.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text(entry.group, color = PrismColors.MutedZinc, fontSize = 10.sp)
        }
        Text(entry.summary, color = PrismColors.MutedZinc, fontSize = 12.sp)
        AnimatedVisibility(
            visible = open,
            enter = fadeIn(PrismMotion.fastTween()) + expandVertically(PrismMotion.fastTween()),
            exit = fadeOut(PrismMotion.fastTween()) + shrinkVertically(PrismMotion.fastTween())
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                entry.args.forEach { a ->
                    Text(
                        "${a.name}${if (a.optional) " (opcional)" else ""} — ${a.desc}",
                        color = PrismColors.PureWhite,
                        fontSize = 11.sp
                    )
                }
                if (entry.options.isNotEmpty()) {
                    if (entry.optionsTitle.isNotBlank()) Text(entry.optionsTitle, color = PrismColors.MutedZinc, fontSize = 10.sp)
                    entry.options.forEach { o ->
                        val first = o.key.substringBefore(" ·").substringBefore(",").trim()
                        val snippet = when {
                            entry.id == "tags" || entry.id == "sintaxe" -> null
                            first.isEmpty() -> null
                            else -> "\$${entry.id}($first)\$"
                        }
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .then(if (snippet != null) Modifier.clickable { onInsert(snippet) } else Modifier)
                                .padding(vertical = 3.dp, horizontal = 4.dp)
                        ) {
                            Text(o.key, color = PrismColors.PureWhite, fontSize = 11.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(0.42f))
                            Text(o.desc, color = PrismColors.MutedZinc, fontSize = 11.sp, modifier = Modifier.weight(0.58f))
                        }
                    }
                }
                entry.notes.forEach { n -> Text("• $n", color = PrismColors.MutedZinc, fontSize = 11.sp) }
                entry.examples.forEach { ex ->
                    val live = remember(ex.input, env, globals) {
                        Dynamic.eval(ex.input, env, now, globals).ifBlank { "(vazio)" }
                    }
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0x22000000))
                            .clickable { onInsert(ex.input) }
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                    ) {
                        Text(ex.input, color = PrismColors.PureWhite, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                        Text(
                            "agora: $live" + if (ex.note.isNotBlank()) " · ${ex.note}" else "",
                            color = PrismColors.MutedZinc,
                            fontSize = 10.sp
                        )
                    }
                }
                Text("Toque num exemplo para inserir", color = PrismColors.TrackZinc, fontSize = 9.sp)
            }
        }
    }
}
