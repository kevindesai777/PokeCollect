package com.pixel.pokecollect.screens

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pixel.pokecollect.analytics.AnalyticsEvent
import com.pixel.pokecollect.data.CollectionRepository
import com.pixel.pokecollect.model.LocalModel
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Ask's quick taps, and the ways in and out that only happen once. The rest is in [AskStatesTest]. */
@OptIn(ExperimentalTestApi::class)
class AskInAndOutTest : ScreenTest() {
    override val speech = FakeSpeech()

    /** Frame by frame, from the tap: what the ViewModel last showed is there at first. */
    @Test
    fun theOldAnswerIsNotSeenWhileTheMicOpens() = runAppTest(given = { catchBulbasaur() }) {
        openAskFromTheList("how many fire cards do I have")
        onNodeWithContentDescription("Ask").performClick()
        waitUntil("the answer", 4_000) { shown("Fire-type cards") > 0 }
        backToTheList()
        mainClock.autoAdvance = false
        onNodeWithContentDescription("Say your cards").performClick()
        var framesOnAsk = 0
        repeat(60) {
            mainClock.advanceTimeByFrame()
            if (onAllNodesWithContentDescription("Speak").fetchSemanticsNodes().isNotEmpty() || shown("LISTENING") > 0) {
                framesOnAsk++
                assertEquals(0, shown("Fire-type cards"), "the old answer, in frame $framesOnAsk of the Ask screen")
            }
        }
        assertTrue(framesOnAsk > 10, "the Ask screen was there for $framesOnAsk frames")
        mainClock.autoAdvance = true
        waitUntil("the microphone on", 4_000) { speech.listening }
    }

    /** Back, and the mic before the list has even settled: that tap waits, then Ask listens. */
    @Test
    fun theMicRightAfterGoingBack() = runAppTest(given = { catchBulbasaur() }) {
        waitForText("Bulbasaur")
        onNodeWithContentDescription("Say your cards").performClick()
        waitUntil("the microphone on", 4_000) { speech.listening }
        speech.hear("pikachu")
        waitForText("pikachu")
        mainClock.autoAdvance = false
        onNodeWithContentDescription("Back").performClick()
        repeat(20) { mainClock.advanceTimeByFrame() } // the mic is almost in place, and the slide still running
        assertEquals(1, onAllNodesWithContentDescription("Back").fetchSemanticsNodes().size, "Ask, on its way out")
        onNodeWithContentDescription("Say your cards").performClick()
        mainClock.autoAdvance = true
        waitUntil("a new start", 4_000) { shown("LISTENING") > 0 && shown("pikachu") == 0 }
        waitForIdle()
        waitUntil("the microphone on", 4_000) { speech.listening }
        speech.hear("charizard")
        onNodeWithContentDescription("Done").performClick()
        waitForText("Mark 1 caught")
    }

    @Test
    fun aDoubleTapMarksOnce() = runAppTest(given = { catchBulbasaur() }) {
        openAskFromTheList("pikachu, charizard")
        onNodeWithContentDescription("Ask").performClick()
        waitForText("Mark 2 caught")
        // Twice with no frame between, so the second tap meets the same button.
        val tap = onNodeWithText("Mark 2 caught").fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
        runOnIdle { repeat(2) { tap() } }
        waitForText("2 cards added to your collection.")
        waitForIdle()
        assertEquals(1, analytics.events.count { it is AnalyticsEvent.CardsCaught })
    }

    /** What's ticked in the list since then counts in the answer. */
    @Test
    fun theAnswerFollowsTheCollection() = runAppTest(given = { catchBulbasaur() }) { koin ->
        openAskFromTheList("how many grass cards do I have")
        onNodeWithContentDescription("Ask").performClick()
        waitUntil("the answer", 4_000) { shown("You have 1 of") > 0 }
        backToTheList()
        koin.get<CollectionRepository>().setCaught(2, true)
        onNodeWithText("Ask").performClick()
        waitUntil("the new count", 4_000) { shown("You have 2 of") > 0 }
    }

    /** The Dex Challenge's first card, said during a look from "Track something": it has started, so its list goes back to home. */
    @Test
    fun theFirstCardMarkedInAskPutsHomeUnderTheList() = runAppTest(given = { trackExpedition() }) {
        waitForText(FixtureCatalogue.EXPEDITION_NAME)
        onNodeWithContentDescription("Track something").performClick()
        waitForText("Dex Challenge")
        onNodeWithText("Dex Challenge").performClick()
        waitForText("Start your collection")
        waitForIdle()
        onNodeWithText("Say your cards").performClick()
        waitUntil("the microphone on", 4_000) { speech.listening }
        speech.hear("pikachu, charizard")
        waitForText("pikachu, charizard")
        onNodeWithContentDescription("Done").performClick()
        waitForText("Mark 2 caught")
        onNodeWithText("Mark 2 caught").performClick()
        waitForText("2 cards added to your collection.")
        backToTheList()
        onNodeWithContentDescription("Back").performClick()
        waitForDescription("About") // home's
        waitForIdle()
        waitForText("Dex Challenge")
        onNodeWithText("An illustrator").assertDoesNotExist() // "Track something"'s
    }

    /** Off to the phone's Settings to turn it on, as the screen says, and back. */
    @Test
    fun aModelThatCanBeUsedByNowIsNoticed() {
        val model = FakeModel().apply { unavailable = "Turn it on in Settings." }
        runAppTest(given = { loadModules(listOf(module { single<LocalModel> { model } })); catchBulbasaur() }) {
            openAskFromTheList("how many fire cards do I have")
            waitForText("Turn it on in Settings.")
            onNodeWithContentDescription("Ask").performClick()
            waitForText("COULD NOT UNDERSTAND")
            leaveTheApp()
            model.unavailable = null
            comeBack()
            waitForText("rules only is ready. Ask your question again.")
            onNodeWithText("Turn it on in Settings.").assertDoesNotExist()
            onNodeWithContentDescription("Ask").performClick()
            waitUntil("the answer", 4_000) { shown("Fire-type cards") > 0 }
        }
    }

    /** The microphone isn't on while nobody sees the app, and what was said until then isn't lost. */
    @Test
    fun leavingTheAppEndsListeningAndKeepsWhatWasSaid() = runAppTest(given = { catchBulbasaur() }) {
        listenTo("pikachu, charizard")
        leaveTheApp()
        waitUntil("the microphone off", 4_000) { !speech.listening }
        comeBack()
        waitForText("Mark 2 caught")
    }

    /** Some recognizers never say they're done. */
    @Test
    fun aRecognizerThatNeverFinishesIsNotWaitedForForever() = runAppTest(given = { catchBulbasaur() }) {
        listenTo("pikachu, charizard")
        speech.slowToFinish = true
        onNodeWithContentDescription("Done").performClick()
        waitForText("Mark 2 caught")
    }

    private fun ComposeUiTest.listenTo(words: String) {
        waitForText("Bulbasaur")
        onNodeWithContentDescription("Say your cards").performClick()
        waitUntil("the microphone on", 4_000) { speech.listening }
        speech.hear(words)
        waitForText(words)
    }

    private fun ComposeUiTest.backToTheList() {
        onNodeWithContentDescription("Back").performClick()
        waitForDescription("Say your cards")
        waitForIdle()
    }

    private fun ComposeUiTest.shown(part: String) = onAllNodesWithText(part, substring = true).fetchSemanticsNodes().size
}
