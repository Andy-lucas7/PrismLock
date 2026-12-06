package com.example.prismlock.model

import java.util.UUID

/**
 * Operações da árvore de camadas usadas pelo painel de Camadas e pelo canvas.
 * Ordem da lista raiz = ordem Z (último = mais à frente). Filhos de pilha = ordem de layout.
 */

data class LayerRow(
    val node: LayerNode,
    val depth: Int,
    /** Posição Z (1 = mais ao fundo) para itens da raiz; null para filhos de pilha. */
    val z: Int?,
    val collapsed: Boolean
)

enum class DropMode { BEFORE, AFTER, INSIDE }

/** Linhas do painel: raiz com o item da frente no topo, filhos na ordem de layout, pilhas recolhidas sem filhos. */
fun List<LayerNode>.panelRows(collapsed: Set<String>): List<LayerRow> {
    val out = ArrayList<LayerRow>(size * 2)
    fun addChildren(kids: List<LayerNode>, depth: Int) {
        for (c in kids) {
            val isCollapsed = c.id in collapsed && c.children.isNotEmpty()
            out.add(LayerRow(c, depth, null, isCollapsed))
            if (!isCollapsed) addChildren(c.children, depth + 1)
        }
    }
    for (i in indices.reversed()) {
        val n = this[i]
        val isCollapsed = n.id in collapsed && n.children.isNotEmpty()
        out.add(LayerRow(n, 0, i + 1, isCollapsed))
        if (!isCollapsed) addChildren(n.children, 1)
    }
    return out
}

fun List<LayerNode>.isRoot(id: String): Boolean = any { it.id == id }

fun List<LayerNode>.rootIdOf(id: String): String? {
    for (r in this) if (r.id == id || r.children.find(id) != null) return r.id
    return null
}

fun LayerNode.containsInSubtree(id: String): Boolean = children.any { it.id == id || it.containsInSubtree(id) }

fun List<LayerNode>.insertBefore(id: String, node: LayerNode): List<LayerNode> {
    val i = indexOfFirst { it.id == id }
    if (i >= 0) return toMutableList().apply { add(i, node) }
    return map { if (it.children.isNotEmpty()) it.copy(children = it.children.insertBefore(id, node)) else it }
}

/**
 * Onde um item novo entra: dentro da pilha selecionada, logo à frente do item selecionado
 * (mesmo nível) ou no topo da raiz.
 */
fun List<LayerNode>.insertSmart(selectedId: String?, node: LayerNode): List<LayerNode> {
    val sel = find(selectedId) ?: return this + node.copy(parentId = null)
    if (node.type == LayerType.DEPTH) return this + node.copy(parentId = null)
    if (sel.type == LayerType.STACK) {
        return mapNode(sel.id) { it.copy(children = it.children + node.copy(parentId = sel.id)) }
    }
    if (sel.type == LayerType.DEPTH) return this + node.copy(parentId = null)
    val parent = parentOf(sel.id)
    return insertAfter(sel.id, node.copy(parentId = parent?.id))
}

/** Move [id] para antes/depois de [targetId] (ordem da lista) ou para dentro da pilha [targetId]. */
fun List<LayerNode>.relocate(id: String, targetId: String, mode: DropMode): List<LayerNode> {
    if (id == targetId) return this
    val node = find(id) ?: return this
    val target = find(targetId) ?: return this
    if (node.containsInSubtree(targetId)) return this
    val targetParent = parentOf(targetId)
    val newParentId = when (mode) {
        DropMode.INSIDE -> if (target.type == LayerType.STACK) target.id else return this
        DropMode.BEFORE, DropMode.AFTER -> targetParent?.id
    }
    if (node.type == LayerType.DEPTH && newParentId != null) return this
    val moved = node.copy(parentId = newParentId)
    val without = removeNode(id)
    return when (mode) {
        DropMode.INSIDE -> without.mapNode(target.id) { it.copy(children = it.children + moved) }
        DropMode.BEFORE -> without.insertBefore(targetId, moved)
        DropMode.AFTER -> without.insertAfter(targetId, moved)
    }
}

/** Retira um filho da pilha e o coloca na raiz, logo à frente da pilha de origem. */
fun List<LayerNode>.liftOutOfStack(id: String): List<LayerNode> {
    val parent = parentOf(id) ?: return this
    val rootId = rootIdOf(parent.id) ?: return this
    return relocate(id, rootId, DropMode.AFTER)
}

/** Caixa de um item no canvas, em coordenadas normalizadas (0..1) do quadro base. */
data class NormBox(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val cx: Float get() = (left + right) * 0.5f
    val cy: Float get() = (top + bottom) * 0.5f
}

/**
 * Agrupa irmãos (mesmo pai) numa pilha nova, na posição Z do mais à frente. A direção e a ordem
 * seguem a disposição na tela; a pilha fica centrada onde os itens estavam.
 */
