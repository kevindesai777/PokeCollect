package com.pixel.pokecollect.screens

import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pixel.pokecollect.analytics.AnalyticsEvent
import com.pixel.pokecollect.analytics.DownloadStep
import com.pixel.pokecollect.model.DeliveryState
import com.pixel.pokecollect.model.DownloadProblem
import com.pixel.pokecollect.model.LocalModel
import com.pixel.pokecollect.model.ModelDelivery
import com.pixel.pokecollect.model.ModelUnavailableException
import com.pixel.pokecollect.query.RulesOnlyModel
import com.pixel.pokecollect.settings.SettingsRepository
import com.pixel.pokecollect.ui.DownloadConfirmation
import com.pixel.pokecollect.ui.StoreAnswer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Ask while the model can't download without the person: each button reports its own tap, then what became of the
 * store's dialog. On the JVM only: the phone's Ask screen opens Google Play's own dialog, which needs the real delivery,
 * and iOS delivers nothing.
 */
@OptIn(ExperimentalTestApi::class)
class ModelDownloadScreenTest : ScreenTest() {
    override val delivery = FakeDelivery()
    private val downloadState get() = delivery.state

    private val steps get() = analytics.events.filterIsInstance<AnalyticsEvent.ModelDownload>().map { it.step }
    private val problems get() = analytics.events.filterIsInstance<AnalyticsEvent.ModelDownload>().map { it.problem }

    @Test
    fun downloadNowReportsTheTap() = openAsk(DeliveryState.WaitingForWifi(totalBytes = 584_417_280)) {
        waitForText(DownloadNow)
        assertAccessible("Ask, waiting for Wi-Fi")
        assertEquals(listOf(DownloadStep.Requested, DownloadStep.WaitingForWifi), steps)
        onNodeWithText(DownloadNow).performClick()
        waitForIdle()
        assertEquals(listOf(DownloadStep.Requested, DownloadStep.WaitingForWifi, DownloadStep.MobileDataTapped), steps)
    }

    @Test
    fun continueReportsItsOwnTap() = openAsk(DeliveryState.NeedsConfirmation) {
        waitForText("Continue")
        onNodeWithText("Continue").performClick()
        waitForIdle()
        assertEquals(listOf(DownloadStep.Requested, DownloadStep.NeedsConfirmation, DownloadStep.ContinueTapped), steps)
    }

    @Test
    fun whatBecameOfTheDialogIsReportedAfterTheTap() {
        val expected = mapOf(
            DownloadConfirmation.Accepted to DownloadStep.DialogAccepted,
            DownloadConfirmation.Declined to DownloadStep.DialogDeclined,
            DownloadConfirmation.NotShown to DownloadStep.DialogNotShown,
        )
        assertEquals(DownloadConfirmation.entries.toSet(), expected.keys)
        expected.forEach { (answer, step) ->
            openAsk(DeliveryState.WaitingForWifi(totalBytes = 584_417_280), answer = { answer }) {
                waitForText(DownloadNow)
                onNodeWithText(DownloadNow).performClick()
                waitForIdle()
                assertEquals(listOf(DownloadStep.MobileDataTapped, step), steps.takeLast(2))
            }
        }
    }

    @Test
    fun aTapSaysTheStoreIsBeingAsked() = openAsk(DeliveryState.WaitingForWifi(totalBytes = 584_417_280)) {
        waitForText(DownloadNow)
        onNodeWithText(DownloadNow).performClick()
        waitForText("Asking Google Play…")
        onNodeWithText("Asking Google Play…").assert(readOut)
        onNodeWithText(DownloadNow).assertDoesNotExist()
        // Left and opened again: not still asking.
        onNodeWithContentDescription("Back").performClick()
        waitForDescription("Say your cards")
        onNodeWithText("Ask").performClick()
        waitForText(DownloadNow)
    }

    /** Both taps in one frame, before the button has gone. */
    @Test
    fun aDoubleTapAsksOnce() {
        var asked = 0
        openAsk(DeliveryState.WaitingForWifi(totalBytes = 584_417_280), answer = { asked++; null }) {
            waitForText(DownloadNow)
            val tap = onNodeWithText(DownloadNow).fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
            runOnIdle { repeat(2) { tap() } }
            waitForText("Asking Google Play…")
            assertEquals(1, asked)
            waitForSteps(DownloadStep.Requested, DownloadStep.WaitingForWifi, DownloadStep.MobileDataTapped)
        }
    }

