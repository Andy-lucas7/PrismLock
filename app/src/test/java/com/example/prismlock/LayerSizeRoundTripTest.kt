package com.example.prismlock

import com.example.prismlock.model.LayerNode
import com.example.prismlock.model.Presets
import com.example.prismlock.model.Project
import com.example.prismlock.model.migrated
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Guarda contra "itens encolhendo aos poucos": salvar/abrir/migrar repetidamente um projeto não
 * pode alterar tamanho, escala, largura/altura nem posição de nenhuma camada.
 */
class LayerSizeRoundTripTest {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private fun LayerNode.geometry(): List<Float> =
        listOf(size, scale, w, h, x, y, stretch, rotation) + children.flatMap { it.geometry() }

    @Test
    fun thousandSaveLoadCyclesKeepEveryLayerGeometry() {
        for ((_, build) in Presets.all) {
            val original = Project(layers = build())
            var p = original
            repeat(1000) {
                val raw = json.encodeToString(Project.serializer(), p)
                p = json.decodeFromString(Project.serializer(), raw).migrated()
            }
            assertEquals(
                original.layers.flatMap { it.geometry() },
                p.layers.flatMap { it.geometry() }
            )
        }
    }
}