fun List<LayerNode>.groupIntoStack(
    ids: Set<String>,
    boxes: Map<String, NormBox>,
    unitPerNorm: Pair<Float, Float>
): Pair<List<LayerNode>, String>? {
    val picked = ids.mapNotNull { find(it) }.filter { it.type != LayerType.DEPTH }
    if (picked.size < 2) return null
    val parentIds = picked.map { parentOf(it.id)?.id }.toSet()
    if (parentIds.size != 1) return null
    val parentId = parentIds.first()
    val siblings = if (parentId == null) this else find(parentId)?.children ?: return null
    val pickedIds = picked.map { it.id }.toSet()
    val ordered = siblings.filter { it.id in pickedIds }
    val withBoxes = ordered.mapNotNull { n -> boxes[n.id]?.let { n to it } }
    val union = if (withBoxes.isNotEmpty()) NormBox(
        withBoxes.minOf { it.second.left }, withBoxes.minOf { it.second.top },
        withBoxes.maxOf { it.second.right }, withBoxes.maxOf { it.second.bottom }
    ) else null
    val spreadX = if (withBoxes.size >= 2) withBoxes.maxOf { it.second.cx } - withBoxes.minOf { it.second.cx } else 0f
    val spreadY = if (withBoxes.size >= 2) withBoxes.maxOf { it.second.cy } - withBoxes.minOf { it.second.cy } else 1f
    val horizontal = spreadX * unitPerNorm.first > spreadY * unitPerNorm.second
    val dir = if (horizontal) Dir.HORIZONTAL else Dir.VERTICAL
    val layoutOrder = if (withBoxes.size == ordered.size) {
        withBoxes.sortedBy { if (horizontal) it.second.cx else it.second.cy }.map { it.first }
    } else ordered
    val gaps = if (withBoxes.size == ordered.size && withBoxes.size >= 2) {
        val sorted = withBoxes.sortedBy { if (horizontal) it.second.cx else it.second.cy }.map { it.second }
        sorted.zipWithNext { a, b ->
            if (horizontal) (b.left - a.right) * unitPerNorm.first else (b.top - a.bottom) * unitPerNorm.second
        }.filter { it > 0f }
    } else emptyList()
    val spacing = if (gaps.isNotEmpty()) gaps.average().toFloat().coerceIn(0f, 200f) else 12f
    val stackId = UUID.randomUUID().toString().take(8)
    val stack = LayerNode(
        id = stackId,
        name = if (horizontal) "Grupo H" else "Grupo V",
        type = LayerType.STACK,
        dir = dir,
        spacing = spacing,
        anchor = Anchor.CENTER,
        x = union?.cx ?: ordered.first().x,
        y = union?.cy ?: ordered.first().y,
        parentId = parentId,
        children = layoutOrder.map { it.copy(parentId = stackId) }
    )
    val idxFront = siblings.indexOfFirst { it.id == ordered.last().id }
    val remaining = siblings.filter { it.id !in pickedIds }.toMutableList()
    remaining.add((idxFront - (ordered.size - 1)).coerceIn(0, remaining.size), stack)
    val out = if (parentId == null) remaining else mapNode(parentId) { it.copy(children = remaining) }
    return out to stackId
}

/** Desfaz uma pilha: os filhos voltam ao nível dela, cada um onde aparecia na tela. */
fun List<LayerNode>.ungroupStack(stackId: String, boxes: Map<String, NormBox>): List<LayerNode> {
    val stack = find(stackId)?.takeIf { it.type == LayerType.STACK } ?: return this
    val parentId = parentOf(stackId)?.id
    val placed = stack.children.map { child ->
        val b = boxes[child.id]
        child.copy(
            parentId = parentId,
            anchor = if (b != null) Anchor.CENTER else child.anchor,
            x = b?.cx ?: stack.x,
            y = b?.cy ?: stack.y,
            scale = (child.scale * stack.scale).coerceIn(0.25f, 4f),
            rotation = child.rotation + stack.rotation
        )
    }
    fun splice(list: List<LayerNode>): List<LayerNode> {
        val i = list.indexOfFirst { it.id == stackId }
        return list.toMutableList().apply { removeAt(i); addAll(i, placed) }
    }
    return if (parentId == null) splice(this) else mapNode(parentId) { it.copy(children = splice(it.children)) }
}

fun List<LayerNode>.removeAll(ids: Set<String>): List<LayerNode> =
    filter { it.id !in ids }.map { if (it.children.isNotEmpty()) it.copy(children = it.children.removeAll(ids)) else it }

fun List<LayerNode>.mapAll(ids: Set<String>, f: (LayerNode) -> LayerNode): List<LayerNode> =
    map {
        val self = if (it.id in ids) f(it) else it
        if (self.children.isNotEmpty()) self.copy(children = self.children.mapAll(ids, f)) else self
    }

/** Duplica cada item logo à frente do original; devolve a lista e os ids das cópias. */
fun List<LayerNode>.duplicateAll(ids: Set<String>): Pair<List<LayerNode>, List<String>> {
    var out = this
    val copies = ArrayList<String>(ids.size)
    for (id in ids) {
        val n = out.find(id) ?: continue
        if (n.type == LayerType.DEPTH) continue
        val parent = out.parentOf(id)
        val copy = n.copyDeep(newParentId = parent?.id)
        out = out.insertAfter(id, copy)
        copies.add(copy.id)
    }
    return out to copies
}

/** Remove da seleção ids que estejam dentro de outro item selecionado (a operação já leva o pai). */
fun List<LayerNode>.topLevelOf(ids: Set<String>): Set<String> =
    ids.filterTo(LinkedHashSet()) { id ->
        var p = parentOf(id)
        var covered = false
        while (p != null) {
            if (p.id in ids) { covered = true; break }
            p = parentOf(p.id)
        }
        !covered
    }