    /** The screen that asked is gone, and its answer with it: the button is back, not a wait without end. */
    @Test
    fun turningThePhoneWhileTheStoreIsAskedBringsTheButtonBack() = openAsk(DeliveryState.WaitingForWifi(totalBytes = 584_417_280)) {
        waitForText(DownloadNow)
        onNodeWithText(DownloadNow).performClick()
        waitForText("Asking Google Play…")
        turnThePhone()
        waitForText(DownloadNow)
    }

    @Test
    fun aCopyNotFromPlayIsToldWhereToGetIt() = openAsk(DeliveryState.NeedsConfirmation, answer = { DownloadConfirmation.NotShown }) {
        waitForText("Continue")
        onNodeWithText("Continue").performClick()
        waitForText("Google Play didn't open its download prompt. Try again, or install PokeCollect from Google Play.")
    }

    @Test
    fun didNotOpenIsForgottenOnceTheDownloadMovesOn() = openAsk(
        DeliveryState.WaitingForWifi(totalBytes = 584_417_280),
        answer = { DownloadConfirmation.NotShown },
    ) {
        waitForText(DownloadNow)
        onNodeWithText(DownloadNow).performClick()
        waitForText("Try again")
        downloadState.value = DeliveryState.Downloading(bytes = 1_000_000, totalBytes = 584_417_280)
        waitForTextGone("Try again")
        downloadState.value = DeliveryState.WaitingForWifi(totalBytes = 584_417_280)
        waitForText(DownloadNow)
    }

    @Test
    fun nothingIsCutShortAtTheLargestText() = openAsk(DeliveryState.WaitingForWifi(totalBytes = 584_417_280), screen = Phone.withText(200)) {
        waitForText(DownloadNow)
        assertEquals(emptyList(), cutOffTexts().filter { "ownload" in it || "Google Play" in it })
    }

    @Test
    fun aQuestionThatDidNotOpenSaysSoAndCanBeTriedAgain() {
        val answers = ArrayDeque(listOf(DownloadConfirmation.NotShown, DownloadConfirmation.Accepted))
        openAsk(DeliveryState.WaitingForWifi(totalBytes = 584_417_280), answer = { answers.removeFirst() }) {
            waitForText(DownloadNow)
            onNodeWithText(DownloadNow).performClick()
            val didNotOpen = "Google Play didn't open its download prompt. Try again, or join Wi-Fi without a data limit and it downloads by itself."
            waitForText(didNotOpen)
            onNodeWithText(didNotOpen).assert(readOut)
            assertAccessible("Ask, Google Play's prompt didn't open")
            onNodeWithText("Try again").performClick()
            waitForText(DownloadNow)
            assertEquals(
                listOf(DownloadStep.MobileDataTapped, DownloadStep.DialogNotShown, DownloadStep.MobileDataTapped, DownloadStep.DialogAccepted),
                steps.takeLast(4),
            )
        }
    }

    /** Wi-Fi came back while the store was being asked: nothing went wrong, so nothing says it did. */
    @Test
    fun aDownloadThatStartsMeanwhileNeedsNoQuestion() = openAsk(
        DeliveryState.WaitingForWifi(totalBytes = 584_417_280),
        answer = {
            downloadState.value = DeliveryState.Downloading(bytes = 1_000_000, totalBytes = 584_417_280)
            DownloadConfirmation.NotShown
        },
    ) {
        waitForText(DownloadNow)
        onNodeWithText(DownloadNow).performClick()
        waitForTextGone(DownloadNow)
        waitForSteps(DownloadStep.Requested, DownloadStep.WaitingForWifi, DownloadStep.MobileDataTapped)
        downloadState.value = DeliveryState.WaitingForWifi(totalBytes = 584_417_280)
        waitForText(DownloadNow) // the usual card again, not "didn't open"
    }

    /** 584 MB takes minutes: Play often finishes it after the app has gone. */
    @Test
    fun aDownloadThatFinishedWhileTheAppWasClosedIsReportedOnce() {
        val leftAt = mapOf(
            DeliveryState.Downloading(bytes = 100_000_000, totalBytes = 584_417_280) to listOf(DownloadStep.Requested),
            DeliveryState.WaitingForWifi(totalBytes = 584_417_280) to listOf(DownloadStep.Requested, DownloadStep.WaitingForWifi),
        )
        leftAt.forEach { (state, reported) ->
            openAsk(state) { waitForSteps(*reported.toTypedArray()) }
            openAsk(DeliveryState.Delivered, afterRestart = true) {
                waitForModel()
                waitForSteps(DownloadStep.Delivered)
            }
            openAsk(DeliveryState.Delivered, afterRestart = true) {
                waitForModel()
                assertEquals(emptyList(), steps, "reported already")
            }
        }
    }

