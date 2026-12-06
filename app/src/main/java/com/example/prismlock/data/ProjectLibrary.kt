package com.example.prismlock.data

import android.util.Log
import com.example.prismlock.model.Project
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException

/**
 * Coleção de projetos com um arquivo JSON por projeto (`<dir>/<id>.json`) e um índice leve com a
 * ordem (`order.json`). Salvar um projeto grava só o arquivo dele: nada de recodificar a lista inteira
 * a cada mudança. Só o processo da interface usa; o :wallpaper lê os espelhos IPC.
 *
 * Migração: na primeira carga sem índice, [legacy] fornece a lista antiga (DataStore); os arquivos são
 * gravados e só depois o índice. Se o processo morrer no meio, a próxima carga refaz do zero.
 */
internal class ProjectLibrary(
    private val dir: File,
    private val json: Json,
    private val decode: (String) -> Project?
) {
    private val state = MutableStateFlow<List<Project>?>(null)
    private val mutex = Mutex()
    private val orderSerializer = ListSerializer(String.serializer())

    private val orderFile: File get() = File(dir, ORDER_FILE)

    private fun fileFor(id: String): File = File(dir, safeName(id) + ".json")

    /** Lista atual; carrega do disco (ou migra) na primeira chamada. */
    suspend fun load(legacy: suspend () -> List<Project>, onMigrated: suspend () -> Unit): List<Project> {
        state.value?.let { return it }
        return mutex.withLock {
            state.value ?: withContext(Dispatchers.IO) {
                dir.mkdirs()
                val loaded = if (orderFile.exists()) readAll() else null
                val list = loaded ?: migrate(legacy()).also { onMigrated() }
                state.value = list
                list
            }
        }
    }

    fun flow(): Flow<List<Project>> = state.filterNotNull()

    suspend fun upsert(p: Project, legacy: suspend () -> List<Project>, onMigrated: suspend () -> Unit) {
        load(legacy, onMigrated)
        mutex.withLock {
            withContext(Dispatchers.IO) {
                val cur = state.value.orEmpty()
                val idx = cur.indexOfFirst { it.id == p.id }
                val next = if (idx >= 0) cur.toMutableList().apply { set(idx, p) } else cur + p
                writeProject(p)
                if (idx < 0) writeOrder(next)
                state.value = next
            }
        }
    }

    /** Remove e devolve o projeto removido. [ifEmpty] repõe algo se a coleção ficaria vazia. */
    suspend fun remove(
        id: String,
        ifEmpty: () -> Project,
        legacy: suspend () -> List<Project>,
        onMigrated: suspend () -> Unit
    ): Pair<Project?, List<Project>> {
        load(legacy, onMigrated)
        return mutex.withLock {
            withContext(Dispatchers.IO) {
                val cur = state.value.orEmpty()
                val removed = cur.firstOrNull { it.id == id }
                var next = cur.filterNot { it.id == id }
                if (next.isEmpty()) {
                    val fallback = ifEmpty()
                    writeProject(fallback)
                    next = listOf(fallback)
                }
                writeOrder(next)
                if (removed != null && next.none { it.id == removed.id }) fileFor(removed.id).delete()
                state.value = next
                removed to next
            }
        }
    }

    private fun readAll(): List<Project>? {
        val order = try {
            json.decodeFromString(orderSerializer, orderFile.readText())
        } catch (e: SerializationException) {
            Log.w(TAG, "Índice corrompido em ${dir.name}; recompondo pelos arquivos", e)
            null
        } catch (e: IOException) {
            Log.w(TAG, "Índice ilegível em ${dir.name}", e)
            null
        }
        val files = dir.listFiles { f -> f.isFile && f.name.endsWith(".json") && f.name != ORDER_FILE }.orEmpty()
        val byName = files.associateBy { it.name }
        val out = ArrayList<Project>(files.size)
        val seen = HashSet<String>()
        fun take(f: File) {
            if (!seen.add(f.name)) return
            val p = try { decode(f.readText()) } catch (e: IOException) { Log.w(TAG, "Falha lendo ${f.name}", e); null }
            if (p != null) out += p else backupBroken(f)
        }
        order?.forEach { id -> byName[safeName(id) + ".json"]?.let(::take) }
        files.sortedBy { it.lastModified() }.forEach(::take)
        if (order == null || order.size != out.size) writeOrder(out)
        return out
    }

    /** Ids repetidos na lista antiga viram um só (o último salvo vence): a coleção nunca tem chave duplicada. */
    private fun migrate(legacyList: List<Project>): List<Project> {
        val list = legacyList.asReversed().distinctBy { it.id }.asReversed()
        list.forEach(::writeProject)
        writeOrder(list)
        return list
    }

    private fun writeProject(p: Project) {
        writeAtomic(fileFor(p.id), json.encodeToString(Project.serializer(), p))
    }

    private fun writeOrder(list: List<Project>) {
        writeAtomic(orderFile, json.encodeToString(orderSerializer, list.map { it.id }))
    }

    private fun backupBroken(f: File) {
        val dst = File(dir, "broken_${System.currentTimeMillis()}_${f.name}.bak")
        if (!f.renameTo(dst)) Log.w(TAG, "Não consegui separar ${f.name}")
    }

    private fun writeAtomic(target: File, text: String) {
        val tmp = File(target.parentFile, target.name + ".tmp")
        tmp.writeText(text)
        if (!tmp.renameTo(target)) {
            target.delete()
            if (!tmp.renameTo(target)) throw IOException("Falha ao gravar ${target.name}")
        }
    }

    companion object {
        private const val TAG = "PrismLibrary"
        private const val ORDER_FILE = "order.json"
        fun safeName(id: String): String = id.replace(Regex("[^A-Za-z0-9._-]"), "_")
    }
}
