package com.pixel.pokecollect.screens

import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pixel.pokecollect.analytics.AnalyticsEvent
import com.pixel.pokecollect.analytics.DownloadStep
import com.pixel.pokecollect.analytics.QuestionResult
import com.pixel.pokecollect.model.DeliveryState
import com.pixel.pokecollect.model.DownloadProblem
import com.pixel.pokecollect.model.LocalModel
import com.pixel.pokecollect.ui.DownloadConfirmation
import com.pixel.pokecollect.ui.StoreAnswer
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Asking while the model is still on its way. The download, and its button, stay on screen: they're the way forward
 * (Kevin, 2026-12-22: a question used to replace them with an error, until the app restarted).
 */
@OptIn(ExperimentalTestApi::class)
class AskBeforeTheModelTest : ScreenTest() {
    override val delivery = FakeDelivery()

    @Test
    fun aQuestionThatNeedsTheModelKeepsTheDownload() = openAsk(WaitingForWifi, NeedsTheModel) {
        waitForText("Download now")
        onNodeWithText(QuestionFirst).assertDoesNotExist()
        onNodeWithContentDescription("Ask").performClick()
        waitForText(QuestionFirst)
        onNodeWithText(QuestionFirst).assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        onNodeWithText("COULD NOT UNDERSTAND").assertDoesNotExist()
        onNode(hasSetTextAction()).assert(hasText(NeedsTheModel)) // still there, to send again
        assertAccessible("Ask, a question before the model")
        assertEquals(listOf(QuestionResult.ModelUnavailable), results)
        onNodeWithText("Download now").performClick()
        waitForText("Asking Google Play…")
        assertEquals(DownloadStep.MobileDataTapped, analytics.events.filterIsInstance<AnalyticsEvent.ModelDownload>().last().step)
    }

    @Test
    fun leavingAskForgetsTheQuestionButNotTheDownload() = openAsk(WaitingForWifi, NeedsTheModel) {
        waitForText("Download now")
        onNodeWithContentDescription("Ask").performClick()
        waitForText(QuestionFirst)
        onNodeWithContentDescription("Back").performClick()
        waitForDescription("Say your cards")
        onNodeWithText("Ask").performClick()
        waitForText("Download now")
        onNodeWithText(QuestionFirst).assertDoesNotExist()
    }

    /** They come back with another question: the one that waited isn't put over it. */
    @Test
    fun aNewQuestionFromTheListReplacesTheOneThatWaited() = openAsk(WaitingForWifi, NeedsTheModel) {
        waitForText("Download now")
        onNodeWithContentDescription("Ask").performClick()
        waitForText(QuestionFirst)
        onNodeWithContentDescription("Back").performClick()
        waitForDescription("Say your cards")
        openAskFromTheList("how many water cards do I have")
        waitForText("Download now")
        waitForIdle()
        onNode(hasSetTextAction()).assert(hasText("how many water cards do I have"))
        onNodeWithText(QuestionFirst).assertDoesNotExist()
    }

    @Test
    fun theQuestionCanBeSentOnceTheModelIsThere() = openAsk(WaitingForWifi, NeedsTheModel) {
        waitForText("Download now")
        onNodeWithContentDescription("Ask").performClick()
        waitForText(QuestionFirst)
        delivery.state.value = DeliveryState.Downloading(bytes = 292_000_000, totalBytes = 584_417_280)
        waitForText("Downloading Gemma 3 1B · 292 of 584 MB")
        onNodeWithText(QuestionFirst).assertExists()
        delivery.state.value = DeliveryState.Delivered
        waitForText("Gemma 3 1B is ready. Ask your question again.")
        assertEquals(listOf(QuestionResult.ModelUnavailable), results, "not sent by itself")
        onNodeWithContentDescription("Ask").performClick()
        waitForText("UNDERSTOOD AS")
        waitForText("0 ms")
        assertEquals(listOf(QuestionResult.ModelUnavailable, QuestionResult.Answered), results)
    }

