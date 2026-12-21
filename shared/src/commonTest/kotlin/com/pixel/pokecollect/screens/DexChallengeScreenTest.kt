package com.pixel.pokecollect.screens

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pixel.pokecollect.analytics.AnalyticsEvent
import com.pixel.pokecollect.analytics.MenuChoice
import com.pixel.pokecollect.data.ChallengeKind
import com.pixel.pokecollect.data.ChallengeLevel
import com.pixel.pokecollect.data.ChallengeRepository
import com.pixel.pokecollect.data.CollectionRepository
import kotlinx.coroutines.flow.first
import org.koin.core.Koin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The Dex Challenge's flows from docs/HANDOFF.md ("Compose UI tests for the new flows", open since 2026-12-10): a look
 * and Back, the first card and Back to home, Remove from home with its Undo, Start fresh.
 */
@OptIn(ExperimentalTestApi::class)
class DexChallengeScreenTest : ScreenTest() {

    @Test
    fun aLookAtTheDexChallengeGoesBackToTheQuestion() = runAppTest { koin ->
        waitForText("What do you want to track?")
        assertAccessible("The first question")
        onNodeWithText("Dex Challenge").performClick()
        waitForText("Start your collection")
        assertAccessible("A look at the Dex Challenge")
        // Only a look: it isn't tracked, so it has no menu.
        onNodeWithContentDescription("More").assertDoesNotExist()
        onNodeWithContentDescription("Back").performClick()
        waitForText("What do you want to track?")
        assertEquals(emptyList(), koin.challenges().observeChallenges().first())
    }

    @Test
    fun aLookFromTrackSomethingGoesBackThere() = runAppTest(given = { trackExpedition() }) {
        // One challenge: the app opens on it, with "Track something" in its title bar.
        waitForText(FixtureCatalogue.EXPEDITION_NAME)
        onNodeWithContentDescription("Track something").performClick()
        waitForText("A set")
        assertAccessible("Track something")
        onNodeWithText("Dex Challenge").performClick()
        waitForText("Start your collection")
        onNodeWithContentDescription("Back").performClick()
        waitForText("A set")
        onNodeWithText("Track something").assertExists()
    }

    @Test
    fun theFirstCardStartsItAndBackGoesToHome() = runAppTest { koin ->
        waitForText("What do you want to track?")
        onNodeWithText("Dex Challenge").performClick()
        waitForText("Add a card by name")
        onNodeWithText("Add a card by name").performClick()
        waitForText("Bulbasaur")
        onNodeWithContentDescription("More").assertDoesNotExist()
        onNodeWithText("Bulbasaur").performClick()
        // Started with its first card: it has a menu now, and Back goes to home, which shows it.
        waitForDescription("More")
        assertAccessible("The Dex Challenge's list")
        onNodeWithContentDescription("Back").performClick()
        waitForText("1 / 1,025")
        onNodeWithText("Dex Challenge").assertExists()
        assertTrue(koin.challenges().observeChallenges().first().any { it.kind == ChallengeKind.Dex })
        assertAccessible("Home")
    }

    @Test
    fun removeFromHomeLandsOnWhatsLeftAndUndoBringsItBack() = runAppTest(given = { catchBulbasaur(); trackExpedition() }) {
        // Two challenges: the app opens on home.
        waitForText(FixtureCatalogue.EXPEDITION_NAME)
        waitForText("Dex Challenge")
        onNodeWithText(FixtureCatalogue.EXPEDITION_NAME).performClick()
        waitForDescription("More")
        onNodeWithContentDescription("More").performClick()
        waitForText("Remove from home")
        onNodeWithText("Remove from home").performClick()
        // One left: it's the screen now, as at launch, with the Undo.
        waitForText("${FixtureCatalogue.EXPEDITION_NAME} removed from home. Your progress stays.")
        waitForTexts("1", " / 1,025 caught")
        onNodeWithText(FixtureCatalogue.EXPEDITION_NAME).assertDoesNotExist()
        assertAccessible("The Dex Challenge after Remove from home, with the Undo")
        onNodeWithText("Undo").performClick()
        waitForText(FixtureCatalogue.EXPEDITION_NAME)
        waitForText("Track something")
        assertEquals(
            listOf(MenuChoice.RemoveFromHome, MenuChoice.Undo),
            analytics.events.filterIsInstance<AnalyticsEvent.ChallengeMenu>().map { it.action },
        )
    }

