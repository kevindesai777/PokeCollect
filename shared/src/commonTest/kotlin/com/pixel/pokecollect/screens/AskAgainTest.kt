package com.pixel.pokecollect.screens

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.pixel.pokecollect.analytics.AnalyticsEvent
import com.pixel.pokecollect.model.LocalModel
import com.pixel.pokecollect.query.RulesOnlyModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource
import kotlinx.coroutines.CompletableDeferred
import org.koin.dsl.module

/**
 * Asking more than once in the same run. Ask remembers the last question and its answer, for coming back to them; a new
 * question typed in the list's search was lost to it (found 2026-12-22, in 1.7 and older).
 */
@OptIn(ExperimentalTestApi::class)
class AskAgainTest : ScreenTest() {

    @Test
    fun aNewQuestionFromTheListOpensOnACleanScreen() = runAppTest(given = { catchBulbasaur() }) {
        ask(Fire)
        waitForAnswer(FireAnswer)
        backToTheList()
        openAskFromTheList(Water)
        waitForNoAnswer(FireAnswer)
        assertField(Water)
        onNodeWithText(FireAnswer, substring = true).assertDoesNotExist()
        onNodeWithContentDescription("Ask").performClick()
        waitForAnswer(WaterAnswer)
        assertField(Water)
    }

    /** Not sent by itself, and not taken for the one that was answered. */
    @Test
    fun theSameQuestionAgainIsAskedAgain() = runAppTest(given = { catchBulbasaur() }) {
        ask(Fire)
        waitForAnswer(FireAnswer)
        backToTheList()
        openAskFromTheList(Fire)
        waitForNoAnswer(FireAnswer)
        assertField(Fire)
        assertEquals(1, asked, "not sent by itself")
        onNodeWithContentDescription("Ask").performClick()
        waitForAnswer(FireAnswer)
    }

    @Test
    fun openedWithNothingTypedTheLastAnswerIsStillThere() = runAppTest(given = { catchBulbasaur() }) {
        ask(Fire)
        waitForAnswer(FireAnswer)
        backToTheList()
        onNodeWithText("Ask").performClick()
        waitForAnswer(FireAnswer)
        assertField(Fire)
    }

    @Test
    fun cardsHeardBeforeAreGoneToo() = runAppTest(given = { catchBulbasaur() }) {
        ask("pikachu, charizard")
        waitForText("Mark 2 caught")
        backToTheList()
        openAskFromTheList(Water)
        waitForTextGone("Mark 2 caught")
        assertField(Water)
    }

    /** The model takes seconds on a phone, so they can be back before it's done. */
    @Test
    fun anAnswerThatComesLateIsNotShownUnderTheNewQuestion() {
        val model = SlowAboutFire()
        runAppTest(given = { loadModules(listOf(module { single<LocalModel> { model } })); catchBulbasaur() }) {
            ask(Fire)
            waitForText("rules only is thinking…")
            backToTheList()
            openAskFromTheList(Water)
            waitForTextGone("rules only is thinking…")
            assertField(Water)
            model.done.complete(Unit)
            waitForAsked(1)
            assertStaysAway(FireAnswer)
            assertField(Water)
            onNodeWithContentDescription("Ask").assertIsEnabled()
        }
    }

    @Test
    fun anAnswerThatComesLateDoesNotReplaceTheNewOne() {
        val model = SlowAboutFire()
        runAppTest(given = { loadModules(listOf(module { single<LocalModel> { model } })); catchBulbasaur() }) {
            ask(Fire)
            waitForText("rules only is thinking…")
            backToTheList()
            openAskFromTheList(Water)
            waitForTextGone("rules only is thinking…")
            onNodeWithContentDescription("Ask").performClick()
            waitForAnswer(WaterAnswer)
            model.done.complete(Unit)
            waitForAsked(2)
            assertStaysAway(FireAnswer)
            assertField(Water)
            assertEquals(1, shown(WaterAnswer))
        }
    }

    @Test
    fun aFailureThatComesLateIsNotShownEither() {
        val model = SlowAboutFire(fails = true)
        runAppTest(given = { loadModules(listOf(module { single<LocalModel> { model } })); catchBulbasaur() }) {
            ask(Fire)
            waitForText("rules only is thinking…")
            backToTheList()
            openAskFromTheList(Water)
            waitForTextGone("rules only is thinking…")
            model.done.complete(Unit)
            waitForAsked(1)
            assertStaysAway("COULD NOT UNDERSTAND")
            assertField(Water)
        }
    }

