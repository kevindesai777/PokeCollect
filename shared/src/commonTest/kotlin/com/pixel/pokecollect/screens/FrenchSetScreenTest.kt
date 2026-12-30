package com.pixel.pokecollect.screens

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.pixel.pokecollect.catalogue.CardLanguage
import com.pixel.pokecollect.catalogue.CatalogueSource
import com.pixel.pokecollect.data.ChallengeLevel
import com.pixel.pokecollect.data.ChallengeRepository
import com.pixel.pokecollect.settings.SettingsRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.koin.core.Koin
import kotlin.test.Test
import kotlin.test.assertEquals

/** A set in French, from the picker to home, in a build with the French names. */
@OptIn(ExperimentalTestApi::class)
class FrenchSetScreenTest : ScreenTest() {

    override val catalogue: CatalogueSource = FrenchFixtureCatalogue

    @Test
    fun aFrenchSetIsPickedPreviewedAndTracked() = runAppTest { koin ->
        waitForText("A set")
        onNodeWithText("A set").performClick()
        waitForText("English cards")
        waitForText("Vintage Fixtures")
        onNodeWithText("English cards").performClick()
        waitForText("French cards")
        onNodeWithText("French cards").performClick()
        // Only the era with a set printed in French is left.
        waitForTextGone("Vintage Fixtures")
        onNodeWithText("Modern Fixtures").performClick()
        waitForText(FrenchFixtureCatalogue.EXPEDITION_NAME)
        onAllNodesWithText("Fixture Promos").assertCountEquals(0)
        onNodeWithText(FrenchFixtureCatalogue.EXPEDITION_NAME).performClick()
        waitForText("How do you want to collect it?")
        waitForText("French cards")
        onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Start tracking"))
        onNodeWithText("Start tracking").performClick()

        waitForText("Bulbizarre")
        onAllNodesWithText("Bulbasaur").assertCountEquals(0)
        waitForText(" / 15 · Set · French")
        assertEquals(CardLanguage.French, runBlocking { koin.get<ChallengeRepository>().observeChallenges().first() }.single().language)
        assertEquals(CardLanguage.French, koin.get<SettingsRepository>().setLanguage.value, "the next visit to the picker lists French")
    }

    @Test
    fun anEnglishNameFindsAFrenchCard() = runAppTest(given = { track(CardLanguage.French) }) {
        waitForText("Salamèche")
        onNodeWithText("Name or number").performTextInput("charmander")
        waitForTextGone("Bulbizarre")
        waitForText("Salamèche")
    }

    @Test
    fun theSameSetInBothLanguagesIsTwoCardsOnHome() = runAppTest(
        given = {
            track(CardLanguage.English)
            track(CardLanguage.French)
        },
    ) {
        waitForText(FixtureCatalogue.EXPEDITION_NAME)
        waitForText("Set · FXE")
        waitForText(FrenchFixtureCatalogue.EXPEDITION_NAME)
        waitForText("Set · FXE · French")
    }

    @Test
    fun levelAndSwitchesOpenTheFrenchSetsOwn() = runAppTest(given = { track(CardLanguage.French) }) {
        waitForText("Bulbizarre")
        onNodeWithContentDescription("More").performClick()
        waitForText("Level and switches")
        onNodeWithText("Level and switches").performClick()
        waitForText("How do you want to collect it?")
        waitForText("French cards")
        onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Save"))
        onNodeWithText("Save").assertExists()
    }

    private suspend fun Koin.track(language: CardLanguage) {
        get<ChallengeRepository>().addSetChallenge(FixtureCatalogue.EXPEDITION, ChallengeLevel.Set, language = language)
    }
}

/** A build without another language's names looks as it always has: no choice of language anywhere. */
@OptIn(ExperimentalTestApi::class)
class EnglishOnlyScreenTest : ScreenTest() {
    @Test
    fun thePickerOffersNoLanguages() = runAppTest {
        waitForText("A set")
        onNodeWithText("A set").performClick()
        waitForText("Modern Fixtures")
        onAllNodesWithText("English cards").assertCountEquals(0)
    }
}
