package com.example.prismlock.wallpaper

/**
 * Decide se um quadro do decodificador vira quadro do wallpaper, limitando a taxa pelo
 * timestamp de apresentação. Os prazos avançam em passos fixos de intervalo (não a partir
 * do último quadro aceito), então a média converge para o alvo mesmo quando ele não divide
 * a taxa do vídeo (60→24 fps).
 */
class FrameGate {
    private var nextDueNs = Long.MIN_VALUE

    fun accept(timestampNs: Long, minIntervalNs: Long): Boolean {
        if (minIntervalNs <= 0L) return true
        val tolerance = minOf(JITTER_NS, minIntervalNs / 4)
        val restart = nextDueNs == Long.MIN_VALUE ||
            timestampNs < nextDueNs - minIntervalNs ||
            timestampNs > nextDueNs + minIntervalNs
        if (restart) {
            nextDueNs = timestampNs + minIntervalNs
            return true
        }
        if (timestampNs < nextDueNs - tolerance) return false
        nextDueNs += minIntervalNs
        return true
    }

    fun reset() {
        nextDueNs = Long.MIN_VALUE
    }

    private companion object {
        const val JITTER_NS = 2_000_000L
    }
}
