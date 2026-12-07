package com.example.prismlock

import com.example.prismlock.data.PowerSettings
import com.example.prismlock.data.SaverMode
import com.example.prismlock.wallpaper.FrameGate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PowerSettingsTest {
    @Test
    fun autoFollowsSystemSaverAndThreshold() {
        val s = PowerSettings(saver = SaverMode.AUTO, saverThreshold = 20)
        assertTrue(s.saverActive(systemPowerSave = true, batteryPct = 90, charging = false))
        assertTrue(s.saverActive(false, 20, false))
        assertFalse(s.saverActive(false, 20, true))
        assertFalse(s.saverActive(false, 21, false))
    }

    @Test
    fun offAndAlwaysIgnoreBattery() {
        assertFalse(PowerSettings(saver = SaverMode.OFF).saverActive(true, 1, false))
        assertTrue(PowerSettings(saver = SaverMode.ALWAYS).saverActive(false, 100, true))
    }

    private fun shownPerSecond(fps: Int, sourceFps: Int = 60): Int {
        val gate = FrameGate()
        val interval = PowerSettings(videoFps = fps).minFrameIntervalNs()
        val step = 1_000_000_000L / sourceFps
        return (0 until sourceFps).count { gate.accept(it * step, interval) }
    }

    @Test
    fun frameGateHitsTargetRate() {
        assertEquals(30, shownPerSecond(30))
        assertEquals(24, shownPerSecond(24))
        assertEquals(60, shownPerSecond(0))
        assertEquals(30, shownPerSecond(60, sourceFps = 30))
    }

    @Test
    fun frameGateRestartsOnLoopAndPause() {
        val gate = FrameGate()
        val interval = PowerSettings(videoFps = 30).minFrameIntervalNs()
        assertTrue(gate.accept(5_000_000_000L, interval))
        assertTrue("volta do loop (timestamp menor) passa na hora", gate.accept(0L, interval))
        assertTrue("retomada após pausa longa passa na hora", gate.accept(9_000_000_000L, interval))
    }
}