    @Test
    fun removingTheLastChallengeGoesToTheQuestion() = runAppTest(given = { catchBulbasaur() }) {
        waitForTexts("1", " / 1,025 caught")
        onNodeWithContentDescription("More").performClick()
        waitForText("Remove from home")
        onNodeWithText("Remove from home").performClick()
        waitForText("What do you want to track?")
        waitForText("Dex Challenge removed from home. Your progress stays.")
    }

    @Test
    fun startFreshAsksAndCancelKeepsEverything() = runAppTest(given = { catchBulbasaur() }) { koin ->
        waitForTexts("1", " / 1,025 caught")
        onNodeWithContentDescription("More").performClick()
        waitForText("Start fresh")
        onNodeWithText("Start fresh").performClick()
        waitForText("Start the Dex Challenge fresh?")
        assertAccessible("Start fresh's question")
        onNodeWithText("Cancel").performClick()
        waitForTextGone("Start the Dex Challenge fresh?")
        waitForTexts("1", " / 1,025 caught")
        assertTrue(koin.get<CollectionRepository>().anyCaught())
    }

    @Test
    fun startFreshClearsTheDexChallengeOnlyAndThenHasNothingToClear() = runAppTest(
        given = { catchBulbasaur(); trackExpedition() },
    ) { koin ->
        waitForText("Dex Challenge")
        onNodeWithText("Dex Challenge").performClick()
        waitForDescription("More")
        onNodeWithContentDescription("More").performClick()
        waitForText("Start fresh")
        onNodeWithText("Start fresh").assertIsEnabled().performClick()
        waitForText("Start the Dex Challenge fresh?")
        // The dialog's confirm button says Start fresh too; the menu has closed.
        onNodeWithText("Start fresh").performClick()
        waitForTexts("0", " / 1,025 caught")
        assertTrue(!koin.get<CollectionRepository>().anyCaught())
        // Nothing caught now: Start fresh has nothing to clear.
        onNodeWithContentDescription("More").performClick()
        waitForText("Start fresh")
        onNodeWithText("Start fresh").assertIsNotEnabled()
    }

    /**
     * The Undo after removing a set lands on an empty Dex Challenge, whose "Start your collection" has buttons of its
     * own: the Undo has to sit low, clear of "Add a card by name" (found on the iPhone 2026-12-10, fixed in 581d678).
     */
    @Test
    fun theUndoStaysClearOfAddACardByName() = runAppTest(
        given = { challenges().startDexChallenge(); trackExpedition() },
    ) {
        waitForText(FixtureCatalogue.EXPEDITION_NAME)
        onNodeWithText(FixtureCatalogue.EXPEDITION_NAME).performClick()
        waitForDescription("More")
        onNodeWithContentDescription("More").performClick()
        waitForText("Remove from home")
        onNodeWithText("Remove from home").performClick()
        val undo = "${FixtureCatalogue.EXPEDITION_NAME} removed from home. Your progress stays."
        waitForText(undo)
        waitForText("Add a card by name")
        val snackbar = onNodeWithText(undo).getBoundsInRoot()
        for (button in listOf("Add a card by name", "Say your cards")) {
            val bounds = onNodeWithText(button).getBoundsInRoot()
            val overlaps = snackbar.left < bounds.right && bounds.left < snackbar.right &&
                snackbar.top < bounds.bottom && bounds.top < snackbar.bottom
            assertTrue(!overlaps, "The Undo covers “$button”: $snackbar over $bounds")
        }
    }
}

internal fun Koin.challenges(): ChallengeRepository = get()

/** Tracks the fixture's main set at the Set level. */
internal suspend fun Koin.trackExpedition(level: ChallengeLevel = ChallengeLevel.Set): Long =
    challenges().addSetChallenge(FixtureCatalogue.EXPEDITION, level)

/** Catches Bulbasaur, which starts the Dex Challenge. */
internal suspend fun Koin.catchBulbasaur() {
    val collection = get<CollectionRepository>()
    collection.observeCollection().first() // seeds the dataset
    collection.setCaught(1, true)
}
