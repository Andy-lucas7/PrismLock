package com.example.prismlock

import com.example.prismlock.model.LayerNode
import com.example.prismlock.model.LayerType
import com.example.prismlock.model.Project
import com.example.prismlock.model.TouchAction
import com.example.prismlock.model.TouchActionType
import com.example.prismlock.model.externalTouchLayers
import com.example.prismlock.model.withoutExternalTouchActions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ImportTouchSafetyTest {
    private val project = Project(
        layers = listOf(
            LayerNode(name = "Link", touch = TouchAction(type = TouchActionType.OPEN_URL, url = "intent://x")),
            LayerNode(
                name = "Pilha",
                type = LayerType.STACK,
                children = listOf(
                    LayerNode(name = "App", touch = TouchAction(type = TouchActionType.OPEN_APP, targetPackage = "a.b")),
                    LayerNode(name = "Play", touch = TouchAction(type = TouchActionType.MEDIA_PLAY_PAUSE))
                )
            )
        )
    )

    @Test
    fun findsExternalActionsInsideStacks() {
        assertEquals(listOf("Link", "App"), project.externalTouchLayers().map { it.name })
    }

    @Test
    fun strippingKeepsInternalActions() {
        val clean = project.withoutExternalTouchActions()
        assertTrue(clean.externalTouchLayers().isEmpty())
        val play = clean.layers[1].children[1]
        assertEquals(TouchActionType.MEDIA_PLAY_PAUSE, play.touch.type)
    }
}
