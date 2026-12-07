package com.example.prismlock

import com.example.prismlock.data.Env
import com.example.prismlock.engine.Dynamic
import com.example.prismlock.engine.FxDocs
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

/** Os resultados mostrados no Dicionário ƒx vêm do motor real: se o motor mudar, este teste avisa. */
class FxDocsTest {
    private val now = LocalDateTime.of(2026, 11, 17, 18, 45, 30)
    private val env = Env(
        battery = 60,
        charging = true,
        temp = 24,
        city = "São Paulo",
        alarm = "20:00",
        locked = false,
        mediaVolume = 75,
        mediaPlaying = true
    )
    private val globals = mapOf("modo" to "Escuro", "cor" to "#FF7AA7FF")

    @Test
    fun everyDocumentedExampleMatchesTheEngine() {
        val mismatches = FxDocs.ENTRIES.flatMap { entry ->
            entry.examples.mapNotNull { ex ->
                val expected = ex.expected ?: return@mapNotNull null
                val actual = Dynamic.eval(ex.input, env, now, globals)
                if (actual == expected) null else "${entry.id}: ${ex.input} esperado <$expected> veio <$actual>"
            }
        }
        assertTrue(mismatches.joinToString("\n"), mismatches.isEmpty())
    }

    @Test
    fun everyEntryHasExamplesAndAKnownGroup() {
        for (entry in FxDocs.ENTRIES) {
            assertTrue(entry.id, entry.examples.isNotEmpty())
            assertTrue(entry.id, entry.group in FxDocs.GROUPS)
        }
        val engineFunctions = listOf("df", "tf", "bi", "si", "wi", "mi", "ai", "gv", "ce", "fl", "if", "tc", "mu")
        val documented = FxDocs.ENTRIES.map { it.id }.toSet()
        assertTrue((engineFunctions - documented).toString(), documented.containsAll(engineFunctions))
    }

    @Test
    fun searchFindsByOptionAndGroup() {
        assertTrue(FxDocs.search("wifi", null).any { it.id == "si" })
        assertTrue(FxDocs.search("", "Cor").all { it.group == "Cor" })
    }
}
