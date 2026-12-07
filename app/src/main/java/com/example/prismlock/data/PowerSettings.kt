package com.example.prismlock.data

import kotlinx.serialization.Serializable

@Serializable
enum class SaverMode { OFF, AUTO, ALWAYS }

/**
 * Preferências de desempenho lidas pelo processo :wallpaper via arquivo IPC.
 * [videoFps] = 0 mantém o FPS original do vídeo.
 */
@Serializable
data class PowerSettings(
    val saver: SaverMode = SaverMode.AUTO,
    val saverThreshold: Int = 20,
    val videoFps: Int = 30
) {
    /** Economia ativa: sempre, ou no automático quando o sistema está em economia ou a bateria baixa sem carregar. */
    fun saverActive(systemPowerSave: Boolean, batteryPct: Int, charging: Boolean): Boolean = when (saver) {
        SaverMode.OFF -> false
        SaverMode.ALWAYS -> true
        SaverMode.AUTO -> systemPowerSave || (!charging && batteryPct in 0..saverThreshold)
    }

    /** Intervalo mínimo entre quadros de vídeo entregues ao wallpaper, em ns; 0 = sem limite. */
    fun minFrameIntervalNs(): Long = if (videoFps <= 0) 0L else 1_000_000_000L / videoFps

    companion object {
        val FPS_OPTIONS = listOf(24, 30, 60, 0)
    }
}
