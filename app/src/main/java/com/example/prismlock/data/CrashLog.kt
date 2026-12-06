package com.example.prismlock.data

import android.content.Context
import android.os.Build
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter

/**
 * Guarda a última falha fatal do processo da interface em `filesDir/last_crash.txt` e repassa ao handler
 * original (o sistema ainda encerra o app normalmente). Na próxima abertura a interface mostra o texto
 * para o usuário copiar; sem adb, é o único jeito de ver o erro de um build instalado no celular.
 */
object CrashLog {
    private const val FILE = "last_crash.txt"
    @Volatile private var installed = false

    fun install(ctx: Context) {
        if (installed) return
        installed = true
        val appCtx = ctx.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching { File(appCtx.filesDir, FILE).writeText(format(appCtx, thread, error)) }
            previous?.uncaughtException(thread, error)
        }
    }

    fun read(ctx: Context): String? = File(ctx.applicationContext.filesDir, FILE).takeIf { it.isFile }?.readText()

    fun clear(ctx: Context) {
        File(ctx.applicationContext.filesDir, FILE).delete()
    }

    private fun format(ctx: Context, thread: Thread, error: Throwable): String {
        val sw = StringWriter()
        error.printStackTrace(PrintWriter(sw))
        val version = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull()
        return buildString {
            append("PrismLock ").append(version).append(" · Android ").append(Build.VERSION.RELEASE)
            append(" (SDK ").append(Build.VERSION.SDK_INT).append(") · ").append(Build.MANUFACTURER).append(' ').append(Build.MODEL).append('\n')
            append("Thread: ").append(thread.name).append('\n')
            append(sw.toString().take(12_000))
        }
    }
}
