package com.example.prismlock

import com.example.prismlock.data.ImportDedupe
import com.example.prismlock.model.Project
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ImportDedupeTest {
    private fun p(id: String, title: String, src: String? = null, widget: Boolean = false) =
        Project(id = id, title = title, sourceId = src, isWidget = widget, layers = emptyList())

    @Test
    fun matchesByOriginBeforeTitle() {
        val lib = listOf(p("a", "Neon"), p("b", "Outro", src = "orig"))
        assertEquals("b", ImportDedupe.findExisting(p("new", "Neon", src = "orig"), lib)?.id)
    }

    @Test
    fun reimportingOwnExportMatchesById() {
        val lib = listOf(p("orig", "Meu tema"))
        assertEquals("orig", ImportDedupe.findExisting(p("new", "Renomeado", src = "orig"), lib)?.id)
    }

    @Test
    fun fallsBackToTitleAndRespectsType() {
        val lib = listOf(p("w", "Relógio", widget = true), p("t", "relógio "))
        assertEquals("t", ImportDedupe.findExisting(p("new", "Relógio", src = "x"), lib)?.id)
        assertNull(ImportDedupe.findExisting(p("new", "Nada", src = "x"), lib))
    }

    @Test
    fun keepBothPicksFreeSuffix() {
        val lib = listOf(p("a", "Neon"), p("b", "Neon (2)"))
        assertEquals("Neon (3)", ImportDedupe.keepingBoth(p("n", "Neon (2)"), lib).title)
    }

    @Test
    fun replaceTakesExistingId() {
        assertEquals("a", ImportDedupe.replacing(p("n", "Neon"), p("a", "Neon")).id)
    }
}
