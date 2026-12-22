package com.pixel.pokecollect.screens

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

    private fun openAsk(
        state: DeliveryState,
        answer: DownloadConfirmation? = null,
        test: suspend ComposeUiTest.() -> Unit,
    ) = runAppTest(
        given = {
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
