package com.example.prismlock

import com.example.prismlock.data.Env
import com.example.prismlock.engine.Dynamic
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime

/** As tags {=conta} agora passam pelo mesmo avaliador do ƒx; a sintaxe antiga continua valendo. */
class DynamicMathParityTest {
    private val now = LocalDateTime.of(2026, 11, 17, 18, 45, 30)
    private val env = Env(battery = 60, charging = true, temp = 24, wifiLevel = 80)

    private fun eval(s: String) = Dynamic.eval(s, env, now, mapOf("meta" to "10"))

    @Test
    fun legacyMathTagsKeepTheirResults() {
        assertEquals("120", eval("{=bat*2}"))
        assertEquals("8", eval("{=2^3}"))
        assertEquals("50", eval("{=min(bat, 50)}"))
        assertEquals("100", eval("{=clamp(bat*2, 0, 100)}"))
        assertEquals("1", eval("{=bat > 50 && charging}"))
        assertEquals("7", eval("{=bat > 50 ? 7 : 3}"))
        assertEquals("19", eval("{=hour + 1}"))
        assertEquals("70", eval("{=meta * 7}"))
        assertEquals("?", eval("{=naoexiste + 1}"))
    }
}
