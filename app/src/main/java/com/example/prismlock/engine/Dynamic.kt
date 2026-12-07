package com.example.prismlock.engine

import com.example.prismlock.data.Env
import com.example.prismlock.model.LayerNode
import com.example.prismlock.model.Project
import com.example.prismlock.model.flatten
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToLong

object Dynamic {
    private val fmtCache = java.util.concurrent.ConcurrentHashMap<String, java.util.Optional<DateTimeFormatter>>()
    private const val MAX_TEXT_CACHE_STAMPS = 3
    private val cacheLock = Any()
    private val textCaches = LinkedHashMap<String, java.util.concurrent.ConcurrentHashMap<String, String>>(8, 0.75f, true)

    private fun textCacheFor(stamp: String): java.util.concurrent.ConcurrentHashMap<String, String> =
        synchronized(cacheLock) {
            textCaches.getOrPut(stamp) { java.util.concurrent.ConcurrentHashMap() }.also {
                while (textCaches.size > MAX_TEXT_CACHE_STAMPS) {
                    val eldest = textCaches.keys.iterator()
                    eldest.next()
                    eldest.remove()
                }
            }
        }

    internal fun cachedFormatter(pattern: String): DateTimeFormatter? =
        fmtCache.computeIfAbsent(pattern) {
            java.util.Optional.ofNullable(runCatching { DateTimeFormatter.ofPattern(pattern, Locale.getDefault()) }.getOrNull())
        }.orElse(null)

    val tags = listOf("{HH}", "{mm}", "{ss}", "{H}", "{hh}", "{a}", "{EEEE}", "{EEEE_UPPER}", "{EEE}", "{d}", "{dd}", "{MMMM}", "{MMM}", "{MM}",
        "{yyyy/MM/dd}", "{yyyy. MM. dd.}", "{bat}", "{charging}", "{temp}", "{cond}", "{city}", "{alarm}", "{steps}", "{dayprog}", "{=bat*2}")

    fun weatherText(code: Int): String = when (code) {
        0 -> "Céu limpo"; 1, 2 -> "Parcialmente nublado"; 3 -> "Nublado"; 45, 48 -> "Neblina"
        in 51..57 -> "Garoa"; in 61..67, in 80..82 -> "Chuva"; in 71..77, 85, 86 -> "Neve"; in 95..99 -> "Tempestade"; else -> "—"
    }

    fun vars(env: Env, now: LocalDateTime, globals: Map<String, String> = emptyMap()): Map<String, Double> {
        val secs = now.toLocalTime().toSecondOfDay()
        val base = HashMap<String, Double>(24 + globals.size)
        base["bat"] = env.battery.toDouble()
        base["charging"] = if (env.charging) 1.0 else 0.0
        base["temp"] = (env.temp ?: 0).toDouble()
        base["steps"] = env.steps.toDouble()
        base["wcode"] = env.weatherCode.toDouble()
        base["isday"] = if (env.isDay) 1.0 else 0.0
        base["hour"] = now.hour.toDouble()
        base["minute"] = now.minute.toDouble()
        base["second"] = now.second.toDouble()
        base["day"] = now.dayOfMonth.toDouble()
        base["month"] = now.monthValue.toDouble()
        base["dow"] = now.dayOfWeek.value.toDouble()
        base["dayprog"] = secs / 864.0
        base["hourprog"] = (now.minute * 60 + now.second) / 36.0
        base["locked"] = if (env.locked) 1.0 else 0.0
        base["wifi"] = env.wifiLevel.toDouble()
        base["wifion"] = if (env.wifiOn) 1.0 else 0.0
        base["online"] = if (env.online) 1.0 else 0.0
        base["pi"] = Math.PI
        globals.forEach { (k, v) ->
            v.toDoubleOrNull()?.let { base[k.lowercase()] = it }
        }
        return base
    }

    fun hasSeconds(node: LayerNode): Boolean =
        KustomFormulaEngine.hasSecondsToken(node.text) ||
            KustomFormulaEngine.hasSecondsToken(node.value) ||
            KustomFormulaEngine.hasSecondsToken(node.visibilityExpr) ||
            KustomFormulaEngine.hasSecondsToken(node.fxColor) ||
            KustomFormulaEngine.hasSecondsToken(node.fxOpacity) ||
            KustomFormulaEngine.hasSecondsToken(node.fxRotation) ||
            KustomFormulaEngine.hasSecondsToken(node.fxScale) ||
            KustomFormulaEngine.hasSecondsToken(node.fxOffsetX) ||
            KustomFormulaEngine.hasSecondsToken(node.fxOffsetY) ||
            KustomFormulaEngine.hasSecondsToken(node.icon)

