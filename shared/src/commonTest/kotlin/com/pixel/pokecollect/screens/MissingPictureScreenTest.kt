package com.pixel.pokecollect.screens

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import com.pixel.pokecollect.data.ChallengeLevel
import com.pixel.pokecollect.images.ImageFailure
import org.koin.core.Koin
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * What the screens say about cards TCGdex has no picture of (Kevin, 2026-12-30): a line on the card's page, and one over a
 * set or a section where no card has one. Never "soon", and never for a server that's down.
 */
@OptIn(ExperimentalTestApi::class)
class MissingPictureScreenTest : ScreenTest() {

    /** Which addresses have no picture: by default, all of McDonald's, the gallery and the expedition's 001. */
    private var without: (String) -> Boolean = { "/fxm/" in it || "/FG" in it || "/fx1/001/" in it }
    private val pictures = BlankPictures { without(it) }

    override fun cardImages() = pictures.cardImages(analytics)

    @Test
    fun aCardsPageSaysItHasNoPicture() = runAppTest(given = { trackExpedition(ChallengeLevel.Master) }) {
        openCard("Bulbasaur")
        waitForText(CARD_LINE)
        assertAccessible("a card without a picture")
    }

    @Test
    fun aCardWithAPictureSaysNothing() = runAppTest(given = { trackExpedition(ChallengeLevel.Master) }) {
        openCard("Ivysaur")
        assertNone(CARD_LINE)
    }

    /** Only the large picture is there (Rocket's Mission): the page shows it, so there's nothing to say. */
    @Test
    fun aCardWithOnlyItsLargePictureSaysNothing() {
        without = { "/fx1/001/low" in it }
        runAppTest(given = { trackExpedition(ChallengeLevel.Master) }) {
            openCard("Bulbasaur")
            assertNone(CARD_LINE)
        }
    }

    @Test
    fun aSetWithoutPicturesSaysSoOnceAboveItsCards() = runAppTest(given = { trackMcDonalds() }) {
        waitForText(SET_LINE)
        assertEquals(1, onAllNodesWithText(SET_LINE).fetchSemanticsNodes().size)
        assertAccessible("a set without pictures")
        onNodeWithContentDescription("Show as a binder page").performClick()
        waitForText(SET_LINE)
        // Not over what a search finds, even two cards: a search is for finding a card.
        onNode(hasSetTextAction()).performTextInput("c")
        waitForTextGone("0%") // the progress goes while searching
        assertNone(SET_LINE)
    }

    /** A subset without pictures says so under its own label, and the set around it, whose cards have some, doesn't. */
    @Test
    fun aSubsetWithoutPicturesSaysSoUnderItsLabel() = runAppTest(screen = TallPhone, given = { trackExpedition() }) {
        waitForText("Gallery · 3")
        waitForText(SET_LINE)
        val lines = screenTexts()
        assertEquals("Gallery · 3", lines[lines.indexOf(SET_LINE) - 1])
        assertEquals(1, lines.count { it == SET_LINE })
    }

    /** One card with a picture among them, and the line would be wrong. */
    @Test
    fun aSetWithOnePictureSaysNothing() {
        without = { "/fxm/" in it && "/fxm/3/" !in it }
        runAppTest(given = { trackMcDonalds() }) {
            waitForText("Totodile")
            assertNone(SET_LINE)
        }
    }

    @Test
    fun aServerThatsDownIsntAMissingPicture() {
        pictures.failure = ImageFailure.ServerError
        runAppTest(given = { trackMcDonalds() }) {
            waitForText("The image server is down")
            assertNone(SET_LINE)
            openCard("Chikorita")
            assertNone(CARD_LINE)
        }
    }

    private fun ComposeUiTest.openCard(name: String) {
        waitForText(name)
        onNodeWithText(name, useUnmergedTree = true).performClick()
        waitForText("Illustrated by Ada Fixture")
    }

    private fun ComposeUiTest.assertNone(text: String) {
        waitForIdle()
        assertEquals(emptyList(), screenTexts().filter { it == text })
    }

    private suspend fun Koin.trackMcDonalds() = challenges().addSetChallenge(FixtureCatalogue.MCDONALDS, ChallengeLevel.Set)

    private companion object {
        /** Tall enough to show the whole expedition, its gallery at the end. */
        val TallPhone = Phone.copy(name = "tall", height = 2600.dp)
        const val CARD_LINE = "No picture of this card yet.\nIt'll show up here once there is one."
        const val SET_LINE = "No pictures of these cards yet. They'll show up here once there are some."
    }
}
