package com.pixel.pokecollect.model

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** Google Play answering late, out of order or never: [StoreAnswers] in virtual time. */
@OptIn(ExperimentalCoroutinesApi::class)
class StoreAnswersTest {
    private val answers = StoreAnswers()
    private val problem get() = (answers.state.value as? DeliveryState.Failed)?.problem

    private fun waiting(test: suspend TestScope.() -> Unit) = runTest {
        backgroundScope.launch { answers.giveUpWaiting() }
        test()
    }

    private fun TestScope.pass(time: Duration) {
        advanceTimeBy(time)
        runCurrent()
    }

    @Test
    fun afterFifteenSecondsItSaysSo() = waiting {
        answers.asked()
        pass(14.seconds)
        assertEquals(DeliveryState.Checking, answers.state.value)
        pass(1.seconds)
        assertEquals(DownloadProblem.NoAnswer, problem)
    }

    @Test
    fun anAnswerInTimeIsLeftAlone() = waiting {
        answers.asked()
        pass(14.seconds)
        answers.answered(WaitingForWifi)
        pass(10.minutes)
        assertEquals(WaitingForWifi, answers.state.value)
    }

    @Test
    fun aLateAnswerStillCounts() = waiting {
        answers.asked()
        pass(1.minutes)
        assertEquals(DownloadProblem.NoAnswer, problem)
        answers.answered(Downloading)
        pass(1.minutes)
        assertEquals(Downloading, answers.state.value)
    }

    @Test
    fun tryingAgainLooksOnceMoreAndWaitsAsLong() = waiting {
        answers.asked()
        pass(20.seconds)
        assertEquals(DownloadProblem.NoAnswer, problem)
        answers.asked()
        pass(14.seconds)
        assertEquals(DeliveryState.Checking, answers.state.value)
        pass(1.seconds)
        assertEquals(DownloadProblem.NoAnswer, problem)
    }

    /** 2026-12-24, had there been a "Try again": the first request fails after almost four minutes, with the reason. */
    @Test
    fun anOldRequestsReasonReplacesNoAnswer() = waiting {
        val first = answers.asked()
        pass(20.seconds)
        val second = answers.asked()
        pass(200.seconds)
        assertEquals(DownloadProblem.NoAnswer, problem)
        answers.failed(first, NoConnection)
        assertEquals(DownloadProblem.NoConnection, problem)
        answers.failed(second, NoSpace)
        assertEquals(DownloadProblem.NoSpace, problem)
    }

    @Test
    fun anOldRequestDoesNotSpeakForTheNewest() = waiting {
        val first = answers.asked()
        pass(20.seconds)
        answers.asked()
        answers.failed(first, NoConnection)
        assertEquals(DeliveryState.Checking, answers.state.value)
    }

    /** Whichever request it was: the store has the download going since. */
    @Test
    fun aRequestFromBeforeAnAnswerDoesNotUndoIt() = waiting {
        val first = answers.asked()
        pass(20.seconds)
        val second = answers.asked()
        answers.answered(WaitingForWifi)
        answers.failed(second, NoConnection)
        answers.failed(first, NoConnection)
        assertEquals(WaitingForWifi, answers.state.value)
    }

    @Test
    fun anAnswerThatSaysNothingIsNotOne() = waiting {
        val request = answers.asked()
        answers.answered(DeliveryState.Checking) // Play's status "unknown"
        answers.failed(request, NoConnection)
        assertEquals(DownloadProblem.NoConnection, problem)
    }

    /** "Download now" asks Play again for its dialog: the wait stays on screen, and a failure is said. */
    @Test
    fun askingAgainWhileItWaitsForWifiKeepsThatOnScreen() = waiting {
        answers.asked()
        answers.answered(WaitingForWifi)
        val again = answers.asked()
        assertEquals(WaitingForWifi, answers.state.value)
        answers.failed(again, NoConnection)
        assertEquals(DownloadProblem.NoConnection, problem)
    }

    private companion object {
        val WaitingForWifi = DeliveryState.WaitingForWifi(totalBytes = 584_417_280)
        val Downloading = DeliveryState.Downloading(bytes = 1, totalBytes = 584_417_280)
        val NoConnection = DeliveryState.Failed("No connection.", DownloadProblem.NoConnection)
        val NoSpace = DeliveryState.Failed("Not enough storage.", DownloadProblem.NoSpace)
    }
}
