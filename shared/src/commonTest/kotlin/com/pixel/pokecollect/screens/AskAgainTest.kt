package com.pixel.pokecollect.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import com.pixel.pokecollect.analytics.AnalyticsEvent
import com.pixel.pokecollect.designsystem.theme.PokeCollectTheme
import com.pixel.pokecollect.model.LocalModel
import com.pixel.pokecollect.query.RulesOnlyModel
import com.pixel.pokecollect.ui.AskScreen
import com.pixel.pokecollect.ui.AskUiState
import com.pixel.pokecollect.ui.ModelStatus
import kotlin.test.Test
import kotlin.time.Duration.Companion.seconds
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
            waitForAnswered(1)
            assertField(Water)
            onNodeWithText(FireAnswer, substring = true).assertDoesNotExist()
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
            waitForAnswered(2)
            assertField(Water)
            onNodeWithText(WaterAnswer, substring = true).assertExists()
            onNodeWithText(FireAnswer, substring = true).assertDoesNotExist()
        }
    }

    /** The screen is made again from what it saved, as when the phone turns, with the last question still remembered. */
    @Test
    fun turningThePhoneKeepsWhatWasTypedSince() = runPhoneComposeUiTest(Phone, 60.seconds) {
        var shown by mutableStateOf(true)
        setContent {
            val saved = rememberSaveableStateHolder()
            PokeCollectTheme(dark = false) {
                if (shown) saved.SaveableStateProvider("ask") { Ask(AskUiState("a model", modelStatus = ModelStatus.Ready, input = Fire)) }
            }
        }
        assertField(Fire)
        onNode(hasSetTextAction()).performTextReplacement(Water)
        shown = false
        waitForIdle()
        onNode(hasSetTextAction()).assertDoesNotExist()
        shown = true
        waitForIdle()
        assertField(Water)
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

    private fun ComposeUiTest.waitForAnswer(part: String) =
        waitUntil("the answer about $part", 10_000) { onAllNodesWithText(part, substring = true).fetchSemanticsNodes().isNotEmpty() }

    private fun ComposeUiTest.waitForNoAnswer(part: String) {
        waitForDescription("Ask")
        waitUntil("no answer about $part", 10_000) { onAllNodesWithText(part, substring = true).fetchSemanticsNodes().isEmpty() }
    }

    /** Until [count] questions were answered, and what that changed is on screen. */
    private fun ComposeUiTest.waitForAnswered(count: Int) {
        waitUntil("$count answered", 10_000) { analytics.events.count { it is AnalyticsEvent.QuestionAsked } == count }
        waitForIdle()
    }

    private companion object {
        const val Fire = "how many fire cards do I have"
        const val Water = "how many water cards do I have"
        const val FireAnswer = "Fire-type cards"
        const val WaterAnswer = "Water-type cards"
    }
}

/** Answers like [RulesOnlyModel], but about fire cards only once [done]. */
private class SlowAboutFire : LocalModel {
    private val rules = RulesOnlyModel()
    val done = CompletableDeferred<Unit>()
    override val displayName get() = rules.displayName

    override suspend fun load() = rules.load()

    override suspend fun generateJson(instructions: String, input: String, jsonSchema: String): String {
        if ("fire" in input) done.await()
        return rules.generateJson(instructions, input, jsonSchema)
    }
}

@Composable
private fun Ask(state: AskUiState) = AskScreen(
    state = state,
    initialQuestion = "",
    listenOnOpen = false,
    onListenOnOpenHandled = {},
    onAsk = {},
    onStartListening = {},
    onStopListening = {},
    onMicrophoneDenied = {},
    onToggleCard = {},
    onChooseCard = { _, _ -> },
    onMarkCaught = {},
    onCaughtChange = { _, _ -> },
    onRetryDownload = {},
    onDownloadConfirmTapped = { false },
    onDownloadConfirmed = {},
    onBack = {},
)
