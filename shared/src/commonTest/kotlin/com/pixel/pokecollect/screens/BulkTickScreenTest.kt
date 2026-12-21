package com.pixel.pokecollect.screens

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isOff
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.pixel.pokecollect.analytics.AnalyticsEvent
import com.pixel.pokecollect.data.ChallengeLevel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.koin.core.Koin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Tick in bulk (Kevin, 2026-12-21; unreleased) through its screens: the card on a new set, the rows, the write, the
 * note and the Undo, and two of the reviewers' findings (`f385e0c`): a double tap on the card's × reported twice, and
 * a full set could still be ticked in bulk. (That a bulk tick plays no catch effects is BulkTickFlowTest's.)
 */
@OptIn(ExperimentalTestApi::class)
class BulkTickScreenTest : ScreenTest() {

    private var challengeId = 0L

    private suspend fun Koin.trackIt(level: ChallengeLevel = ChallengeLevel.Set) {
        challengeId = trackExpedition(level)
    }

    private suspend fun Koin.ticks(): Int = challenges().observeTicks(challengeId).first().size

    @Test
    fun theCardOpensItAndUndoTakesTheTicksBack() = runAppTest(given = { trackIt() }) { koin ->
        waitForText("Already collecting this set?")
        assertAccessible("A new set's screen, with the card")
        onNodeWithText("Tick in bulk").performClick()
        waitForText("What do you already have?")
        assertAccessible("Tick in bulk")
        onNodeWithText("Choose what you have").assertIsNotEnabled()
        onNodeWithText("Commons").performClick()
        // Five commons: four Pokémon and a Trainer.
        onNodeWithText("Tick 5 cards").assertIsEnabled().performClick()
        waitForText("Untick any you don't have")
        waitForText("Ticked 5 cards")
        assertEquals(5, koin.ticks())
        assertEquals(1, analytics.events.count { it is AnalyticsEvent.BulkTicked })
        // A bulk tick reports no catches.
        assertEquals(0, analytics.events.count { it is AnalyticsEvent.CardsCaught })
        assertAccessible("The set after a bulk tick, with the note and the Undo")

        onNodeWithText("Undo").performClick()
        // Reported once the ticks are gone.
        waitUntil("the Undo reported", 10_000) { analytics.events.any { it is AnalyticsEvent.BulkTickUndone } }
        assertEquals(0, runBlocking { koin.ticks() })
        assertEquals(1, analytics.events.count { it is AnalyticsEvent.BulkTickUndone })
    }

    @Test
    fun aDoubleTapOnTheCardsCloseReportsOnceAndTheCardStaysClosed() = runAppTest(given = { trackIt() }) {
        waitForText("Already collecting this set?")
        // Two taps with no frame between them: the second finds the card still on screen. (Two clicks sent as touches
        // let Compose recompose in between, and the second lands elsewhere.)
        val close = onNodeWithContentDescription("Close Tick in bulk").fetchSemanticsNode().config[SemanticsActions.OnClick]
        runOnIdle {
            close.action?.invoke()
            close.action?.invoke()
        }
        waitForTextGone("Already collecting this set?")
        assertEquals(1, analytics.events.count { it is AnalyticsEvent.BulkTickClosed })
        // Away and back: still closed.
        onNodeWithContentDescription("About").performClick()
        waitForText("Appearance")
        onNodeWithContentDescription("Back").performClick()
        waitForText(FixtureCatalogue.EXPEDITION_NAME)
        waitForIdle()
        onNodeWithText("Already collecting this set?").assertDoesNotExist()
        // The menu still has it.
        openMenuItem("Tick in bulk").assertIsEnabled()
    }

    @Test
    fun tickingEverythingCompletesTheSetOnceAndLeavesNothingToTickInBulk() = runAppTest(given = { trackIt() }) {
        waitForText(FixtureCatalogue.EXPEDITION_NAME)
        openMenuItem("Tick in bulk").performClick()
        waitForText("What do you already have?")
        chooseEveryRow()
        // The main set's 12 cards and its gallery's 3.
        onNodeWithText("Tick 15 cards").performClick()
        waitForText("Untick any you don't have")
        val completed = analytics.events.filterIsInstance<AnalyticsEvent.ChallengeCompleted>()
        assertEquals(1, completed.size, "${analytics.events}")
        assertTrue(completed.single().bulk)
        assertEquals(1, analytics.events.count { it is AnalyticsEvent.BulkTicked })
        val order = analytics.events.map { it::class }
        assertTrue(order.indexOf(AnalyticsEvent.BulkTicked::class) < order.indexOf(AnalyticsEvent.ChallengeCompleted::class))
        assertEquals(0, analytics.events.count { it is AnalyticsEvent.CardsCaught })
        openMenuItem("Tick in bulk").assertIsNotEnabled()
    }

    @Test
    fun rowsTickedAlreadyCantBeChosenAgain() = runAppTest(given = { trackIt(ChallengeLevel.Master) }) {
        waitForText(FixtureCatalogue.EXPEDITION_NAME)
        openMenuItem("Tick in bulk").performClick()
        waitForText("What do you already have?")
        onNodeWithText("Commons").performClick()
        onNodeWithText("Tick 5 versions").performClick()
        waitForText("Untick any you don't have")
        openMenuItem("Tick in bulk").performClick()
        waitForText("What do you already have?")
        waitForText("5 cards · all ticked")
        onNode(isToggleable() and hasText("Commons")).assertIsNotEnabled()
        onNode(isToggleable() and hasText("Uncommons")).assertIsEnabled()
        assertAccessible("Tick in bulk at Master, with a row done")
    }
}

/** Opens the title bar's ⋯ menu and finds [item] in it. */
@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.openMenuItem(item: String) = run {
    onNodeWithContentDescription("More").performClick()
    val inMenu = hasText(item) and hasAnyAncestor(isPopup())
    waitUntil("“$item” in the menu", 5_000) { onAllNodes(inMenu).fetchSemanticsNodes().isNotEmpty() }
    onNode(inMenu)
}

/** Ticks every row on the bulk tick screen that can still be chosen. */
@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.chooseEveryRow() {
    val choosable: SemanticsMatcher = isToggleable() and isEnabled() and isOff()
    while (onAllNodes(choosable).fetchSemanticsNodes().isNotEmpty()) {
        onAllNodes(choosable)[0].performScrollTo().performClick()
        waitForIdle()
    }
}