    @Test
    fun aFailedDownloadCanStillBeTriedAgain() = openAsk(DeliveryState.Checking, NeedsTheModel) {
        waitUntil(timeoutMillis = 10_000) { delivery.requests == 1 } // opening Ask asks the store, which clears an earlier failure
        delivery.state.value = DeliveryState.Failed("No connection.", DownloadProblem.NoConnection)
        waitForText("No connection.")
        onNodeWithContentDescription("Ask").performClick()
        waitForText(QuestionFirst)
        onNodeWithText("No connection.").assertExists()
        val before = delivery.requests
        onNodeWithText("Try again").performClick()
        waitForText("Looking for Gemma 3 1B…")
        onNodeWithText(QuestionFirst).assertExists()
        assertEquals(before + 1, delivery.requests)
    }

    /** Both kinds of question in one card: the person's, and Google Play's. */
    @Test
    fun aPromptThatDoesNotOpenIsNotTheirQuestion() = openAsk(WaitingForWifi, NeedsTheModel, StoreAnswer(DownloadConfirmation.NotShown)) {
        waitForText("Download now")
        onNodeWithContentDescription("Ask").performClick()
        waitForText(QuestionFirst)
        onNodeWithText("Download now").performClick()
        waitForText("Google Play didn't open its download prompt. Try again, or join Wi-Fi without a data limit and it downloads by itself.")
        onNodeWithText(QuestionFirst).assertExists()
    }

    /** Cards named while waiting: they're matched by spelling, and marking them says so (it once said "Loading…"). */
    @Test
    fun cardsMarkedBeforeTheModelAreConfirmed() = openAsk(WaitingForWifi, "pikachu, charizard") {
        waitForText("Download now")
        onNodeWithContentDescription("Ask").performClick()
        waitForText("HEARD")
        waitForText("Mark 2 caught")
        assertBelow("Charizard", "Download now")
        onNodeWithText("Mark 2 caught").performClick()
        waitForText("2 cards added to your collection.")
        onNodeWithText("Loading Gemma 3 1B…").assertDoesNotExist()
        assertBelow("2 cards added to your collection.", "Download now")
    }

    @Test
    fun nothingIsCutShortAtTheLargestText() {
        for (question in listOf(NeedsTheModel, NeedsNoModel)) {
            openAsk(WaitingForWifi, question, screen = Phone.withText(200)) {
                waitForText("Download now")
                onNodeWithContentDescription("Ask").performClick()
                waitForText(if (question == NeedsTheModel) QuestionFirst else "no model needed")
                assertEquals(emptyList(), cutOffTexts().filter { "odel" in it || "ownload" in it || "Gemma" in it }, question)
            }
        }
    }

    /** Only the words decide this one, so it's answered without the model. */
    @Test
    fun anAnswerThatNeedsNoModelHasTheDownloadBelowIt() = openAsk(WaitingForWifi, NeedsNoModel) {
        waitForText("Download now")
        onNodeWithContentDescription("Ask").performClick()
        waitForText("no model needed")
        waitForText("Download now")
        onNodeWithText(QuestionFirst).assertDoesNotExist()
        assertBelow("no model needed", "Download now")
        assertAccessible("Ask, answered before the model")
        delivery.state.value = DeliveryState.Delivered
        waitForTextGone("Download now")
        onNodeWithText("no model needed").assertExists()
    }

    private val results get() = analytics.events.filterIsInstance<AnalyticsEvent.QuestionAsked>().map { it.result }

    private fun ComposeUiTest.assertBelow(above: String, below: String) {
        val top = onNodeWithText(above).getBoundsInRoot()
        val bottom = onNodeWithText(below).getBoundsInRoot()
        assertTrue(top.bottom <= bottom.top, "“$below” isn't below “$above”: $bottom, $top")
    }

    private fun openAsk(
        state: DeliveryState,
        question: String,
        store: StoreAnswer = StoreAnswer(null),
        screen: TestScreen = Phone,
        test: suspend ComposeUiTest.() -> Unit,
    ) = runAppTest(
        screen = screen,
        given = {
            delivery.state.value = state
            loadModules(
                listOf(
                    module {
                        single { store }
                        single<LocalModel> { LateGemma(delivery) }
                    },
                ),
            )
            catchBulbasaur()
        },
    ) {
        openAskFromTheList(question)
        test()
    }

    private companion object {
        val WaitingForWifi = DeliveryState.WaitingForWifi(totalBytes = 584_417_280)
        const val NeedsTheModel = "Which Gen 3 cards am I still missing?"
        const val NeedsNoModel = "how many cards are in gen 8"
        const val QuestionFirst = "Your question needs Gemma 3 1B first."
    }
}