    fun hasSeconds(project: Project): Boolean =
        project.layers.flatten().any { (n, _) -> !n.hidden && hasSeconds(n) }

    fun eval(
        text: String,
        env: Env,
        now: LocalDateTime,
        globals: Map<String, String> = emptyMap()
    ): String {
        val hasDollar = '$' in text
        val hasBraces = '{' in text
        if (!hasDollar && !hasBraces) return text
        val hasSec = KustomFormulaEngine.hasSecondsToken(text)
        val gHash = globals.hashCode()
        val stamp = if (hasSec) "${now.withNano(0)}|$env|$gHash" else "${now.withSecond(0).withNano(0)}|$env|$gHash"
        val textCache = textCacheFor(stamp)
        textCache[text]?.let { return it }

        var cur = if (hasDollar) KustomFormulaEngine.evalDollarBlocks(text, env, now, globals) else text
        if ('{' !in cur) {
            return cur.also { textCache[text] = it }
        }
        val v by lazy { vars(env, now, globals) }
        val sb = StringBuilder()
        var i = 0
        while (i < cur.length) {
            val c = cur[i]
            if (c == '{') {
                val j = cur.indexOf('}', i + 1)
                if (j < 0) { sb.append(cur, i, cur.length); break }
                sb.append(tag(cur.substring(i + 1, j), env, now, globals) { v })
                i = j + 1
            } else { sb.append(c); i++ }
        }
        return sb.toString().also { textCache[text] = it }
    }

    private fun tag(
        raw: String,
        env: Env,
        now: LocalDateTime,
        globals: Map<String, String> = emptyMap(),
        v: () -> Map<String, Double>
    ): String {
        var t = raw; var case = 0
        if (t.endsWith("_UPPER")) { t = t.removeSuffix("_UPPER"); case = 1 } else if (t.endsWith("_LOWER")) { t = t.removeSuffix("_LOWER"); case = 2 }
        val out = when {
            t.startsWith("=") -> fmtNum(KustomFormulaEngine.evalMath(t.substring(1), v(), env, now, globals) ?: Double.NaN)
            t == "bat" -> env.battery.toString()
            t == "charging" -> if (env.charging) "⚡" else ""
            t == "temp" -> env.temp?.toString() ?: "--"
            t == "city" -> env.city
            t == "cond" -> weatherText(env.weatherCode)
            t == "alarm" -> env.alarm.ifEmpty { "--:--" }
            t == "steps" -> env.steps.toString()
            t == "wifi" -> env.wifiLevel.toString()
            t == "dayprog" -> (v()["dayprog"] ?: 0.0).toInt().toString()
            else -> {
                globals[t.trim().lowercase()]?.let { gVal ->
                    if ('$' in gVal) KustomFormulaEngine.evalDollarBlocks(gVal, env, now, globals) else gVal
                } ?: run {
                    val f = cachedFormatter(t)
                    f?.let { runCatching { it.format(now) }.getOrNull() } ?: "{$raw}"
                }
            }
        }
        return when (case) { 1 -> out.uppercase(); 2 -> out.lowercase(); else -> out }
    }

    private fun fmtNum(d: Double): String = when {
        d.isNaN() -> "?"
        d == floor(d) && abs(d) < 1e12 -> d.roundToLong().toString()
        else -> "%.1f".format(d)
    }

    fun number(
        expr: String,
        env: Env,
        now: LocalDateTime,
        globals: Map<String, String> = emptyMap()
    ): Double {
        if ('$' in expr || '{' in expr || '(' in expr) {
            KustomFormulaEngine.evalNumeric(expr, env, now, globals)?.let { return it }
        }
        val e = expr.trim().removePrefix("{").removeSuffix("}").removePrefix("=")
        globals[e.lowercase()]?.toDoubleOrNull()?.let { return it }
        return KustomFormulaEngine.evalMath(e, vars(env, now, globals), env, now, globals) ?: 0.0
    }
}
