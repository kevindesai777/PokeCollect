package com.pixel.pokecollect.screenshots

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pixel.pokecollect.data.ChallengeLevel
import com.pixel.pokecollect.screens.BlankPictures
import com.pixel.pokecollect.screens.FixtureCatalogue
import com.pixel.pokecollect.screens.ScreenTest
import com.pixel.pokecollect.screens.challenges
import com.pixel.pokecollect.screens.waitForText
import com.pixel.pokecollect.settings.Appearance
import kotlin.test.Test

/** A set TCGdex has no picture of, and one of its cards (see [AppScreenshotTest] for the pictures). No card art: every card is a placeholder. */
@OptIn(ExperimentalTestApi::class)
class MissingPictureScreenshotTest : ScreenTest() {
    override fun cardImages() = BlankPictures { true }.cardImages(analytics)

    @Test
    fun aSetWithoutPictures() = shoot("set-no-pictures") {
        waitForText("No pictures of these cards yet. They'll show up here once there are some.")
    }

    @Test
    fun aCardWithoutAPicture() = shoot("card-page-no-picture") {
        waitForText("Chikorita")
        onNodeWithText("Chikorita", useUnmergedTree = true).performClick()
        waitForText("No picture of this card yet.\nIt'll show up here once there is one.")
    }

    private fun shoot(name: String, goTo: ComposeUiTest.() -> Unit) {
        for (appearance in listOf(Appearance.Light, Appearance.Dark)) {
            runAppTest(
                appearance = appearance,
                given = { challenges().addSetChallenge(FixtureCatalogue.MCDONALDS, ChallengeLevel.Set) },
            ) {
                goTo()
                screenshot("$name-${appearance.name.lowercase()}")
                if (appearance == Appearance.Light) screenReaderGolden(name)
            }
        }
    }
}
