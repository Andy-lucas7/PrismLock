package com.example.prismlock

import com.example.prismlock.engine.SignalBars
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SignalBarsTest {
    @Test
    fun litCountMapsLevelToBars() {
        assertEquals(0, SignalBars.litCount(0f, 5))
        assertEquals(1, SignalBars.litCount(0.01f, 5))
        assertEquals(1, SignalBars.litCount(0.2f, 5))
        assertEquals(3, SignalBars.litCount(0.55f, 5))
        assertEquals(5, SignalBars.litCount(1f, 5))
        assertEquals(5, SignalBars.litCount(1.7f, 5))
        assertEquals(0, SignalBars.litCount(Float.NaN, 5))
    }

    @Test
    fun wideLayoutGrowsLeftToRightInsideBounds() {
        val r = SignalBars.rects(100f, 60f, 5)
        assertEquals(5, r.size)
        for (i in 1 until r.size) {
            assertTrue(r[i][0] > r[i - 1][2])
            assertTrue(r[i][1] < r[i - 1][1])
        }
        r.forEach { assertTrue(it[0] >= 0f && it[2] <= 100.001f && it[1] >= -0.001f && it[3] <= 60f) }
    }

    @Test
    fun tallLayoutStacksWideningLinesBottomUp() {
        val r = SignalBars.rects(40f, 100f, 4)
        for (i in 1 until r.size) {
            assertTrue(r[i][3] < r[i - 1][1] + 0.001f)
            assertTrue(r[i][2] - r[i][0] > r[i - 1][2] - r[i - 1][0])
        }
    }

    @Test
    fun segmentsAreClamped() {
        assertEquals(SignalBars.MAX_SEGMENTS, SignalBars.rects(100f, 50f, 40).size)
        assertEquals(SignalBars.MIN_SEGMENTS, SignalBars.rects(100f, 50f, 0).size)
    }
}
