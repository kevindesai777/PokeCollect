package com.pixel.pokecollect.model

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** Google Play not answering: [giveUpWaiting] in virtual time. */
@OptIn(ExperimentalCoroutinesApi::class)
class GiveUpWaitingTest {
    private val state = MutableStateFlow<DeliveryState>(DeliveryState.Checking)

    private fun waiting(test: suspend TestScope.() -> Unit) = runTest {
        backgroundScope.launch { state.giveUpWaiting() }
        test()
    }

    private fun TestScope.pass(time: Duration) {
        advanceTimeBy(time)
        runCurrent()
    }

    private fun assertNoAnswer() = assertEquals(DownloadProblem.NoAnswer, assertIs<DeliveryState.Failed>(state.value).problem)

    @Test
    fun afterFifteenSecondsItSaysSo() = waiting {
        pass(14.seconds)
        assertEquals(DeliveryState.Checking, state.value)
        pass(1.seconds)
        assertNoAnswer()
    }

    @Test
    fun anAnswerInTimeIsLeftAlone() = waiting {
        pass(14.seconds)
        val answer = DeliveryState.WaitingForWifi(totalBytes = 584_417_280)
        state.value = answer
        pass(10.minutes)
        assertEquals(answer, state.value)
    }

    /** What happened on 2026-12-24: nothing for almost four minutes, then Play's own reason. */
    @Test
    fun aLateAnswerStillCounts() = waiting {
        pass(4.minutes)
        assertNoAnswer()
        state.value = failed(-6)
        pass(1.minutes)
        assertEquals(DownloadProblem.NoConnection, assertIs<DeliveryState.Failed>(state.value).problem)
        state.value = DeliveryState.Downloading(1, 584_417_280)
        pass(1.minutes)
        assertEquals(DeliveryState.Downloading(1, 584_417_280), state.value)
    }

    @Test
    fun tryingAgainWaitsAsLongAgain() = waiting {
        pass(20.seconds)
        assertNoAnswer()
        state.value = DeliveryState.Checking
        pass(14.seconds)
        assertEquals(DeliveryState.Checking, state.value)
        pass(1.seconds)
        assertNoAnswer()
    }
}
