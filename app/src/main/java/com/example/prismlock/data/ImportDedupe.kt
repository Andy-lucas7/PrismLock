package com.example.prismlock.data

import com.example.prismlock.model.Project

/** Decide se um pacote importado já existe na biblioteca e como gerar as variantes "Substituir" / "Manter os dois". */
object ImportDedupe {

    /** Mesmo tipo (tela ou widget) e mesma origem; sem origem conhecida, cai para o título. */
    fun findExisting(incoming: Project, library: List<Project>): Project? {
        val same = library.filter { it.isWidget == incoming.isWidget && it.id != incoming.id }
        val origin = incoming.sourceId
        if (origin != null) {
            same.firstOrNull { it.id == origin || it.sourceId == origin }?.let { return it }
        }
        val title = incoming.title.trim()
        return same.firstOrNull { it.title.trim().equals(title, ignoreCase = true) }
    }

    /** Assume o id do existente para ocupar o mesmo lugar no Hub (e continuar aplicado, se estava). */
    fun replacing(incoming: Project, existing: Project): Project = incoming.copy(id = existing.id)

    /** Mantém os dois com um título livre: "Nome (2)", "Nome (3)"… */
    fun keepingBoth(incoming: Project, library: List<Project>): Project {
        val taken = library.filter { it.isWidget == incoming.isWidget }.mapTo(HashSet()) { it.title.trim().lowercase() }
        val base = incoming.title.trim().replace(SUFFIX, "")
        var n = 2
        while ("$base ($n)".lowercase() in taken) n++
        return incoming.copy(title = "$base ($n)")
    }

    private val SUFFIX = Regex("""\s\(\d+\)$""")
}
