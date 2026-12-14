package com.example.prismlock.model

/**
 * Edições que atuam sobre vários itens: alinhar, distribuir, igualar tamanho, espelhar e copiar estilo.
 * Tudo puro (sem Android): recebe as caixas normalizadas que o canvas mediu ([NormBox], 0..1 da tela)
 * e devolve a lista de camadas nova. Só itens da raiz têm posição própria; filhos de pilha seguem o layout.
 */
enum class AlignOp { LEFT, CENTER_H, RIGHT, TOP, CENTER_V, BOTTOM }

/**
 * Alinha [ids] pela borda/centro pedido. Com um item só, ou [toScreen], a referência é a tela;
 * com vários, é a caixa que envolve a seleção.
 */
fun List<LayerNode>.aligned(ids: Set<String>, boxes: Map<String, NormBox>, op: AlignOp, toScreen: Boolean): List<LayerNode> {
    val roots = movableRoots(ids, boxes)
    if (roots.isEmpty()) return this
    val sel = roots.map { boxes.getValue(it) }
    val useScreen = toScreen || roots.size == 1
    val refLeft = if (useScreen) 0f else sel.minOf { it.left }
    val refRight = if (useScreen) 1f else sel.maxOf { it.right }
    val refTop = if (useScreen) 0f else sel.minOf { it.top }
    val refBottom = if (useScreen) 1f else sel.maxOf { it.bottom }
    val deltas = roots.associateWith { id ->
        val b = boxes.getValue(id)
        when (op) {
            AlignOp.LEFT -> (refLeft - b.left) to 0f
            AlignOp.CENTER_H -> ((refLeft + refRight) * 0.5f - b.cx) to 0f
            AlignOp.RIGHT -> (refRight - b.right) to 0f
            AlignOp.TOP -> 0f to (refTop - b.top)
            AlignOp.CENTER_V -> 0f to ((refTop + refBottom) * 0.5f - b.cy)
            AlignOp.BOTTOM -> 0f to (refBottom - b.bottom)
        }
    }
    return moveBy(deltas)
}

/** Espaço igual entre 3 ou mais itens, mantendo o primeiro e o último no lugar. */
fun List<LayerNode>.distributed(ids: Set<String>, boxes: Map<String, NormBox>, horizontal: Boolean): List<LayerNode> {
    val roots = movableRoots(ids, boxes)
    if (roots.size < 3) return this
    val ordered = roots.sortedBy { if (horizontal) boxes.getValue(it).left else boxes.getValue(it).top }
    val sizes = ordered.map { val b = boxes.getValue(it); if (horizontal) b.right - b.left else b.bottom - b.top }
    val first = boxes.getValue(ordered.first())
    val last = boxes.getValue(ordered.last())
    val start = if (horizontal) first.left else first.top
    val end = if (horizontal) last.right else last.bottom
    val gap = (end - start - sizes.sum()) / (ordered.size - 1)
    var cursor = start
    val deltas = HashMap<String, Pair<Float, Float>>(ordered.size)
    ordered.forEachIndexed { i, id ->
        val b = boxes.getValue(id)
        val d = cursor - (if (horizontal) b.left else b.top)
        deltas[id] = if (horizontal) d to 0f else 0f to d
        cursor += sizes[i] + gap
    }
    return moveBy(deltas)
}

/** Iguala largura (ou altura) dos itens à do [referenceId] ajustando a escala, sem distorcer. */
fun List<LayerNode>.matchedSize(ids: Set<String>, boxes: Map<String, NormBox>, referenceId: String, width: Boolean): List<LayerNode> {
    val refRoot = rootIdOf(referenceId) ?: return this
    val ref = boxes[refRoot] ?: return this
    val target = if (width) ref.right - ref.left else ref.bottom - ref.top
    if (target <= 0f) return this
    val factors = movableRoots(ids, boxes).filter { it != refRoot }.associateWith { id ->
        val b = boxes.getValue(id)
        val cur = if (width) b.right - b.left else b.bottom - b.top
        if (cur > 0f) target / cur else 1f
    }
    if (factors.isEmpty()) return this
    return map { n -> factors[n.id]?.let { f -> n.copy(scale = (n.scale * f).coerceIn(0.05f, 8f)) } ?: n }
}

/** Inverte o espelhamento de cada item selecionado (filhos de pilha também espelham). */
fun List<LayerNode>.flipped(ids: Set<String>, horizontal: Boolean): List<LayerNode> =
    mapAll(ids) { if (horizontal) it.copy(flipX = !it.flipX) else it.copy(flipY = !it.flipY) }

