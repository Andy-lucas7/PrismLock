package com.example.prismlock

import com.example.prismlock.model.MotionScene
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MotionCoverScaleTest {
    private val scene = MotionScene(enabled = true)

    @Test
    fun restIsExactlyUnscaled() {
        assertEquals(1f, scene.coverScale(0f, 0f, 1080, 2400), 0f)
    }

    @Test
    fun scaleGrowsContinuouslyWithShift() {
        val small = scene.coverScale(2f, 0f, 1080, 2400)
        val big = scene.coverScale(40f, 0f, 1080, 2400)
        assertTrue(small > 1f && small < 1.01f)
        assertTrue(big > small)
    }

    @Test
    fun shiftedBackgroundStillCoversScreen() {
        val w = 1080
        val h = 2400
        for (dx in listOf(-48f, -12f, 7f, 48f)) {
            for (dy in listOf(-48f, 0f, 30f)) {
                val s = scene.coverScale(dx, dy, w, h)
                val halfW = w * 0.5f * s
                val halfH = h * 0.5f * s
                assertTrue(halfW - kotlin.math.abs(dx) >= w * 0.5f)
                assertTrue(halfH - kotlin.math.abs(dy) >= h * 0.5f)
            }
        }
    }
}
