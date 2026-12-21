package com.pixel.pokecollect.screens

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import kotlin.test.Test

/**
 * Taps while a screen is still changing, on the test's clock: the races found by hand on the phones (2026-12-05 and
 * 12-09). The screens settle in real time between steps; only the change itself is held.
 */
@OptIn(ExperimentalTestApi::class)
class ScreenChangeTapsTest : ScreenTest() {

    /**
     * A second tap on Back while the screen is leaving used to pop home too, and Navigation 3 crashed on an empty back
     * stack (`7a00b1b`, found in the iOS simulator).
     */
    @Test
    fun aSecondTapOnALeavingBackArrowDoesNothing() = runAppTest {
        waitForText("What do you want to track?")
        onNodeWithText("Dex Challenge").performClick()
        waitForText("Start your collection")
        val back = onNodeWithContentDescription("Back").fetchSemanticsNode().boundsInRoot.center
        mainClock.autoAdvance = false
        onNodeWithContentDescription("Back").performClick()
        mainClock.advanceTimeBy(120) // the Dex Challenge is leaving
        onRoot().performTouchInput { click(back) }
        mainClock.autoAdvance = true
        waitForText("What do you want to track?")
        waitForIdle()
        onNodeWithText("Start your collection").assertDoesNotExist()
    }

    /**
     * A Back that comes while a screen is still settling waits for it, then goes: it used to be thrown away, so the
     * first tap after any screen change was lost on the iPhone (`da18024`). At 400 ms About's slide has all but stopped,
     * but its change runs about a second. (Earlier, the arrow moves out from under a test's click before it lifts, as
     * it would from under a finger, and the press is cancelled.)
     */
    @Test
    fun aBackWhileAScreenSettlesIsKept() = runAppTest {
        waitForText("What do you want to track?")
        mainClock.autoAdvance = false
        // About opens straight from the tap (the Dex Challenge asks its ViewModel first, on another thread).
        onNodeWithContentDescription("About").performClick()
        mainClock.advanceTimeBy(400)
        onNodeWithContentDescription("Back").performClick()
        // Held until the change has settled: About is still the screen.
        onNodeWithText("Appearance").assertExists()
        mainClock.autoAdvance = true
        waitForText("What do you want to track?")
        waitForIdle()
        onNodeWithText("Appearance").assertDoesNotExist()
    }

    /** A double tap on a home card opened its screen twice, so Back led to the same screen (`7a00b1b`). */
    @Test
    fun aDoubleTapOnAHomeCardOpensItOnce() = runAppTest(given = { catchBulbasaur(); trackExpedition() }) {
        waitForText(FixtureCatalogue.EXPEDITION_NAME)
        onNodeWithText(FixtureCatalogue.EXPEDITION_NAME).performTouchInput {
            click()
            click()
        }
        waitForDescription("More")
        // One Back is home: "Track something" is its button.
        onNodeWithContentDescription("Back").performClick()
        waitForText("Track something")
    }
}
