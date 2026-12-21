package com.pixel.pokecollect.screens

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import kotlin.test.Ignore
import kotlin.test.Test
import kotlin.test.assertEquals

/** A challenge's name fits its title bar on the 390 dp test phone. */
@OptIn(ExperimentalTestApi::class)
class TitleFitScreenTest : ScreenTest() {

    /**
     * Known since 2026-12-10 ("Perfect …", docs/HANDOFF.md), and wider than that: measured 2026-12-21 at 390 dp, a set's
     * title gets 110 dp when it's the only challenge (four icons share the bar) and 182 dp opened from home, so 156 and
     * 92 of the 165 sets' names are cut short (illustrators: 300 and 136 of 391). Switch this on once the title bar has
     * room for them.
     */
    @Ignore
    @Test
    fun aSetsNameFitsItsTitleBar() = runAppTest(given = { catchBulbasaur(); trackExpedition() }) {
        waitForText(FixtureCatalogue.EXPEDITION_NAME)
        onNodeWithText(FixtureCatalogue.EXPEDITION_NAME).performClick()
        waitForText("Already collecting this set?")
        assertEquals(emptyList(), cutOffTexts())
    }
}
