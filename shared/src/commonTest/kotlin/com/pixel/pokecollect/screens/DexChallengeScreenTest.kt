package com.pixel.pokecollect.screens

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.pixel.pokecollect.analytics.AnalyticsEvent
import com.pixel.pokecollect.analytics.MenuChoice
import com.pixel.pokecollect.catalogue.CatalogueVersion
import com.pixel.pokecollect.data.ChallengeKind
import com.pixel.pokecollect.data.ChallengeLevel
import com.pixel.pokecollect.data.ChallengeRepository
import com.pixel.pokecollect.data.CollectionRepository
import com.pixel.pokecollect.ui.withThousands
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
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
        val total = koin.dexTotal()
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
        waitForText("1 / $total")
        onNodeWithText("Dex Challenge").assertExists()
        assertTrue(koin.challenges().observeChallenges().first().any { it.kind == ChallengeKind.Dex })
        assertAccessible("Home")
    }

    @Test
    fun removeFromHomeLandsOnWhatsLeftAndUndoBringsItBack() = runAppTest(given = { catchBulbasaur(); trackExpedition() }) { koin ->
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
        waitForTexts("1", " / ${koin.dexTotal()} caught")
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
    fun removingTheLastChallengeGoesToTheQuestion() = runAppTest(given = { catchBulbasaur() }) { koin ->
        waitForTexts("1", " / ${koin.dexTotal()} caught")
        onNodeWithContentDescription("More").performClick()
        waitForText("Remove from home")
        onNodeWithText("Remove from home").performClick()
        waitForText("What do you want to track?")
        waitForText("Dex Challenge removed from home. Your progress stays.")
    }

    @Test
    fun startFreshAsksAndCancelKeepsEverything() = runAppTest(given = { catchBulbasaur() }) { koin ->
        val total = koin.dexTotal()
        waitForTexts("1", " / $total caught")
        onNodeWithContentDescription("More").performClick()
        waitForText("Start fresh")
        onNodeWithText("Start fresh").performClick()
        waitForText("Start the Dex Challenge fresh?")
        assertAccessible("Start fresh's question")
        onNodeWithText("Cancel").performClick()
        waitForTextGone("Start the Dex Challenge fresh?")
        waitForTexts("1", " / $total caught")
        assertTrue(koin.get<CollectionRepository>().anyCaught())
        // A clear reports itself once it's done: none was started.
        assertTrue(analytics.events.none { it is AnalyticsEvent.ChallengeMenu && it.action == MenuChoice.StartFresh })
    }

    @Test
    fun startFreshClearsTheDexChallengeOnlyAndThenHasNothingToClear() = runAppTest(
        given = {
            catchBulbasaur()
            expedition = trackExpedition()
            challenges().setTicked(expedition, CatalogueVersion(BULBASAUR_NORMAL, "fx1-001", FixtureCatalogue.EXPEDITION, "normal"), true)
        },
    ) { koin ->
        val total = koin.dexTotal()
        waitForText("Dex Challenge")
        onNodeWithText("Dex Challenge").performClick()
        waitForDescription("More")
        onNodeWithContentDescription("More").performClick()
        waitForText("Start fresh")
        onNodeWithText("Start fresh").assertIsEnabled().performClick()
        waitForText("Start the Dex Challenge fresh?")
        // The dialog's confirm button says Start fresh too; the menu has closed.
        onNodeWithText("Start fresh").performClick()
        waitForTexts("0", " / $total caught")
        assertTrue(!koin.get<CollectionRepository>().anyCaught())
        // "Your sets aren't affected."
        assertEquals(setOf(BULBASAUR_NORMAL), koin.challenges().observeTicks(expedition).first())
        // Nothing caught now: Start fresh has nothing to clear.
        onNodeWithContentDescription("More").performClick()
        waitForText("Start fresh")
        onNodeWithText("Start fresh").assertIsNotEnabled()
    }

    /**
     * The Undo after removing a set lands on an empty Dex Challenge, whose "Start your collection" has buttons of its own
     * and no mic button: the Undo stays low, clear of them (found on the iPhone 2026-12-10, fixed in 581d678). The test
     * window has no safe-area insets, which is what pushed the two together on the phone, so this checks the rule: low
     * here, above the mic when there is one (next test).
     */
    @Test
    fun onAnEmptyDexChallengeTheUndoStaysLow() = runAppTest(
        given = { challenges().startDexChallenge(); trackExpedition() },
    ) {
        removeExpeditionFromHome()
        waitForText("Add a card by name")
        val undo = snackbarBounds()
        assertTrue(undo.bottom > PhoneHeight - 48.dp, "The Undo isn't low: $undo")
        for (button in listOf("Add a card by name", "Say your cards")) {
            val bounds = onNodeWithText(button).getBoundsInRoot()
            assertTrue(!undo.overlaps(bounds), "The Undo covers “$button”: $undo over $bounds")
        }
    }

    /** With cards, the Dex Challenge has its mic button at the bottom: the Undo sits above it. */
    @Test
    fun withCardsTheUndoSitsAboveTheMic() = runAppTest(given = { catchBulbasaur(); trackExpedition() }) {
        removeExpeditionFromHome()
        waitForDescription("Say your cards")
        val undo = snackbarBounds()
        val mic = onNodeWithContentDescription("Say your cards").getBoundsInRoot()
        assertTrue(undo.bottom <= mic.top, "The Undo isn't above the mic: $undo, mic $mic")
    }

    private suspend fun ComposeUiTest.removeExpeditionFromHome() {
        waitForText(FixtureCatalogue.EXPEDITION_NAME)
        onNodeWithText(FixtureCatalogue.EXPEDITION_NAME).performClick()
        waitForDescription("More")
        openMenuItem("Remove from home").performClick()
        waitForText(REMOVED)
    }

    /** The whole snackbar: its message and its Undo. */
    private fun ComposeUiTest.snackbarBounds(): DpRect {
        val message = onNodeWithText(REMOVED).getBoundsInRoot()
        val undo = onNodeWithText("Undo").getBoundsInRoot()
        return DpRect(minOf(message.left, undo.left), minOf(message.top, undo.top), maxOf(message.right, undo.right), maxOf(message.bottom, undo.bottom))
    }

    private fun DpRect.overlaps(other: DpRect) = left < other.right && other.left < right && top < other.bottom && other.top < bottom

    private var expedition = 0L

    private companion object {
        const val REMOVED = "${FixtureCatalogue.EXPEDITION_NAME} removed from home. Your progress stays."
        const val BULBASAUR_NORMAL = "fx1-001:normal"
    }
}

internal fun Koin.challenges(): ChallengeRepository = get()

/** Tracks the fixture's main set at the Set level. */
internal suspend fun Koin.trackExpedition(level: ChallengeLevel = ChallengeLevel.Set): Long =
    challenges().addSetChallenge(FixtureCatalogue.EXPEDITION, level)

/** How many cards the Dex Challenge has, as the screens write it ("1,025"): from the dataset, never hardcoded. */
internal suspend fun Koin.dexTotal(): String = get<CollectionRepository>().observeCollection().first().size.withThousands()

/** Catches Bulbasaur, which starts the Dex Challenge. */
internal suspend fun Koin.catchBulbasaur() {
    val collection = get<CollectionRepository>()
    collection.observeCollection().first() // seeds the dataset
    collection.setCaught(1, true)
}

/** From the Dex Challenge's list, with a [question] in the field: Ask opens with it, not asked yet. */
@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.openAskFromTheList(question: String = "how many fire cards do I have") {
    waitForText("Bulbasaur")
    onNode(hasSetTextAction()).performTextInput(question)
    onNodeWithText("Ask").performClick()
}
