package com.pixel.pokecollect.designsystem.catcheffects

import kotlin.test.Test
import kotlin.test.assertEquals

class EffectClockTest {
    @Test
    fun atFullSpeedTimeIsRealTime() {
        assertEquals(116f, EffectClock().advance(100f, 16f))
    }

    @Test
    fun slowMotionScalesEachFrame() {
        val clock = EffectClock().apply { speed = 0.25f }
        assertEquals(104f, clock.advance(100f, 16f))
    }
}
