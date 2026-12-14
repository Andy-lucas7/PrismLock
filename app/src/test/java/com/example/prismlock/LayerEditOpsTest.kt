package com.example.prismlock

import com.example.prismlock.model.AlignOp
import com.example.prismlock.model.LayerNode
import com.example.prismlock.model.NormBox
import com.example.prismlock.model.aligned
import com.example.prismlock.model.distributed
import com.example.prismlock.model.flipped
import com.example.prismlock.model.matchedSize
import com.example.prismlock.model.mixedProperties
import com.example.prismlock.model.withStyleOf
import com.example.prismlock.model.withScaleFolded
import com.example.prismlock.model.LayerType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LayerEditOpsTest {
    private fun n(id: String, x: Float, y: Float = 0.5f) = LayerNode(id = id, x = x, y = y)
    private val eps = 1e-5f

    @Test fun alignsSelectionToItsOwnLeftEdge() {
        val layers = listOf(n("a", 0.20f), n("b", 0.50f))
        val boxes = mapOf("a" to NormBox(0.10f, 0.4f, 0.30f, 0.5f), "b" to NormBox(0.40f, 0.6f, 0.60f, 0.7f))
        val out = layers.aligned(setOf("a", "b"), boxes, AlignOp.LEFT, toScreen = false)
        assertEquals(0.20f, out[0].x, eps)
        assertEquals(0.20f, out[1].x, eps) // b andou -0.30 para a borda 0.10
    }

    @Test fun singleItemCentersOnScreen() {
        val out = listOf(n("a", 0.10f)).aligned(setOf("a"), mapOf("a" to NormBox(0.0f, 0f, 0.2f, 0.1f)), AlignOp.CENTER_H, toScreen = false)
        assertEquals(0.50f, out[0].x, eps)
    }

    @Test fun lockedItemsStayPut() {
        val layers = listOf(n("a", 0.2f).copy(locked = true), n("b", 0.5f))
        val boxes = mapOf("a" to NormBox(0.1f, 0f, 0.3f, 0.1f), "b" to NormBox(0.4f, 0f, 0.6f, 0.1f))
        val out = layers.aligned(setOf("a", "b"), boxes, AlignOp.RIGHT, toScreen = true)
        assertEquals(0.2f, out[0].x, eps)
        assertEquals(0.9f, out[1].x, eps)
    }

    @Test fun distributesWithEqualGaps() {
        val layers = listOf(n("a", 0f), n("b", 0f), n("c", 0f))
        val boxes = mapOf(
            "a" to NormBox(0.0f, 0f, 0.1f, 0.1f),
            "b" to NormBox(0.15f, 0f, 0.25f, 0.1f),
            "c" to NormBox(0.9f, 0f, 1.0f, 0.1f)
        )
        val out = layers.distributed(setOf("a", "b", "c"), boxes, horizontal = true)
        assertEquals(0f, out[0].x, eps)
        assertEquals(0.30f, out[1].x, eps) // gap = (1.0 - 0.3) / 2 = 0.35 → b começa em 0.45 (andou +0.30)
        assertEquals(0f, out[2].x, eps)
    }

    @Test fun matchWidthScalesOthersToReference() {
        val layers = listOf(n("a", 0f), n("b", 0f).copy(scale = 2f))
        val boxes = mapOf("a" to NormBox(0f, 0f, 0.4f, 0.1f), "b" to NormBox(0f, 0f, 0.2f, 0.1f))
        val out = layers.matchedSize(setOf("a", "b"), boxes, referenceId = "a", width = true)
        assertEquals(1f, out[0].scale, eps)
        assertEquals(4f, out[1].scale, eps)
    }

    @Test fun foldingScaleMovesItIntoRealSize() {
        val text = LayerNode(id = "t", type = LayerType.TEXT, size = 300f, scale = 2f)
        val folded = text.withScaleFolded()
        assertEquals(600f, folded.size, eps)
        assertEquals(1f, folded.scale, eps)
        val pinched = folded.withScaleFolded(1.5f)
        assertEquals(900f, pinched.size, eps)
        assertEquals(1080f, folded.withScaleFolded(3f).size, eps)
        val stack = LayerNode(id = "s", type = LayerType.STACK, scale = 1f).withScaleFolded(2f)
        assertEquals(2f, stack.scale, eps)
    }
    @Test fun flipTogglesAndStyleKeepsContent() {
        val a = n("a", 0.1f).copy(text = "A", color = 0xFF112233.toInt(), corner = 3f)
        val b = n("b", 0.9f).copy(text = "B", color = 0xFFFFFFFF.toInt())
        assertTrue(listOf(a).flipped(setOf("a"), horizontal = true)[0].flipX)
        val styled = b.withStyleOf(a)
        assertEquals("B", styled.text)
        assertEquals(0.9f, styled.x, eps)
        assertEquals(a.color, styled.color)
        assertEquals(3f, styled.corner, eps)
        assertEquals(listOf("Texto", "Cor", "Cantos", "Posição X"), mixedProperties(listOf(a, b)))
    }
}
