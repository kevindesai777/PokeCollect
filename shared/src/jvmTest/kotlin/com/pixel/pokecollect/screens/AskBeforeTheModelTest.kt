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
import com.pixel.pokecollect.model.LocalModel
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

    @Test
    fun theQuestionCanBeSentOnceTheModelIsThere() = openAsk(WaitingForWifi, NeedsTheModel) {
        waitForText("Download now")
        onNodeWithContentDescription("Ask").performClick()
        waitForText(QuestionFirst)
        delivery.state.value = DeliveryState.Downloading(bytes = 292_000_000, totalBytes = 584_417_280)
        waitForText("Downloading Gemma 3 1B · 292 of 584 MB")
        onNodeWithText(QuestionFirst).assertExists()
        delivery.state.value = DeliveryState.Delivered
        waitForTextGone(QuestionFirst)
        assertEquals(listOf(QuestionResult.ModelUnavailable), results, "not sent by itself")
        onNodeWithContentDescription("Ask").performClick()
        waitForText("UNDERSTOOD AS")
        waitForText("0 ms")
        assertEquals(listOf(QuestionResult.ModelUnavailable, QuestionResult.Answered), results)
    }

    @Test
    fun aFailedDownloadCanStillBeTriedAgain() = openAsk(DeliveryState.Failed("No connection."), NeedsTheModel) {
        waitForText("No connection.")
        onNodeWithContentDescription("Ask").performClick()
        waitForText(QuestionFirst)
        onNodeWithText("No connection.").assertExists()
        onNodeWithText("Try again").assertExists()
    }

    /** Only the words decide this one, so it's answered without the model. */
    @Test
    fun anAnswerThatNeedsNoModelHasTheDownloadBelowIt() = openAsk(WaitingForWifi, NeedsNoModel) {
        waitForText("Download now")
        onNodeWithContentDescription("Ask").performClick()
        waitForText("no model needed")
        waitForText("Download now")
        onNodeWithText(QuestionFirst).assertDoesNotExist()
        val answer = onNodeWithText("no model needed").getBoundsInRoot()
        val download = onNodeWithText("Download now").getBoundsInRoot()
        assertTrue(answer.bottom < download.top, "The download isn't below the answer: $answer, $download")
        assertAccessible("Ask, answered before the model")
        delivery.state.value = DeliveryState.Delivered
        waitForTextGone("Download now")
        onNodeWithText("no model needed").assertExists()
    }

    private val results get() = analytics.events.filterIsInstance<AnalyticsEvent.QuestionAsked>().map { it.result }

    private fun openAsk(state: DeliveryState, question: String, test: suspend ComposeUiTest.() -> Unit) = runAppTest(
        given = {
            delivery.state.value = state
            loadModules(listOf(module { single<LocalModel> { LateGemma(delivery) } }))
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
