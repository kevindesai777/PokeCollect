package com.pixel.pokecollect.designsystem.motion

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * When shared parts are matched between screens. Matched during a Slide, a challenge just started
 * jumped its title and progress from home's new card (Pixel 8, 2026-12-10).
 */
class MatchesDuringTest {
    @Test
    fun nothingIsMatchedDuringASlide() {
        assertFalse(matchesDuring(changing = true, travels = false))
    }

    @Test
    fun aLiftMatches() {
        assertTrue(matchesDuring(changing = true, travels = true))
    }

    @Test
    fun anIdleScreenKeepsItsPartsSoALiftCanStartFromIt() {
        assertTrue(matchesDuring(changing = false, travels = false))
        assertTrue(matchesDuring(changing = false, travels = true))
    }
}