    /** Frame by frame, from the tap: what the ViewModel last showed is there at first, and stays while it reads the database. */
    @Test
    fun theOldAnswerIsNotSeenWhileTheScreenOpens() = runAppTest(given = { catchBulbasaur() }) {
        ask(Fire)
        waitForAnswer(FireAnswer)
        backToTheList()
        onNode(hasSetTextAction()).performTextInput(Water)
        waitForIdle()
        mainClock.autoAdvance = false
        onNodeWithText("Ask").performClick()
        var framesOnAsk = 0
        repeat(60) {
            mainClock.advanceTimeByFrame()
            if (onAllNodesWithContentDescription("Speak").fetchSemanticsNodes().isNotEmpty()) {
                framesOnAsk++
                assertEquals(0, shown(FireAnswer), "the old answer, in frame $framesOnAsk of the Ask screen")
            }
        }
        assertTrue(framesOnAsk > 10, "the Ask screen was there for $framesOnAsk frames")
        mainClock.autoAdvance = true
        assertField(Water)
    }

    @Test
    fun aNewQuestionThatWasNotSentIsStillThereTheNextTime() = runAppTest(given = { catchBulbasaur() }) {
        ask(Fire)
        waitForAnswer(FireAnswer)
        backToTheList()
        openAskFromTheList(Water)
        waitForNoAnswer(FireAnswer)
        backToTheList()
        onNodeWithText("Ask").performClick()
        waitForDescription("Speak")
        assertField(Water)
        assertEquals(1, asked, "not sent by itself")
    }

    @Test
    fun turningThePhoneKeepsWhatWasTypedSince() = runAppTest(given = { catchBulbasaur() }) {
        ask(Fire)
        waitForAnswer(FireAnswer)
        onNode(hasSetTextAction()).performTextReplacement(Water)
        turnThePhone()
        waitForAnswer(FireAnswer)
        assertField(Water)
    }

    @Test
    fun turningThePhoneKeepsTheNewQuestionsAnswer() = runAppTest(given = { catchBulbasaur() }) {
        ask(Fire)
        waitForAnswer(FireAnswer)
        backToTheList()
        openAskFromTheList(Water)
        waitForNoAnswer(FireAnswer)
        onNodeWithContentDescription("Ask").performClick()
        waitForAnswer(WaterAnswer)
        turnThePhone()
        waitForAnswer(WaterAnswer)
        assertField(Water)
        assertEquals(2, asked)
    }

    private fun ComposeUiTest.ask(question: String) {
        openAskFromTheList(question)
        waitForDescription("Ask")
        assertField(question)
        onNodeWithContentDescription("Ask").performClick()
    }

    private fun ComposeUiTest.backToTheList() {
        onNodeWithContentDescription("Back").performClick()
        waitForDescription("Say your cards")
        waitForIdle()
    }

    private fun ComposeUiTest.assertField(question: String) {
        waitForIdle()
        onNode(hasSetTextAction()).assert(hasText(question))
    }

    private fun ComposeUiTest.shown(part: String) = onAllNodesWithText(part, substring = true).fetchSemanticsNodes().size

    private fun ComposeUiTest.waitForAnswer(part: String) = waitUntil("the answer about $part", 10_000) { shown(part) > 0 }

    private fun ComposeUiTest.waitForNoAnswer(part: String) {
        waitForDescription("Speak") // the Ask screen's own
        waitUntil("no answer about $part", 10_000) { shown(part) == 0 }
    }

    /** For a second: an answer is read from the database first, so it isn't there as soon as the model is done. */
    private fun ComposeUiTest.assertStaysAway(part: String) {
        val start = TimeSource.Monotonic.markNow()
        waitUntil("a second without $part", 10_000) {
            assertEquals(0, shown(part), part)
            start.elapsedNow() > 1.seconds
        }
    }

    /** Questions the model is done with, whatever came of them. */
    private val asked get() = analytics.events.count { it is AnalyticsEvent.QuestionAsked }

    private fun ComposeUiTest.waitForAsked(count: Int) = waitUntil("$count asked", 10_000) { asked == count }

    private companion object {
        const val Fire = "how many fire cards do I have"
        const val Water = "how many water cards do I have"
        const val FireAnswer = "Fire-type cards"
        const val WaterAnswer = "Water-type cards"
    }
}

/** Answers like [RulesOnlyModel], but about fire cards only once [done], or not at all when it [fails]. */
private class SlowAboutFire(private val fails: Boolean = false) : LocalModel {
    private val rules = RulesOnlyModel()
    val done = CompletableDeferred<Unit>()
    override val displayName get() = rules.displayName

    override suspend fun load() = rules.load()

    override suspend fun generateJson(instructions: String, input: String, jsonSchema: String): String {
        if ("fire" in input) {
            done.await()
            check(!fails) { "No answer about fire cards" }
        }
        return rules.generateJson(instructions, input, jsonSchema)
    }
}
