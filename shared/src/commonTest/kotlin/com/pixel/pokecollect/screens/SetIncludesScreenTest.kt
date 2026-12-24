package com.pixel.pokecollect.screens

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pixel.pokecollect.analytics.AnalyticsEvent
import com.pixel.pokecollect.data.ChallengeLevel
import kotlin.test.Test
import kotlin.test.assertEquals

/** "Set includes" on the level step reports that it was opened (Kevin, 2026-12-24), once a visit to the step. */
@OptIn(ExperimentalTestApi::class)
class SetIncludesScreenTest : ScreenTest() {

    private fun opened() = analytics.events.filterIsInstance<AnalyticsEvent.SetIncludesOpened>()

    @Test
    fun openingItIsReportedOnceHoweverOftenItsOpened() = runAppTest {
        waitForText("A set")
        onNodeWithText("A set").performClick()
        waitForText("Modern Fixtures")
        onNodeWithText("Modern Fixtures").performClick()
        waitForText(FixtureCatalogue.EXPEDITION_NAME)
        onNodeWithText(FixtureCatalogue.EXPEDITION_NAME).performClick()
        waitForText("Set includes")
        waitForIdle()
        assertEquals(emptyList(), opened(), "seeing it closed isn't opening it")

        repeat(3) { // open, closed, open again
            onNodeWithText("Set includes").performClick()
            waitForIdle()
        }
        assertEquals(1, opened().size)
        assertEquals(ChallengeLevel.Set to false, opened().single().let { it.level to it.tracked })
    }
}
