package com.example.prismlock

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * O regex do Android (ICU) recusa `{` e `}` soltos que a JVM aceita; o erro só aparece no aparelho,
 * em geral num inicializador estático, derrubando o app. Varre os literais passados a `Regex(...)`
 * e exige que toda chave seja escapada ou faça parte de um quantificador `{n}`, `{n,}`, `{n,m}`.
 */
class IcuRegexSafetyTest {
    private val call = Regex("""(?:Regex|Pattern\.compile)\(\s*"((?:[^"\\]|\\.)*)"""")
    private val quantifier = Regex("""\{\d+(,\d*)?}""")

    @Test fun everyBraceInRegexLiteralsIsEscapedOrAQuantifier() {
        val root = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
        val bad = mutableListOf<String>()
        root.walkTopDown().filter { it.extension == "kt" }.forEach { f ->
            call.findAll(f.readText()).forEach { m ->
                val pattern = unescapeKotlin(m.groupValues[1])
                if (Regex("""\$[{A-Za-z_]""").containsMatchIn(pattern)) return@forEach // string com interpolação: fora do escopo
                problem(pattern)?.let { bad += "${f.name}: \"$pattern\" ($it)" }
            }
        }
        assertTrue("Chaves soltas em regex (quebram no Android):\n" + bad.joinToString("\n"), bad.isEmpty())
    }

    @Test fun detectsTheBraceThatCrashedTheWidgetProvider() {
        assertTrue(problem("\\{(HH|mm)[^}]*}") != null)
        assertTrue(problem("\\{(HH|mm)[^}]*\\}") == null)
        assertTrue(problem("^\\d{1,2}:\\d{2}$") == null)
    }

    private fun unescapeKotlin(s: String) = s.replace("\\\\", "\u0000").replace("\\\"", "\"").replace("\u0000", "\\")

    private fun problem(p: String): String? {
        var i = 0
        var inClass = false
        while (i < p.length) {
            val c = p[i]
            when {
                c == '\\' -> { i += 2; continue }
                inClass -> if (c == ']') inClass = false
                c == '[' -> { inClass = true; if (p.getOrNull(i + 1) == '^') i++; if (p.getOrNull(i + 1) == ']') i++ }
                c == '{' -> {
                    val q = quantifier.matchAt(p, i) ?: return "'{' solto no índice $i"
                    i = q.range.last + 1
                    continue
                }
                c == '}' -> return "'}' solto no índice $i"
            }
            i++
        }
        return null
    }
}
