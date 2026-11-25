package com.pixel.pokecollect.designsystem.catcheffects

import androidx.compose.ui.unit.Density
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * When the circle (or a set row's thumbnail) shows the card as caught. No layout runs here, so
 * settling never plays an effect; what's tested is the moment around it.
 */
class CatchEffectPlayerTest {
    private val fire = assertNotNull(catchEffectFor("fire"))

    @Test
    fun aCardTickedFromNothingWaitsForItsEffectToFill() {
        val player = CatchEffectPlayer(ticks = 0).apply { available = fire }
        // Composed with its first tick, before the effect has started: still empty.
        assertFalse(player.circleFilled(caught = true))
        settle(player, ticks = 1)
        assertTrue(player.circleFilled(caught = true))
    }

    @Test
    fun aSecondVersionKeepsTheThumbnailFilled() {
        val player = CatchEffectPlayer(ticks = 1).apply { available = fire }
        // Composed with ticks = 2: the effect will play, but the card was already caught.
        assertTrue(player.circleFilled(caught = true))
    }

    @Test
    fun aRowThatAppearsTickedIsFilled() {
        assertTrue(CatchEffectPlayer(ticks = 3).apply { available = fire }.circleFilled(caught = true))
    }

    @Test
    fun withoutAnEffectATickFillsAtOnce() {
        // Effects off, or a Trainer: nothing to wait for.
        assertTrue(CatchEffectPlayer(ticks = 0).apply { available = null }.circleFilled(caught = true))
    }

    @Test
    fun untickingEverythingThenTickingAgainWaitsAgain() {
        val player = CatchEffectPlayer(ticks = 1).apply { available = fire }
        settle(player, ticks = 0)
        assertFalse(player.circleFilled(caught = false))
        assertFalse(player.circleFilled(caught = true))
    }

    @Test
    fun aDexRowIsAnyTickAtAll() {
        // The Dex row's player is the same one, with 0 or 1.
        val player = CatchEffectPlayer(ticks = 0).apply { available = fire }
        assertFalse(player.circleFilled(caught = true))
        settle(player, ticks = 1)
        assertTrue(player.circleFilled(caught = true))
        settle(player, ticks = 0)
        assertFalse(player.circleFilled(caught = false))
    }

    /** Runs [CatchEffectPlayer.settle], which returns at once here: with no layout there's no card to play on. */
    private fun settle(player: CatchEffectPlayer, ticks: Int) {
        var returned = false
        suspend { player.settle(ticks, fire, Density(1f)) }
            .startCoroutine(Continuation(EmptyCoroutineContext) { it.getOrThrow(); returned = true })
        assertTrue(returned, "settle suspended")
    }
}