    /** Off means nothing is recorded: not then, and not once it's on again. */
    @Test
    fun aDownloadAskedForWithUsageStatsOffIsNeverReported() {
        openAsk(DeliveryState.Downloading(bytes = 1, totalBytes = 584_417_280), shareUsage = false) {
            // The recorder keeps what PostHog would drop: the ViewModel has seen the download.
            waitForSteps(DownloadStep.Requested)
        }
        openAsk(DeliveryState.Delivered, afterRestart = true, shareUsage = true) {
            waitForModel()
            assertEquals(emptyList(), steps)
        }
    }

    @Test
    fun aModelAlreadyThereReportsNothing() = openAsk(DeliveryState.Delivered) {
        waitForModel()
        assertEquals(emptyList(), steps)
    }

    @Test
    fun aDownloadSeenToTheEndIsReportedOnce() {
        openAsk(DeliveryState.WaitingForWifi(totalBytes = 584_417_280)) {
            waitForText(DownloadNow)
            downloadState.value = DeliveryState.Downloading(bytes = 1, totalBytes = 584_417_280)
            waitForTextGone(DownloadNow)
            downloadState.value = DeliveryState.Delivered
            waitForSteps(DownloadStep.Requested, DownloadStep.WaitingForWifi, DownloadStep.Delivered)
        }
        openAsk(DeliveryState.Delivered, afterRestart = true) {
            waitForModel()
            assertEquals(emptyList(), steps, "reported already")
        }
    }

    /** Google Play says nothing for a while, then why (2026-12-24: a phone on Wi-Fi without internet). */
    @Test
    fun aStoreThatDoesNotAnswerCanBeAskedAgain() = openAsk(DeliveryState.Checking) {
        waitForText(Looking)
        waitUntil(timeoutMillis = 10_000) { delivery.requests == 1 }
        assertEquals(emptyList(), steps)
        downloadState.value = NoAnswer
        waitForText(NoAnswer.reason)
        onNodeWithText(NoAnswer.reason).assert(readOut)
        assertAccessible("Ask, Google Play isn't answering")
        waitForSteps(DownloadStep.Requested, DownloadStep.Failed)
        val before = delivery.requests
        onNodeWithText("Try again").performClick()
        waitForText(Looking)
        onNodeWithText(Looking).assert(readOut)
        assertEquals(before + 1, delivery.requests)
        downloadState.value = NoAnswer
        waitForText(NoAnswer.reason)
        onNodeWithText(NoAnswer.reason).assert(readOut)
        downloadState.value = DeliveryState.Failed("No connection.", DownloadProblem.NoConnection)
        waitForText("No connection.")
        waitForSteps(DownloadStep.Requested, DownloadStep.Failed, DownloadStep.Failed, DownloadStep.Failed)
        assertEquals(listOf(null, DownloadProblem.NoAnswer, DownloadProblem.NoAnswer, DownloadProblem.NoConnection), problems)
        downloadState.value = DeliveryState.Downloading(bytes = 1_000_000, totalBytes = 584_417_280)
        waitForTextGone("Try again")
        assertEquals(4, steps.size, "$steps") // Play did answer, with that reason
    }

    /** Slower than the wait, or helped by "Try again": told apart from a store that never answered. */
    @Test
    fun aDownloadThatStartsAfterNoAnswerSaysSo() = openAsk(DeliveryState.Checking) {
        waitForText(Looking)
        waitUntil(timeoutMillis = 10_000) { delivery.requests == 1 }
        downloadState.value = NoAnswer
        waitForSteps(DownloadStep.Requested, DownloadStep.Failed)
        downloadState.value = DeliveryState.Downloading(bytes = 1_000_000, totalBytes = 584_417_280)
        waitForSteps(DownloadStep.Requested, DownloadStep.Failed, DownloadStep.Answered)
        onNodeWithText("Google Play downloads it once. After that, everything runs on this phone, offline.").assert(readOut)
        downloadState.value = DeliveryState.Downloading(bytes = 2_000_000, totalBytes = 584_417_280)
        waitForText("Downloading rules only · 2 of 584 MB")
        downloadState.value = DeliveryState.Delivered
        waitForSteps(DownloadStep.Requested, DownloadStep.Failed, DownloadStep.Answered, DownloadStep.Delivered)
    }

