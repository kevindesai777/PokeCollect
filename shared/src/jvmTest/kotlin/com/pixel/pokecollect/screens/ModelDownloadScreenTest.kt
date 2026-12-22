package com.pixel.pokecollect.screens

import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.pixel.pokecollect.analytics.AnalyticsEvent
import com.pixel.pokecollect.analytics.DownloadStep
import com.pixel.pokecollect.model.DeliveryState
import com.pixel.pokecollect.model.ModelDelivery
import com.pixel.pokecollect.settings.SettingsRepository
import com.pixel.pokecollect.ui.DownloadConfirmation
import kotlinx.coroutines.flow.MutableStateFlow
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
    private val downloadState = MutableStateFlow<DeliveryState>(DeliveryState.Checking)

    override val delivery = object : ModelDelivery {
        override val state = downloadState

        override fun request() {}
    }

    private val steps get() = analytics.events.filterIsInstance<AnalyticsEvent.ModelDownload>().map { it.step }

    @Test
    fun downloadOnMobileDataReportsTheTap() = openAsk(DeliveryState.WaitingForWifi(totalBytes = 584_417_280)) {
        waitForText("Download on mobile data")
        assertAccessible("Ask, waiting for Wi-Fi")
        assertEquals(listOf(DownloadStep.Requested, DownloadStep.WaitingForWifi), steps)
        onNodeWithText("Download on mobile data").performClick()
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
            openAsk(DeliveryState.WaitingForWifi(totalBytes = 584_417_280), answer) {
                waitForText("Download on mobile data")
                onNodeWithText("Download on mobile data").performClick()
                waitForIdle()
                assertEquals(listOf(DownloadStep.MobileDataTapped, step), steps.takeLast(2))
            }
        }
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
            waitForText("Download on mobile data")
            downloadState.value = DeliveryState.Downloading(bytes = 1, totalBytes = 584_417_280)
            waitForTextGone("Download on mobile data")
            downloadState.value = DeliveryState.Delivered
            waitForSteps(DownloadStep.Requested, DownloadStep.WaitingForWifi, DownloadStep.Delivered)
        }
        openAsk(DeliveryState.Delivered, afterRestart = true) {
            waitForModel()
            assertEquals(emptyList(), steps, "reported already")
        }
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
        answer: DownloadConfirmation? = null,
        afterRestart: Boolean = false,
        shareUsage: Boolean = true,
        test: suspend ComposeUiTest.() -> Unit,
    ) {
        val saved = if (afterRestart) settingsStore.values.toMap() else emptyMap() // runAppTest clears the store
        runAppTest(
            given = {
                settingsStore.values += saved
                get<SettingsRepository>().setShareUsage(shareUsage)
                downloadState.value = state
                if (answer != null) loadModules(listOf(module { single { answer } }))
                catchBulbasaur()
            },
        ) {
            waitForText("Bulbasaur")
            onNode(hasSetTextAction()).performTextInput("how many fire cards do I have")
            onNodeWithText("Ask").performClick()
            test()
        }
    }
}
