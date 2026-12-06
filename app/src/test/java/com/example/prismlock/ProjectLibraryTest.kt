package com.example.prismlock

import com.example.prismlock.data.ProjectLibrary
import com.example.prismlock.model.Project
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ProjectLibraryTest {
    @get:Rule val tmp = TemporaryFolder()

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private fun lib(dir: File) = ProjectLibrary(dir, json) { runCatching { json.decodeFromString(Project.serializer(), it) }.getOrNull() }
    private fun p(id: String, title: String = id) = Project(id = id, title = title)

    @Test fun migratesOnceThenReadsFromFiles() = runBlocking {
        val dir = tmp.newFolder("themes")
        var migrations = 0
        val first = lib(dir).load({ listOf(p("a"), p("b"), p("c")) }, { migrations++ })
        assertEquals(listOf("a", "b", "c"), first.map { it.id })
        assertEquals(1, migrations)
        assertTrue(File(dir, "order.json").exists())

        val reloaded = lib(dir).load({ error("legacy não deveria ser lido de novo") }, { migrations++ })
        assertEquals(listOf("a", "b", "c"), reloaded.map { it.id })
        assertEquals(1, migrations)
    }

    @Test fun upsertKeepsOrderAndWritesOnlyThatProject() = runBlocking {
        val dir = tmp.newFolder("widgets")
        val l = lib(dir)
        l.load({ listOf(p("a"), p("b")) }, {})
        l.upsert(p("b", "Novo B"), { emptyList() }, {})
        l.upsert(p("z"), { emptyList() }, {})
        assertEquals(listOf("a", "b", "z"), l.flow().first().map { it.id })
        val fresh = lib(dir).load({ emptyList() }, {})
        assertEquals(listOf("a", "b", "z"), fresh.map { it.id })
        assertEquals("Novo B", fresh[1].title)
    }

    @Test fun removeDeletesFileAndRefillsWhenEmpty() = runBlocking {
        val dir = tmp.newFolder("t")
        val l = lib(dir)
        l.load({ listOf(p("only")) }, {})
        val (removed, remaining) = l.remove("only", { p("fallback") }, { emptyList() }, {})
        assertEquals("only", removed?.id)
        assertEquals(listOf("fallback"), remaining.map { it.id })
        assertFalse(File(dir, "only.json").exists())
        val (none, _) = l.remove("ausente", { p("x") }, { emptyList() }, {})
        assertNull(none)
        assertEquals(listOf("fallback"), lib(dir).load({ emptyList() }, {}).map { it.id })
    }

    @Test fun duplicatedLegacyIdsCollapseKeepingLastCopy() = runBlocking {
        val list = lib(tmp.newFolder("dup")).load({ listOf(p("a", "velho"), p("b"), p("a", "novo")) }, {})
        assertEquals(listOf("b", "a"), list.map { it.id })
        assertEquals("novo", list[1].title)
    }

    @Test fun unsafeIdsBecomeSafeFileNames() {
        assertEquals("a_b_c", ProjectLibrary.safeName("a/b:c"))
    }
}