    /** It needs the person, so a screen reader says it. */
    @Test
    fun whatComesOfTheWaitIsReadOut() = openAsk(DeliveryState.Checking) {
        waitForText(Looking)
        waitUntil(timeoutMillis = 10_000) { delivery.requests == 1 }
        downloadState.value = DeliveryState.NeedsConfirmation
        waitForText("Continue")
        onNodeWithText("Google Play needs to confirm the", substring = true).assert(readOut)
    }

    /** The failure is from before: the activity was made again in the same process, and Ask opened again. */
    @Test
    fun anOldFailureIsNotReportedAgain() = openAsk(DeliveryState.Failed("No connection.", DownloadProblem.NoConnection)) {
        waitForText(Looking)
        waitForIdle()
        assertEquals(emptyList(), steps)
        downloadState.value = NoAnswer
        waitForSteps(DownloadStep.Requested, DownloadStep.Failed)
        assertEquals(DownloadProblem.NoAnswer, problems.last())
    }

    @Test
    fun aStoreThatDoesNotAnswerIsSaidInFullAtTheLargestText() = openAsk(DeliveryState.Checking, screen = Phone.withText(200)) {
        waitForText(Looking)
        waitUntil(timeoutMillis = 10_000) { delivery.requests == 1 }
        downloadState.value = NoAnswer
        waitForText(NoAnswer.reason)
        assertEquals(emptyList(), cutOffTexts().filter { "Google Play" in it || "again" in it })
    }

    /** Waits for exactly these [expected] steps: the ViewModel hears of the download on its own thread. */
    private fun ComposeUiTest.waitForSteps(vararg expected: DownloadStep) {
        try {
            waitUntil(timeoutMillis = 5_000) { steps == expected.toList() }
        } catch (_: ComposeTimeoutException) {
            assertEquals(expected.toList(), steps)
        }
    }

    /** Waits until the model is loaded, which comes after its delivery was reported, if it was going to be. */
    private fun ComposeUiTest.waitForModel() =
        waitUntil(timeoutMillis = 10_000) { screenTexts().any { it.startsWith("Ask a question, or name the cards") } }

    /** [afterRestart]: the app was closed and opened again, with what it had saved, instead of a fresh install. */
    private fun openAsk(
        state: DeliveryState,
        answer: (() -> DownloadConfirmation?)? = null,
        screen: TestScreen = Phone,
        afterRestart: Boolean = false,
        shareUsage: Boolean = true,
        test: suspend ComposeUiTest.() -> Unit,
    ) {
        val saved = if (afterRestart) settingsStore.values.toMap() else emptyMap() // runAppTest clears the store
        runAppTest(
            screen = screen,
            given = {
                settingsStore.values += saved
                get<SettingsRepository>().setShareUsage(shareUsage)
                downloadState.value = state
                if (answer != null) loadModules(listOf(module { factory { StoreAnswer(answer()) } }))
                catchBulbasaur()
            },
        ) {
            openAskFromTheList()
            test()
        }
    }

    private companion object {
        const val DownloadNow = "Download now"
        const val Looking = "Looking for rules only…" // the model's name here
        val NoAnswer = DeliveryState.Failed("Google Play isn't answering. Check your connection, then try again.", DownloadProblem.NoAnswer)

        /** A screen reader says it when it appears or changes. */
        val readOut = SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)
    }
}

/** The model's way to the phone, in a test's hands. */
class FakeDelivery : ModelDelivery {
    override val state = MutableStateFlow<DeliveryState>(DeliveryState.Checking)

    /** How often the store was asked for the model: once when Ask opens, then at each "Try again". */
    var requests = 0
        private set

    override fun request() {
        // First, so a test that waits for the request can set the state after it.
        state.update { if (it is DeliveryState.Failed) DeliveryState.Checking else it }
        requests++
    }
}

/** Gemma as the app has it on Android: it answers (with the rules, here) once [delivery] has brought it. */
class LateGemma(private val delivery: ModelDelivery) : LocalModel {
    private val rules = RulesOnlyModel()
    override val displayName = "Gemma 3 1B"

    override suspend fun load() {
        if (delivery.state.value != DeliveryState.Delivered) throw ModelUnavailableException("$displayName isn't on this phone yet.")
    }

    override suspend fun generateJson(instructions: String, input: String, jsonSchema: String): String {
        load()
        return rules.generateJson(instructions, input, jsonSchema)
    }
}
