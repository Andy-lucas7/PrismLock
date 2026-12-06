package com.example.prismlock

import com.example.prismlock.engine.SmartSnap
import com.example.prismlock.model.Dir
import com.example.prismlock.model.DropMode
import com.example.prismlock.model.LayerNode
import com.example.prismlock.model.LayerType
import com.example.prismlock.model.NormBox
import com.example.prismlock.model.find
import com.example.prismlock.model.groupIntoStack
import com.example.prismlock.model.insertSmart
import com.example.prismlock.model.liftOutOfStack
import com.example.prismlock.model.panelRows
import com.example.prismlock.model.parentOf
import com.example.prismlock.model.relocate
import com.example.prismlock.model.topLevelOf
import com.example.prismlock.model.ungroupStack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class LayerTreeOpsTest {
    private val a = LayerNode(id = "a", name = "A")
    private val b = LayerNode(id = "b", name = "B")
    private val c = LayerNode(id = "c", name = "C")
    private val stack = LayerNode(id = "s", name = "S", type = LayerType.STACK, children = listOf(LayerNode(id = "k1", parentId = "s"), LayerNode(id = "k2", parentId = "s")))

    @Test
    fun panelShowsFrontOnTopAndChildrenInLayoutOrder() {
        val rows = listOf(a, stack, b).panelRows(emptySet())
        assertEquals(listOf("b", "s", "k1", "k2", "a"), rows.map { it.node.id })
        assertEquals(listOf(3, 2, null, null, 1), rows.map { it.z })
        val collapsed = listOf(a, stack, b).panelRows(setOf("s"))
        assertEquals(listOf("b", "s", "a"), collapsed.map { it.node.id })
    }

    @Test
    fun smartInsertGoesIntoStackOrInFrontOfSelection() {
        val layers = listOf(a, stack, b)
        val n = LayerNode(id = "n")
        assertEquals("s", layers.insertSmart("s", n).parentOf("n")?.id)
        assertEquals(listOf("a", "n", "s", "b"), layers.insertSmart("a", n).map { it.id })
        assertEquals(listOf("k1", "n", "k2"), layers.insertSmart("k1", n).find("s")!!.children.map { it.id })
        assertEquals("n", layers.insertSmart(null, n).last().id)
    }

    @Test
    fun relocateMovesAcrossLevelsAndKeepsParentIdConsistent() {
        val layers = listOf(a, stack, b)
        val into = layers.relocate("a", "s", DropMode.INSIDE)
        assertEquals(listOf("k1", "k2", "a"), into.find("s")!!.children.map { it.id })
        assertEquals("s", into.find("a")!!.parentId)
        val out = layers.relocate("k1", "b", DropMode.AFTER)
        assertEquals(listOf("a", "s", "b", "k1"), out.map { it.id })
        assertNull(out.find("k1")!!.parentId)
        // Pilha não entra dentro de si mesma.
        assertSame(layers, layers.relocate("s", "k1", DropMode.BEFORE))
        assertEquals(listOf("a", "s", "k1", "b"), layers.liftOutOfStack("k1").map { it.id })
    }

    @Test
    fun groupAndUngroupKeepScreenPositions() {
        val layers = listOf(a, b, c)
        val boxes = mapOf(
            "a" to NormBox(0.1f, 0.1f, 0.2f, 0.15f),
            "b" to NormBox(0.4f, 0.1f, 0.5f, 0.15f),
            "c" to NormBox(0.7f, 0.1f, 0.8f, 0.15f)
        )
        val (grouped, sid) = layers.groupIntoStack(setOf("a", "b"), boxes, 1080f to 2400f)!!
        assertEquals(listOf(sid, "c"), grouped.map { it.id })
        val g = grouped.find(sid)!!
        assertEquals(Dir.HORIZONTAL, g.dir)
        assertEquals(listOf("a", "b"), g.children.map { it.id })
        assertTrue(g.children.all { it.parentId == sid })
        val back = grouped.ungroupStack(sid, boxes)
        assertEquals(listOf("a", "b", "c"), back.map { it.id })
        assertEquals(0.15f, back.find("a")!!.x, 1e-4f)
        assertTrue(back.all { it.parentId == null })
    }

    @Test
    fun groupRefusesMixedLevelsAndTopLevelDropsCoveredChildren() {
        val layers = listOf(a, stack)
        assertNull(layers.groupIntoStack(setOf("a", "k1"), emptyMap(), 1080f to 2400f))
        assertEquals(setOf("s"), layers.topLevelOf(setOf("s", "k1")))
    }

    @Test
    fun smartSnapPrefersClosestAndSticksWithHysteresis() {
        val guides = SmartSnap.guidesFor(listOf(floatArrayOf(100f, 0f, 200f, 50f)), 1080f, 2400f, 60f, vertical = true)
        val hit = SmartSnap.Hit()
        SmartSnap.snap(197f, 40f, guides, 8f, null, hit)
        assertNotNull(hit.guide)
        assertEquals(200f, hit.guide!!.pos, 0f)
        assertEquals(3f, hit.delta, 0f)
        val sticky = hit.guide
        SmartSnap.snap(189f, 40f, guides, 8f, sticky, hit)
        assertSame(sticky, hit.guide)
        SmartSnap.snap(189f, 40f, guides, 8f, null, hit)
        assertNull(hit.guide)
    }
}