/**
 * Aplica a aparência de [src] (cor, preenchimento, vidro, sombra, contorno, fonte, cantos, opacidade e
 * fórmulas de cor/opacidade) mantendo conteúdo, posição, tamanho e ações do item.
 */
fun LayerNode.withStyleOf(src: LayerNode): LayerNode = copy(
    opacity = src.opacity,
    blend = src.blend,
    font = src.font,
    weight = src.weight,
    axes = src.axes,
    letterSpacing = src.letterSpacing,
    lineSpacing = src.lineSpacing,
    stretch = src.stretch,
    strokeCompensation = src.strokeCompensation,
    stretchTop = src.stretchTop,
    stretchBottom = src.stretchBottom,
    fill = src.fill,
    color = src.color,
    color2 = src.color2,
    gradientKind = src.gradientKind,
    gradientAngle = src.gradientAngle,
    glass = src.glass,
    shadowRadius = src.shadowRadius,
    shadowColor = src.shadowColor,
    shadowDx = src.shadowDx,
    shadowDy = src.shadowDy,
    strokeWidth = src.strokeWidth,
    strokeColor = src.strokeColor,
    corner = src.corner,
    trackColor = src.trackColor,
    fxColor = src.fxColor,
    fxOpacity = src.fxOpacity
)

/** Propriedades que diferem entre os itens, com o nome mostrado no editor ("misto"). */
fun mixedProperties(nodes: List<LayerNode>): List<String> {
    if (nodes.size < 2) return emptyList()
    return MIXED_PROBES.mapNotNull { (label, get) ->
        val first = get(nodes[0])
        if (nodes.any { get(it) != first }) label else null
    }
}

private val MIXED_PROBES: List<Pair<String, (LayerNode) -> Any?>> = listOf(
    "Texto" to { n -> n.text },
    "Fonte" to { n -> n.font },
    "Tamanho" to { n -> n.size },
    "Peso" to { n -> n.weight },
    "Cor" to { n -> n.color },
    "Preenchimento" to { n -> n.fill },
    "Cor 2" to { n -> n.color2 },
    "Vidro" to { n -> n.glass },
    "Opacidade" to { n -> n.opacity },
    "Sombra" to { n -> listOf(n.shadowRadius, n.shadowColor, n.shadowDx, n.shadowDy) },
    "Contorno" to { n -> n.strokeWidth to n.strokeColor },
    "Cantos" to { n -> n.corner },
    "Escala" to { n -> n.scale },
    "Rotação" to { n -> n.rotation },
    "Âncora" to { n -> n.anchor },
    "Posição X" to { n -> n.x },
    "Posição Y" to { n -> n.y },
    "Visível quando" to { n -> n.cond },
    "Toque" to { n -> n.touch }
)

/** Raízes distintas da seleção que têm caixa medida e não estão travadas. */
private fun List<LayerNode>.movableRoots(ids: Set<String>, boxes: Map<String, NormBox>): List<String> =
    ids.mapNotNull { rootIdOf(it) }.distinct().filter { id -> id in boxes && find(id)?.locked == false }

private fun List<LayerNode>.moveBy(deltas: Map<String, Pair<Float, Float>>): List<LayerNode> =
    map { n ->
        val d = deltas[n.id] ?: return@map n
        n.copy(x = (n.x + d.first).coerceIn(-0.5f, 1.5f), y = (n.y + d.second).coerceIn(-0.5f, 1.5f))
    }

/** Faixa do controle único de tamanho do texto (px na largura base de 1080). */
val TEXT_SIZE_RANGE = 12f..1080f

/**
 * Incorpora a escala (vezes [extra]) às medidas reais do item, deixando scale = 1. Assim o tamanho
 * mostrado no editor é sempre o tamanho visível. Pilhas não têm medida própria e seguem usando a escala.
 */
fun LayerNode.withScaleFolded(extra: Float = 1f): LayerNode {
    if (type == LayerType.STACK || type == LayerType.DEPTH) {
        return if (extra == 1f) this else copy(scale = (scale * extra).coerceIn(0.25f, 4f))
    }
    val k = scale * extra
    if (k == 1f) return this
    return copy(
        size = (size * k).coerceIn(TEXT_SIZE_RANGE),
        w = (w * k).coerceIn(2f, 2000f),
        h = (h * k).coerceIn(2f, 2000f),
        corner = corner * k,
        strokeWidth = strokeWidth * k,
        shadowRadius = shadowRadius * k,
        shadowDx = shadowDx * k,
        shadowDy = shadowDy * k,
        scale = 1f
    )
}
